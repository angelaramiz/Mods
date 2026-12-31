package com.angel.erosionflow.corrode;

import com.angel.erosionflow.BootstrapTest;
import net.minecraft.world.level.block.Blocks;
import org.junit.Test;

import static org.junit.Assert.*;

public class CorrosionRuleTest extends BootstrapTest {

    @Test
    public void cadena_piedra_a_arena() {
        assertEquals(Blocks.COBBLESTONE, CorrosionRule.next(Blocks.STONE));
        assertEquals(Blocks.GRAVEL, CorrosionRule.next(Blocks.COBBLESTONE));
        assertEquals(Blocks.SAND, CorrosionRule.next(Blocks.GRAVEL));
    }

    @Test
    public void chain_deepslyate() {
        assertEquals(Blocks.COBBLED_DEEPSLATE, CorrosionRule.next(Blocks.DEEPSLATE));
    }
    @Test
    public void sandstone_derecho_a_arena() {
        assertEquals(Blocks.SAND, CorrosionRule.next(Blocks.SANDSTONE));
    }

    @Test
    public void arena_es_terminal() {
        assertNull(CorrosionRule.next(Blocks.SAND));
    }

    @Test
    public void bloques_inmunes_y_aire() {
        assertNull(CorrosionRule.next(Blocks.AIR));
        assertNull(CorrosionRule.next(Blocks.DIRT));
        assertNull(CorrosionRule.next(Blocks.OBSIDIAN));
    }
}
