package com.angel.erosionflow.lith;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

public class LithificationChunkStorage extends SavedData {
    /** Clave del SavedData por dimensión (una instancia por ServerLevel). */
    public static final String STORAGE_KEY = "erosionflow_lithification";

    private int sampleCounter = 0;

    /** Accesor canónico: crea o recupera el storage de la dimensión. */
    public static LithificationChunkStorage get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                LithificationChunkStorage::load, LithificationChunkStorage::new, STORAGE_KEY);
    }

    public void inc() { sampleCounter++; setDirty(); }
    public int get() { return sampleCounter; }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("sampleCounter", sampleCounter);
        return tag;
    }

    public static LithificationChunkStorage load(CompoundTag tag) {
        LithificationChunkStorage data = new LithificationChunkStorage();
        data.sampleCounter = tag.getInt("sampleCounter");
        return data;
    }
}
