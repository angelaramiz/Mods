package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.LinkedHashSet;

/**
 * Almacén disperso de calor por bloque (H3-F1 base, H3-F4 índice por chunk).
 *
 * <p><b>Datos solo de bloques activos</b> (decisión de Angel): una entrada
 * existe únicamente mientras el bloque está por encima del ambiente. No es
 * una rejilla de todo el chunk: el índice por chunk solo localiza las
 * entradas activas para poder tickearlas y sincronizarlas sin recorrer el
 * mundo. Al volver al ambiente la entrada se elimina.</p>
 */
public class MapaCalor extends SavedData {

    public static final String NOMBRE = "erosionflow_calor";

    /** Muestra guardada de un bloque caliente. */
    public static final class Entrada {
        public double tempC;
        public long tick;
        public String materialId;
        public double masaMb;
        /** H3-F20: bloque bajo el agua (enfriamiento rápido, sin oxidar). */
        public boolean enAgua;

        public Entrada(double tempC, long tick, String materialId, double masaMb) {
            this.tempC = tempC;
            this.tick = tick;
            this.materialId = materialId == null ? "" : materialId;
            this.masaMb = masaMb > 0 ? masaMb : 1296.0;
        }
    }

    private final Map<Long, Entrada> entradas = new LinkedHashMap<>();
    /** Entradas de chunks descargados: fuera del registro activo hasta cargar su chunk. */
    private final Map<Long, Entrada> inactivas = new LinkedHashMap<>();
    /** Índice transitorio chunk -> posiciones activas (no se serializa). */
    private final Map<Long, Set<Long>> porChunk = new HashMap<>();

    public MapaCalor() {}

    public static MapaCalor get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                MapaCalor::load, MapaCalor::new, NOMBRE);
    }

    public static MapaCalor load(CompoundTag tag) {
        MapaCalor m = new MapaCalor();
        leerLista(tag.getList("Entradas", Tag.TAG_COMPOUND), m.entradas);
        for (Map.Entry<Long, Entrada> e : m.entradas.entrySet()) {
            BlockPos pos = BlockPos.of(e.getKey());
            m.porChunk.computeIfAbsent(chunkKey(pos), k -> new LinkedHashSet<>()).add(e.getKey());
        }
        leerLista(tag.getList("Inactivas", Tag.TAG_COMPOUND), m.inactivas);
        return m;
    }

    private static void leerLista(ListTag lista, Map<Long, Entrada> destino) {
        for (int i = 0; i < lista.size(); i++) {
            CompoundTag c = lista.getCompound(i);
            int x = c.getInt("X"), y = c.getInt("Y"), z = c.getInt("Z");
            double temp = c.getDouble("TempC");
            long tick = c.getLong("Tick");
            String mat = c.getString("MaterialId");
            double masa = c.getDouble("MasaMb");
            boolean enAgua = c.getBoolean("EnAgua");
            if (!Double.isFinite(temp) || ModeloTemperatura.esAmbiente(temp)) continue;
            Entrada e = new Entrada(temp, tick, mat, masa > 0 ? masa : 1296.0);
            e.enAgua = enAgua;
            destino.put(BlockPos.asLong(x, y, z), e);
        }
    }

    private static void escribirLista(CompoundTag root, String clave, Map<Long, Entrada> mapa) {
        ListTag lista = new ListTag();
        for (Map.Entry<Long, Entrada> e : mapa.entrySet()) {
            BlockPos pos = BlockPos.of(e.getKey());
            Entrada v = e.getValue();
            if (!Double.isFinite(v.tempC) || ModeloTemperatura.esAmbiente(v.tempC)) continue;
            CompoundTag c = new CompoundTag();
            c.putInt("X", pos.getX()); c.putInt("Y", pos.getY()); c.putInt("Z", pos.getZ());
            c.putDouble("TempC", v.tempC); c.putLong("Tick", v.tick);
            c.putString("MaterialId", v.materialId == null ? "" : v.materialId);
            c.putDouble("MasaMb", v.masaMb);
            if (v.enAgua) c.putBoolean("EnAgua", true);
            lista.add(c);
        }
        root.put(clave, lista);
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        escribirLista(tag, "Entradas", entradas);
        escribirLista(tag, "Inactivas", inactivas);
        return tag;
    }

    private static long chunkKey(BlockPos pos) {
        return ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
    }

    private void putRaw(long posLong, Entrada e) {
        entradas.put(posLong, e);
        BlockPos pos = BlockPos.of(posLong);
        porChunk.computeIfAbsent(chunkKey(pos), k -> new LinkedHashSet<>()).add(posLong);
    }

    private void removeRaw(long posLong) {
        if (entradas.remove(posLong) == null) return;
        BlockPos pos = BlockPos.of(posLong);
        long ck = chunkKey(pos);
        Set<Long> set = porChunk.get(ck);
        if (set != null) {
            set.remove(posLong);
            if (set.isEmpty()) porChunk.remove(ck);
        }
    }

    public int tamano() {
        return entradas.size();
    }

    public int tamanoInactivas() {
        return inactivas.size();
    }

    /** Descarga un chunk: sus activos salen del registro activo y pasan a inactivos. */
    public void descargarChunk(ChunkPos cp) {
        long ck = ChunkPos.asLong(cp.x, cp.z);
        Set<Long> set = porChunk.get(ck);
        if (set == null || set.isEmpty()) return;
        for (long l : new ArrayList<>(set)) {
            Entrada e = entradas.remove(l);
            if (e != null) inactivas.put(l, e);
        }
        porChunk.remove(ck);
        setDirty();
    }

    /** Carga un chunk: restaura solo los inactivos que siguen por encima del ambiente. */
    public void cargarChunk(ChunkPos cp, long ahora, double velocidad) {
        if (inactivas.isEmpty()) return;
        List<Long> restaurar = new ArrayList<>();
        List<Long> descartar = new ArrayList<>();
        for (Map.Entry<Long, Entrada> it : inactivas.entrySet()) {
            BlockPos pos = BlockPos.of(it.getKey());
            if ((pos.getX() >> 4) != cp.x || (pos.getZ() >> 4) != cp.z) continue;
            double t = temperaturaActual(it.getValue(), ahora, velocidad);
            if (ModeloTemperatura.esAmbiente(t)) {
                descartar.add(it.getKey());
            } else {
                it.getValue().tempC = t;
                it.getValue().tick = ahora;
                restaurar.add(it.getKey());
            }
        }
        for (long l : descartar) inactivas.remove(l);
        for (long l : restaurar) {
            Entrada e = inactivas.remove(l);
            if (e != null) putRaw(l, e);
        }
        if (!restaurar.isEmpty() || !descartar.isEmpty()) setDirty();
    }

    public boolean contiene(BlockPos pos) {
        return entradas.containsKey(pos.asLong());
    }

    public Collection<BlockPos> posicionesActivas() {
        List<BlockPos> out = new ArrayList<>(entradas.size());
        for (long l : entradas.keySet()) out.add(BlockPos.of(l));
        return out;
    }

    public Set<Long> posicionesEnChunk(ChunkPos cp) {
        Set<Long> set = porChunk.get(ChunkPos.asLong(cp.x, cp.z));
        return set == null ? Set.of() : set;
    }

    public Map<Long, Entrada> entradas() {
        return entradas;
    }

    /** Temperatura actual calculada de una entrada (analítica, sin mutar). */
    public static double temperaturaActual(Entrada e, long ahora, double velocidad) {
        if (e == null) return ModeloTemperatura.AMBIENTE_C;
        Material material = e.materialId == null || e.materialId.isEmpty()
                ? null : Materiales.tablaActiva().porId(e.materialId).orElse(null);
        double tau = ModeloTemperatura.tauTicks(material, e.masaMb, velocidad);
        if (e.enAgua) tau *= ModeloTemperatura.FACTOR_TAU_AGUA;
        long dt = Math.max(0L, ahora - e.tick);
        return ModeloTemperatura.enfriar(e.tempC, ModeloTemperatura.AMBIENTE_C, dt, tau);
    }

    public double getTemperatura(BlockPos pos, long ahora, double velocidad) {
        Entrada e = entradas.get(pos.asLong());
        if (e == null) return ModeloTemperatura.AMBIENTE_C;
        return temperaturaActual(e, ahora, velocidad);
    }

    public double getTemperatura(BlockPos pos, long ahora) {
        return getTemperatura(pos, ahora, EFConfig.velocidadTermica());
    }

    /**
     * Fija la temperatura de un bloque (solo se guarda si está por encima del
     * ambiente). Devuelve la temperatura efectiva guardada.
     */
    public double setTemperatura(BlockPos pos, double tempC, long ahora,
                                 String materialId, double masaMb) {
        return setTemperatura(pos, tempC, ahora, materialId, masaMb, true);
    }

    private double setTemperatura(BlockPos pos, double tempC, long ahora,
                                  String materialId, double masaMb, boolean dirty) {
        long key = pos.asLong();
        if (!Double.isFinite(tempC)) tempC = ModeloTemperatura.AMBIENTE_C;
        if (tempC < ModeloTemperatura.AMBIENTE_C) tempC = ModeloTemperatura.AMBIENTE_C;
        if (ModeloTemperatura.esAmbiente(tempC)) {
            if (entradas.containsKey(key)) {
                removeRaw(key);
                if (dirty) setDirty();
            }
            return ModeloTemperatura.AMBIENTE_C;
        }
        Entrada e = entradas.get(key);
        if (e == null) {
            putRaw(key, new Entrada(tempC, ahora, materialId, masaMb));
        } else {
            e.tempC = tempC;
            e.tick = ahora;
            e.materialId = materialId == null ? "" : materialId;
            e.masaMb = masaMb > 0 ? masaMb : 1296.0;
        }
        if (dirty) setDirty();
        return tempC;
    }

    /** Fija sin marcar dirty (uso interno del ticker, que marca una vez por lote). */
    public void setTemperaturaSinDirty(BlockPos pos, double tempC, long ahora,
                                       String materialId, double masaMb) {
        setTemperatura(pos, tempC, ahora, materialId, masaMb, false);
    }

    /** Actualiza una entrada existente directamente (ticker). */
    public void actualizarEntrada(long posLong, double tempC, long ahora) {
        Entrada e = entradas.get(posLong);
        if (e == null) return;
        if (!Double.isFinite(tempC) || ModeloTemperatura.esAmbiente(tempC)) {
            removeRaw(posLong);
            return;
        }
        e.tempC = tempC;
        e.tick = ahora;
    }

    public void eliminar(BlockPos pos) {
        if (entradas.containsKey(pos.asLong())) {
            removeRaw(pos.asLong());
            setDirty();
        }
    }

    /** Elimina por clave empaquetada (BlockPos.asLong) manteniendo el índice. */
    public void eliminarPorClave(long posLong) {
        if (entradas.containsKey(posLong)) {
            removeRaw(posLong);
            setDirty();
        }
    }

    /** Recorre las entradas activas y elimina las que ya están a temperatura ambiente. */
    public void eliminarFrias(long ahora, double velocidad) {
        List<Long> quitar = new ArrayList<>();
        for (Map.Entry<Long, Entrada> it : entradas.entrySet()) {
            double t = temperaturaActual(it.getValue(), ahora, velocidad);
            if (ModeloTemperatura.esAmbiente(t)) quitar.add(it.getKey());
        }
        if (!quitar.isEmpty()) {
            for (long l : quitar) removeRaw(l);
            setDirty();
        }
    }

    public void quitarChunk(ChunkPos cp) {
        Set<Long> set = porChunk.get(ChunkPos.asLong(cp.x, cp.z));
        if (set == null || set.isEmpty()) return;
        for (long l : new ArrayList<>(set)) {
            entradas.remove(l);
        }
        porChunk.remove(ChunkPos.asLong(cp.x, cp.z));
        setDirty();
    }

    /** Elimina de golpe todas las entradas (comando de pruebas/limpieza). */
    public void limpiar() {
        if (entradas.isEmpty()) return;
        entradas.clear();
        porChunk.clear();
        setDirty();
    }

    /** Recalcula todas las entradas al instante actual y elimina las frías. */
    public void refrescar(long ahora, double velocidad) {
        List<Long> quitar = new ArrayList<>();
        for (Map.Entry<Long, Entrada> it : entradas.entrySet()) {
            double t = temperaturaActual(it.getValue(), ahora, velocidad);
            if (ModeloTemperatura.esAmbiente(t)) {
                quitar.add(it.getKey());
            } else {
                it.getValue().tempC = t;
                it.getValue().tick = ahora;
            }
        }
        if (!quitar.isEmpty()) {
            for (long l : quitar) removeRaw(l);
            setDirty();
        }
    }
}
