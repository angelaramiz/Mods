package com.angel.erosionflow.multiblock;

import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import static org.junit.Assert.*;

/** Selección de lane libre (mid = 2 en paralelo, basic = 1). Puro. */
public class ScaffoldLanesTest {

    private static ResourceLocation[] jobs(String... ids) {
        ResourceLocation[] out = new ResourceLocation[ScaffoldModuleBlockEntity.LANES];
        for (int i = 0; i < ids.length && i < out.length; i++) {
            if (ids[i] != null) out[i] = new ResourceLocation(ids[i]);
        }
        return out;
    }

    @Test
    public void basic_usaLane0() {
        assertEquals(0, ScaffoldModuleBlockEntity.firstFreeLane(jobs(null, null), 1));
    }

    @Test
    public void basic_ocupado_noHayLane() {
        assertEquals(-1, ScaffoldModuleBlockEntity.firstFreeLane(jobs("erosionflow:x", null), 1));
    }

    @Test
    public void mid_usaLane1SiLane0Ocupado() {
        assertEquals(1, ScaffoldModuleBlockEntity.firstFreeLane(jobs("erosionflow:x", null), 2));
    }

    @Test
    public void mid_lleno_falla() {
        assertEquals(-1, ScaffoldModuleBlockEntity.firstFreeLane(jobs("erosionflow:x", "erosionflow:y"), 2));
    }

    @Test
    public void basic_ignoraLane1AunqueEsteLibre() {
        // parallelism=1: solo el lane 0 cuenta aunque el 1 esté libre.
        assertEquals(-1, ScaffoldModuleBlockEntity.firstFreeLane(jobs("erosionflow:x", null), 1));
    }
}
