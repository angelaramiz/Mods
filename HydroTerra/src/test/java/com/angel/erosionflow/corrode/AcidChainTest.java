package com.angel.erosionflow.corrode;

import com.angel.erosionflow.BootstrapTest;
import net.minecraft.world.level.block.Blocks;
import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Cadena ácida con bloques vainilla (los eslabones con bloques propios,
 * como la grava gruesa, necesitan juego y se verifican en partida).
 */
public class AcidChainTest extends BootstrapTest {

    @Test
    public void piedra_a_roca() {
        assertEquals(Blocks.COBBLESTONE, AcidChain.next(Blocks.STONE));
    }

    @Test
    public void pizarra_a_picada() {
        assertEquals(Blocks.COBBLED_DEEPSLATE, AcidChain.next(Blocks.DEEPSLATE));
    }

    @Test
    public void arenisca_a_arena() {
        assertEquals(Blocks.SAND, AcidChain.next(Blocks.SANDSTONE));
    }

    @Test
    public void licuan_grava_y_arena() {
        assertTrue(AcidChain.liquefies(Blocks.GRAVEL));
        assertTrue(AcidChain.liquefies(Blocks.SAND));
        assertTrue(AcidChain.liquefies(Blocks.RED_SAND));
        assertFalse(AcidChain.liquefies(Blocks.STONE));
        assertFalse(AcidChain.liquefies(Blocks.COBBLESTONE));
        assertFalse(AcidChain.liquefies(Blocks.DEEPSLATE));
        assertNull(AcidChain.next(Blocks.GRAVEL));
        assertNull(AcidChain.next(Blocks.SAND));
    }

    @Test
    public void suelos_hierbaATierra_tierraAArena() {
        assertEquals(Blocks.DIRT, AcidChain.next(Blocks.GRASS_BLOCK));
        assertEquals(Blocks.DIRT, AcidChain.next(Blocks.COARSE_DIRT));
        assertEquals(Blocks.DIRT, AcidChain.next(Blocks.PODZOL));
        assertEquals(Blocks.DIRT, AcidChain.next(Blocks.MYCELIUM));
        assertEquals(Blocks.DIRT, AcidChain.next(Blocks.ROOTED_DIRT));
        assertEquals(Blocks.DIRT, AcidChain.next(Blocks.FARMLAND));
        assertEquals(Blocks.SAND, AcidChain.next(Blocks.DIRT));
    }

    @Test
    public void sueloBlando_dobleRitmo() {
        assertTrue(AcidChain.isSoftSoil(Blocks.GRASS_BLOCK));
        assertTrue(AcidChain.isSoftSoil(Blocks.DIRT));
        assertTrue(AcidChain.isSoftSoil(Blocks.FARMLAND));
        assertTrue(AcidChain.isSoftSoil(Blocks.SAND));
        assertTrue(AcidChain.isSoftSoil(Blocks.GRAVEL));
        assertFalse(AcidChain.isSoftSoil(Blocks.STONE));
        assertFalse(AcidChain.isSoftSoil(Blocks.COBBLESTONE));
        assertFalse(AcidChain.isSoftSoil(Blocks.OAK_LOG));
    }

    @Test
    public void inmunes_null() {
        assertNull(AcidChain.next(Blocks.BEDROCK));
        assertNull(AcidChain.next(Blocks.OAK_LEAVES));
        assertFalse(AcidChain.liquefies(Blocks.DIRT));
    }

    @Test
    public void estructuras_maderaATierra_hojasAAire() {
        assertEquals(Blocks.DIRT, AcidChain.structureNext(Blocks.OAK_LOG));
        assertEquals(Blocks.DIRT, AcidChain.structureNext(Blocks.STRIPPED_SPRUCE_LOG));
        assertEquals(Blocks.DIRT, AcidChain.structureNext(Blocks.CHERRY_PLANKS));
        assertEquals(Blocks.DIRT, AcidChain.structureNext(Blocks.CRIMSON_STEM));
        assertEquals(Blocks.AIR, AcidChain.structureNext(Blocks.OAK_LEAVES));
        assertEquals(Blocks.AIR, AcidChain.structureNext(Blocks.WHITE_WOOL));
    }

    @Test
    public void estructuras_carpinteriaPudre_puertasNo() {
        assertEquals(Blocks.DIRT, AcidChain.structureNext(Blocks.OAK_STAIRS));
        assertEquals(Blocks.DIRT, AcidChain.structureNext(Blocks.SPRUCE_SLAB));
        assertEquals(Blocks.DIRT, AcidChain.structureNext(Blocks.CHERRY_FENCE));
        assertNull(AcidChain.structureNext(Blocks.OAK_DOOR));
        assertNull(AcidChain.structureNext(Blocks.OAK_TRAPDOOR));
        assertNull(AcidChain.structureNext(Blocks.STONE_STAIRS));
    }

    @Test
    public void estructuras_mamposteriaAgrietaYReentra() {
        assertEquals(Blocks.CRACKED_STONE_BRICKS, AcidChain.structureNext(Blocks.STONE_BRICKS));
        assertEquals(Blocks.COBBLESTONE, AcidChain.structureNext(Blocks.CRACKED_STONE_BRICKS));
        assertEquals(Blocks.CRACKED_DEEPSLATE_BRICKS,
                AcidChain.structureNext(Blocks.DEEPSLATE_BRICKS));
        assertEquals(Blocks.COBBLED_DEEPSLATE,
                AcidChain.structureNext(Blocks.CRACKED_DEEPSLATE_BRICKS));
    }

    @Test
    public void estructuras_vidrioInmune() {
        assertNull(AcidChain.structureNext(Blocks.GLASS));
        assertNull(AcidChain.structureNext(Blocks.GLASS_PANE));
        assertNull(AcidChain.structureNext(Blocks.BEDROCK));
        assertEquals(Blocks.DIRT, AcidChain.structureNext(Blocks.FARMLAND));
    }

    @Test
    public void escombros_piedraMaderaGrava() {
        assertEquals(net.minecraft.world.item.Items.FLINT,
                AcidChain.debrisFor(Blocks.GRAVEL).getItem());
        assertEquals(net.minecraft.world.item.Items.STICK,
                AcidChain.debrisFor(Blocks.OAK_LOG).getItem());
        assertEquals(net.minecraft.world.item.Items.STICK,
                AcidChain.debrisFor(Blocks.SPRUCE_SLAB).getItem());
        assertNull(AcidChain.debrisFor(Blocks.DIRT));
        assertNull(AcidChain.debrisFor(Blocks.OAK_LEAVES));
        // El polvo de piedra exige registro con juego: sin juego, null sin reventar.
        assertNull(AcidChain.debrisFor(Blocks.STONE));
    }
}
