package com.angel.erosionflow.util;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ChunkTracker {
    private static final ConcurrentHashMap<ResourceKey<Level>, Set<ChunkPos>> LOADED = new ConcurrentHashMap<>();

    public static void add(ResourceKey<Level> dim, ChunkPos pos) {
        LOADED.computeIfAbsent(dim, d -> Collections.newSetFromMap(new ConcurrentHashMap<>())).add(pos);
    }

    public static void remove(ResourceKey<Level> dim, ChunkPos pos) {
        var set = LOADED.get(dim);
        if (set != null) set.remove(pos);
    }

    public static Set<ChunkPos> getLoaded(ResourceKey<Level> dim) {
        return LOADED.getOrDefault(dim, Collections.emptySet());
    }
}
