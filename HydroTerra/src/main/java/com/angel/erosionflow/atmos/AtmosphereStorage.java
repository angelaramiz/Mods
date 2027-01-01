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
        } else if (next == 0 && isClean(slot)) {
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
            list.add(entry);
        }
        tag.put("chunks", list);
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
            data.levels.put(new ChunkPos(entry.getInt("x"), entry.getInt("z")), v.clone());
        }
        return data;
    }
}
