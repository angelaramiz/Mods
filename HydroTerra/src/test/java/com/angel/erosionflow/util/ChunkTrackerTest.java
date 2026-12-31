package com.angel.erosionflow.util;

import com.angel.erosionflow.BootstrapTest;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.junit.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.Assert.*;

/**
 * Pruebas de caracterización (TDD-RED) para {@link ChunkTracker}.
 *
 * <p>Cada prueba usa una dimensión única para aislar el estado estático
 * del tracker entre pruebas.</p>
 */
public class ChunkTrackerTest extends BootstrapTest {

    private static ResourceKey<Level> freshDim(String prefix) {
        return ResourceKey.create(Registries.DIMENSION,
                new ResourceLocation("erosionflow", prefix + "_" + UUID.randomUUID().toString().replace("-", "")));
    }

    @Test
    public void add_haceVisibleElChunkEnGetLoaded() {
        ResourceKey<Level> dim = freshDim("add");
        ChunkPos pos = new ChunkPos(0, 0);

        ChunkTracker.add(dim, pos);

        assertTrue(ChunkTracker.getLoaded(dim).contains(pos));
    }

    @Test
    public void add_esIdempotente_noDuplica() {
        ResourceKey<Level> dim = freshDim("idem");
        ChunkPos pos = new ChunkPos(3, -7);

        ChunkTracker.add(dim, pos);
        ChunkTracker.add(dim, pos);

        assertEquals(1, ChunkTracker.getLoaded(dim).size());
    }

    @Test
    public void add_variosChunks_todosVisibles() {
        ResourceKey<Level> dim = freshDim("multi");
        ChunkPos a = new ChunkPos(0, 0);
        ChunkPos b = new ChunkPos(1, 0);
        ChunkPos c = new ChunkPos(-5, 42);

        ChunkTracker.add(dim, a);
        ChunkTracker.add(dim, b);
        ChunkTracker.add(dim, c);

        Set<ChunkPos> loaded = ChunkTracker.getLoaded(dim);
        assertEquals(3, loaded.size());
        assertTrue(loaded.contains(a));
        assertTrue(loaded.contains(b));
        assertTrue(loaded.contains(c));
    }

    @Test
    public void remove_quitaSoloElChunkIndicado() {
        ResourceKey<Level> dim = freshDim("remove");
        ChunkPos a = new ChunkPos(0, 0);
        ChunkPos b = new ChunkPos(0, 1);
        ChunkTracker.add(dim, a);
        ChunkTracker.add(dim, b);

        ChunkTracker.remove(dim, b);

        Set<ChunkPos> loaded = ChunkTracker.getLoaded(dim);
        assertTrue(loaded.contains(a));
        assertFalse(loaded.contains(b));
        assertEquals(1, loaded.size());
    }

    @Test
    public void remove_chunkInexistente_noFalla() {
        ResourceKey<Level> dim = freshDim("noop");
        ChunkTracker.add(dim, new ChunkPos(2, 2));

        ChunkTracker.remove(dim, new ChunkPos(99, 99));

        assertEquals(1, ChunkTracker.getLoaded(dim).size());
    }

    @Test
    public void remove_dimensionDesconocida_noFalla() {
        ResourceKey<Level> dim = freshDim("unknowndim");

        ChunkTracker.remove(dim, new ChunkPos(0, 0));

        assertTrue(ChunkTracker.getLoaded(dim).isEmpty());
    }

    @Test
    public void getLoaded_dimensionDesconocida_devuelveVacio() {
        assertTrue(ChunkTracker.getLoaded(freshDim("empty")).isEmpty());
    }

    @Test
    public void tracker_aislaPorDimension() {
        ResourceKey<Level> dimA = freshDim("dima");
        ResourceKey<Level> dimB = freshDim("dimb");
        ChunkPos pos = new ChunkPos(4, 4);

        ChunkTracker.add(dimA, pos);

        assertTrue(ChunkTracker.getLoaded(dimA).contains(pos));
        assertTrue(ChunkTracker.getLoaded(dimB).isEmpty());

        ChunkTracker.remove(dimA, pos);

        assertTrue(ChunkTracker.getLoaded(dimA).isEmpty());
        assertTrue(ChunkTracker.getLoaded(dimB).isEmpty());
    }
}
