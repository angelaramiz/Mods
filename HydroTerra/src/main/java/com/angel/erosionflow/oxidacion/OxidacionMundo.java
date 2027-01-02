package com.angel.erosionflow.oxidacion;

import com.angel.erosionflow.temperatura.ModeloTemperatura;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * H3-F20: almacén disperso de oxidación por bloque.
 *
 * <p><b>Solo bloques con datos activos.</b> No es una rejilla por chunk: no
 * existe entrada para bloques limpios (oxidación 0 y sin déficit de masa).
 * Mientras un bloque está caliente y expuesto, el motor térmico actualiza su
 * porcentaje en el mismo paso; al enfriarse la entrada se conserva solo si el
 * bloque quedó oxidado o con masa perdida, para poder limpiarlo después. Al
 * romperlo o limpiarlo se transfiere/descarta su estado y la entrada
 * desaparece si queda vacía.</p>
 *
 * <p>La masa perdida se cuenta en mB enteros: {@code perdidaMb} es el déficit
 * acumulado y {@code perdidaBaseMb} el déficit al inicio del ciclo actual.
 * La diferencia es la cascarilla que suelta la limpieza actual.</p>
 */
public class OxidacionMundo extends SavedData {

    public static final String NOMBRE = "erosionflow_oxidacion";

    public static final class Dato {
        public double oxidacion;
        public int perdidaMb;
        public int perdidaBaseMb;

        public Dato(double oxidacion, int perdidaMb, int perdidaBaseMb) {
            this.oxidacion = Oxidacion.limitarPorcentaje(oxidacion);
            this.perdidaMb = Math.max(0, perdidaMb);
            this.perdidaBaseMb = Math.max(0, Math.min(this.perdidaMb, perdidaBaseMb));
        }

        public Dato copia() {
            return new Dato(oxidacion, perdidaMb, perdidaBaseMb);
        }

        /** Cascarilla pendiente de soltar en la limpieza del ciclo actual. */
        public int cascarillaPendienteMb() {
            return Math.max(0, perdidaMb - perdidaBaseMb);
        }
    }

    private final Map<Long, Dato> datos = new LinkedHashMap<>();

    public OxidacionMundo() {}

    public static OxidacionMundo get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                OxidacionMundo::load, OxidacionMundo::new, NOMBRE);
    }

    public static OxidacionMundo load(CompoundTag tag) {
        OxidacionMundo m = new OxidacionMundo();
        ListTag lista = tag.getList("Datos", Tag.TAG_COMPOUND);
        for (int i = 0; i < lista.size(); i++) {
            CompoundTag c = lista.getCompound(i);
            int x = c.getInt("X"), y = c.getInt("Y"), z = c.getInt("Z");
            double ox = c.getDouble("Ox");
            int perdida = c.getInt("PerdidaMb");
            int base = c.getInt("PerdidaBaseMb");
            if (!Double.isFinite(ox)) ox = 0.0;
            ox = Oxidacion.limitarPorcentaje(ox);
            if (ox <= 0.0 && perdida <= 0) continue;
            Dato d = new Dato(ox, perdida, base);
            m.datos.put(BlockPos.asLong(x, y, z), d);
        }
        return m;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag lista = new ListTag();
        for (Map.Entry<Long, Dato> e : datos.entrySet()) {
            Dato d = e.getValue();
            if (d == null || (d.oxidacion <= 0.0 && d.perdidaMb <= 0)) continue;
            BlockPos pos = BlockPos.of(e.getKey());
            CompoundTag c = new CompoundTag();
            c.putInt("X", pos.getX());
            c.putInt("Y", pos.getY());
            c.putInt("Z", pos.getZ());
            c.putDouble("Ox", d.oxidacion);
            c.putInt("PerdidaMb", d.perdidaMb);
            c.putInt("PerdidaBaseMb", d.perdidaBaseMb);
            lista.add(c);
        }
        tag.put("Datos", lista);
        return tag;
    }

    public int tamano() {
        return datos.size();
    }

    /** Mapa inmutable de vista interna (para sincronización y comandos). */
    public Map<Long, Dato> entradas() {
        return datos;
    }

    public Dato dato(BlockPos pos) {
        return datos.get(pos.asLong());
    }

    public Dato datoCopia(BlockPos pos) {
        Dato d = datos.get(pos.asLong());
        return d == null ? null : d.copia();
    }

    public double oxidacion(BlockPos pos) {
        Dato d = datos.get(pos.asLong());
        return d == null ? 0.0 : d.oxidacion;
    }

    public int perdidaMb(BlockPos pos) {
        Dato d = datos.get(pos.asLong());
        return d == null ? 0 : d.perdidaMb;
    }

    public boolean tieneDatos(BlockPos pos) {
        return datos.containsKey(pos.asLong());
    }

    /**
     * Actualiza la oxidación de un bloque aplicando la contabilidad de masa.
     * Devuelve el dato resultante (null si quedó vacío y se eliminó).
     */
    public Dato actualizar(BlockPos pos, double nuevaOx, double masaTotalMb, double perdidaMaxFrac) {
        long key = pos.asLong();
        double ox = Oxidacion.limitarPorcentaje(nuevaOx);
        Dato d = datos.get(key);
        if (d == null) d = new Dato(0.0, 0, 0);
        int base = d.perdidaBaseMb;
        int objetivo = Oxidacion.perdidaTotalMb(masaTotalMb, base, ox, perdidaMaxFrac);
        d.oxidacion = ox;
        d.perdidaMb = Math.max(d.perdidaMb, objetivo);
        d.perdidaBaseMb = Math.min(d.perdidaBaseMb, d.perdidaMb);
        if (d.oxidacion <= 0.0 && d.perdidaMb <= 0) {
            datos.remove(key);
            setDirty();
            return null;
        }
        datos.put(key, d);
        setDirty();
        return d;
    }

    /** Fija un estado conocido (transferencia desde ítem/molde/celda). */
    public void fijar(BlockPos pos, double oxidacion, int perdidaMb, int perdidaBaseMb) {
        double ox = Oxidacion.limitarPorcentaje(oxidacion);
        int perdida = Math.max(0, perdidaMb);
        int base = Math.max(0, Math.min(perdida, perdidaBaseMb));
        if (ox <= 0.0 && perdida <= 0) {
            eliminar(pos);
            return;
        }
        datos.put(pos.asLong(), new Dato(ox, perdida, base));
        setDirty();
    }

    /**
     * Limpia la oxidación del bloque (lo deja con textura limpia) y devuelve
     * la cascarilla del ciclo actual que debe soltarse. El déficit de masa se
     * conserva como {@code perdidaBaseMb}.
     */
    public int limpiar(BlockPos pos) {
        long key = pos.asLong();
        Dato d = datos.get(key);
        if (d == null) return 0;
        int ciclo = d.cascarillaPendienteMb();
        d.perdidaBaseMb = d.perdidaMb;
        d.oxidacion = 0.0;
        if (d.perdidaMb <= 0) {
            datos.remove(key);
            setDirty();
            return ciclo;
        }
        datos.put(key, d);
        setDirty();
        return ciclo;
    }

    public void eliminar(BlockPos pos) {
        if (datos.remove(pos.asLong()) != null) setDirty();
    }

    public void limpiarTodo() {
        if (datos.isEmpty()) return;
        datos.clear();
        setDirty();
    }

    // ------------------------------------------------------------------
    // Exposición al aire / agua (bloques y celdas)
    // ------------------------------------------------------------------

    /** {@code true} si al menos una de las 6 caras da a aire. */
    public static boolean expuestoAire(Level level, BlockPos pos) {
        if (level == null || pos == null) return false;
        for (Direction d : Direction.values()) {
            BlockPos np = pos.relative(d);
            if (!level.isLoaded(np)) continue;
            if (level.getBlockState(np).isAir()) return true;
        }
        return false;
    }

    /** Solo la cara superior da a aire (moldes abiertos). */
    public static boolean expuestoAireArriba(Level level, BlockPos pos) {
        if (level == null || pos == null) return false;
        BlockPos np = pos.above();
        return level.isLoaded(np) && level.getBlockState(np).isAir();
    }

    /**
     * {@code true} si el bloque está bajo el agua: él mismo es agua (o
     * waterlogged), tiene agua encima (columna de agua) o tiene agua en las
     * caras y ninguna cara al aire. Una cara de agua aislada con aire
     * alrededor no lo sumerge (solo lo moja y oxida por el aire).
     */
    public static boolean bajoAgua(Level level, BlockPos pos) {
        if (level == null || pos == null) return false;
        BlockState propio = level.getBlockState(pos);
        FluidState fluidoPropio = propio.getFluidState();
        if (fluidoPropio.is(Fluids.WATER) || fluidoPropio.is(Fluids.FLOWING_WATER)) return true;
        if (propio.getBlock() instanceof net.minecraft.world.level.block.SimpleWaterloggedBlock
                && propio.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED)
                && propio.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED)) {
            return true;
        }
        if (level.isLoaded(pos.above())) {
            FluidState arriba = level.getBlockState(pos.above()).getFluidState();
            if (arriba.is(Fluids.WATER) || arriba.is(Fluids.FLOWING_WATER)) return true;
        }
        int agua = 0;
        int aire = 0;
        for (Direction d : Direction.values()) {
            BlockPos np = pos.relative(d);
            if (!level.isLoaded(np)) continue;
            BlockState st = level.getBlockState(np);
            if (st.isAir()) {
                aire++;
                continue;
            }
            FluidState fs = st.getFluidState();
            if (fs.is(Fluids.WATER) || fs.is(Fluids.FLOWING_WATER)) agua++;
        }
        return agua > 0 && (aire == 0 || agua >= 4);
    }

    /** Distancia vertical segura al ambiente (para comandos/pruebas). */
    public static boolean esFrio(double tempC) {
        return tempC <= ModeloTemperatura.UMBRAL_TIBIO_C;
    }
}
