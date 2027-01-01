package com.angel.erosionflow.atmos;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/**
 * Niveles de gas por chunk y dimensión. Clave {@code erosionflow_atmosphere}.
 *
 * <p>Un {@code int[3]} por chunk (índice = {@link AtmosGas#index}), con tope
 * {@link AtmosphereSim#CAP}. La difusión solo toca chunks cargados (vía
 * {@code ChunkTracker}) para no crear entradas en terreno descargado.</p>
 */
public class AtmosphereStorage extends SavedData {
    public static final String STORAGE_KEY = "erosionflow_atmosphere";

    private final Map<ChunkPos, int[]> levels = new HashMap<>();
    /** H6-F2: último tick de juego en que el chunk estuvo cargado (recuperación offline). */
    private final Map<ChunkPos, Long> ultimoTick = new HashMap<>();
    /** H6-F2: viento fijado por operador (si no, determinista por semilla/tiempo). */
    private boolean vientoFijo;
    private float vientoAngulo;
    private float vientoFuerza;

    public static AtmosphereStorage get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                AtmosphereStorage::load, AtmosphereStorage::new, STORAGE_KEY);
    }

    /** Acceso sin crear entrada (null si la dimensión aún no tiene datos). */
    public static AtmosphereStorage existing(ServerLevel level) {
        return level.getDataStorage().get(AtmosphereStorage::load, STORAGE_KEY);
    }

    /** Acceso sin crear entrada (para lecturas calientes como el ticker). */
    public static int[] peek(ServerLevel level, ChunkPos pos) {
        AtmosphereStorage existing = level.getDataStorage().get(AtmosphereStorage::load, STORAGE_KEY);
        if (existing == null) return new int[AtmosGas.values().length];
        return existing.copyOf(pos);
    }

    public int[] copyOf(ChunkPos pos) {
        int[] found = levels.get(pos);
        if (found == null) return new int[AtmosGas.values().length];
        return found.clone();
    }

    public void add(ChunkPos pos, AtmosGas gas, int amount) {
        if (amount == 0) return;
        int[] slot = levels.computeIfAbsent(pos, p -> new int[AtmosGas.values().length]);
        int next = AtmosphereSim.addCapped(slot[gas.index], amount);
        if (next != slot[gas.index]) {
            slot[gas.index] = next;
            setDirty();
        }
    }

    /** Fija el nivel (debug/comandos); recorta a [0, CAP]. */
    public void set(ChunkPos pos, AtmosGas gas, int value) {
        int next = Math.min(AtmosphereSim.CAP, Math.max(0, value));
        int[] slot = levels.get(pos);
        if (slot == null) {
            if (next == 0) return;
            slot = new int[AtmosGas.values().length];
            levels.put(pos, slot);
        }
        if (slot[gas.index] != next) {
            slot[gas.index] = next;
            setDirty();
        }
        if (isClean(slot)) levels.remove(pos);
    }

    /** Suma directa con signo (difusión); puede restar, nunca bajo cero. */
    public void shift(ChunkPos pos, AtmosGas gas, int delta) {
        int[] slot = levels.get(pos);
        if (slot == null) {
            if (delta <= 0) return;
            slot = new int[AtmosGas.values().length];
            levels.put(pos, slot);
        }
        int next = Math.min(AtmosphereSim.CAP, Math.max(0, slot[gas.index] + delta));
        if (next != slot[gas.index]) {
            slot[gas.index] = next;
            setDirty();
        }
        if (next == 0 && isClean(slot)) {
            levels.remove(pos);
        }
    }

    private static boolean isClean(int[] slot) {
        for (int v : slot) if (v != 0) return false;
        return true;
    }

    /** true si el chunk tiene algún gas (para no simular aire limpio). */
    public boolean hasAny(ChunkPos pos) {
        int[] slot = levels.get(pos);
        return slot != null && !isClean(slot);
    }

    // ---- H6-F2: viento fijo y última vez visto por chunk ----

    public boolean vientoFijo() { return vientoFijo; }
    public float vientoAngulo() { return vientoAngulo; }
    public float vientoFuerza() { return vientoFuerza; }

    /** Fija el viento en radianes y fuerza 0..1 (comando de operador). */
    public void fijarViento(float anguloRad, float fuerza) {
        vientoFijo = true;
        vientoAngulo = anguloRad;
        vientoFuerza = Math.max(0f, Math.min(1f, fuerza));
        setDirty();
    }

    public void quitarViento() {
        if (!vientoFijo) return;
        vientoFijo = false;
        setDirty();
    }

    public long ultimoTick(ChunkPos pos) {
        Long v = ultimoTick.get(pos);
        return v == null ? 0L : v;
    }

    public void marcarTick(ChunkPos pos, long tick) {
        if (pos == null) return;
        ultimoTick.put(pos, tick);
    }

    /**
     * Recuperación determinista de un chunk que estuvo descargado durante
     * {@code segundos} (sin lluvia ni árboles conocidos). Devuelve true si
     * cambió algo. Al quedar limpio se elimina la entrada.
     */
    public boolean recuperarOffline(ChunkPos pos, double segundos) {
        int[] slot = levels.get(pos);
        if (slot == null || segundos <= 0) return false;
        boolean cambio = false;
        for (AtmosGas gas : AtmosGas.values()) {
            int antes = slot[gas.index];
            if (antes <= 0) continue;
            int despues = AtmosphereSim.recuperarTiempo(antes,
                    AtmosphereSim.recoveryRateFor(gas), segundos);
            if (despues != antes) {
                slot[gas.index] = despues;
                cambio = true;
            }
        }
        if (isClean(slot)) {
            levels.remove(pos);
            cambio = true;
        }
        if (cambio) setDirty();
        return cambio;
    }

    /** Borra toda la contaminación de la dimensión (comando de operador). */
    public void clearAll() {
        if (!levels.isEmpty() || !ultimoTick.isEmpty()) {
            levels.clear();
            ultimoTick.clear();
            setDirty();
        }
    }

    /** Número de chunks que guardan algún gas (solo contaminados). */
    public int totalChunks() {
        return levels.size();
    }

    /** Copia de las posiciones contaminadas (para comandos y métricas). */
    public java.util.Set<ChunkPos> chunksContaminados() {
        return java.util.Collections.unmodifiableSet(levels.keySet());
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Map.Entry<ChunkPos, int[]> e : levels.entrySet()) {
            if (isClean(e.getValue())) continue;
            CompoundTag entry = new CompoundTag();
            entry.putInt("x", e.getKey().x);
            entry.putInt("z", e.getKey().z);
            entry.putIntArray("v", e.getValue().clone());
            long t = ultimoTick(e.getKey());
            if (t != 0L) entry.putLong("t", t);
            list.add(entry);
        }
        tag.put("chunks", list);
        if (vientoFijo) {
            CompoundTag v = new CompoundTag();
            v.putFloat("angulo", vientoAngulo);
            v.putFloat("fuerza", vientoFuerza);
            tag.put("viento", v);
        }
        return tag;
    }

    public static AtmosphereStorage load(CompoundTag tag) {
        AtmosphereStorage data = new AtmosphereStorage();
        ListTag list = tag.getList("chunks", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            int[] v = entry.getIntArray("v");
            // Migración de eras anteriores al set de 7 gases:
            // 4 gases (humo, sulfuro, polvo, vapor) → humo→CO2, sulfuro→SO2,
            // vapor→vapor (el polvo desaparece); 3 gases igual sin vapor.
            if (v.length == 4 || v.length == 3) {
                int[] old = v;
                v = new int[AtmosGas.values().length];
                v[AtmosGas.CO2.index] = old[0];
                v[AtmosGas.SO2.index] = old[1];
                if (old.length == 4) v[AtmosGas.STEAM.index] = old[3];
            } else if (v.length == 7) {
                // H6-F1: los mundos de H3 (7 gases) conservan sus índices y
                // reciben ceros para los nuevos CO y polvo (7 → 9).
                int[] old = v;
                v = new int[AtmosGas.values().length];
                System.arraycopy(old, 0, v, 0, 7);
            }
            if (v.length != AtmosGas.values().length) continue;
            ChunkPos cp = new ChunkPos(entry.getInt("x"), entry.getInt("z"));
            data.levels.put(cp, v.clone());
            if (entry.contains("t")) data.ultimoTick.put(cp, entry.getLong("t"));
        }
        if (tag.contains("viento")) {
            CompoundTag v = tag.getCompound("viento");
            data.vientoFijo = true;
            data.vientoAngulo = v.getFloat("angulo");
            data.vientoFuerza = v.getFloat("fuerza");
        }
        return data;
    }
}
