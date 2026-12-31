package com.angel.erosionflow.lith;

import com.angel.erosionflow.BootstrapTest;
import net.minecraft.world.level.block.Blocks;
import org.junit.Test;

import static org.junit.Assert.*;

/**
 * TDD para {@link LithificationRule}: el primer cambio observable del mod.
 */
public class LithificationRuleTest extends BootstrapTest {

    @Test
    public void cementing_arena_convierteAArenisca() {
        assertEquals(Blocks.SANDSTONE.defaultBlockState(),
                LithificationRule.convertForCementing(Blocks.SAND.defaultBlockState()).orElseThrow(AssertionError::new));
    }

    @Test
    public void cementing_piedra_noConvierte() {
        assertFalse(LithificationRule.convertForCementing(Blocks.STONE.defaultBlockState()).isPresent());
    }

    @Test
    public void cementing_arenisca_noConvierte() {
        assertFalse(LithificationRule.convertForCementing(Blocks.SANDSTONE.defaultBlockState()).isPresent());
    }

    @Test
    public void acidic_arenisca_erosionaAArena() {
        assertEquals(Blocks.SAND.defaultBlockState(),
                LithificationRule.convertForAcidic(Blocks.SANDSTONE.defaultBlockState()).orElseThrow(AssertionError::new));
    }

    @Test
    public void acidic_arena_noConvierte() {
        assertFalse(LithificationRule.convertForAcidic(Blocks.SAND.defaultBlockState()).isPresent());
    }

    @Test
    public void acidic_piedra_noConvierte() {
        assertFalse(LithificationRule.convertForAcidic(Blocks.STONE.defaultBlockState()).isPresent());
    }
}
