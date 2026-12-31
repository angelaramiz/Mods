package com.angel.erosionflow.multiblock;

import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Validación geométrica v4 (marco + hatches): las 8 esquinas de marco
 * delimitan el área (half=1 basic, half=2 mid); los centros de cara son
 * slots de complemento; el resto es andamio uniforme. Cada fallo informa
 * su motivo (para el tooltip de Jade).
 */
public class ScaffoldPatternTest {

    private static final String TIER_1 = "erosionflow:primitive_support";
    private static final String FRAME = ScaffoldPattern.FRAME_ID;

    private static String[][][] gridBasic(String casing) {
        int w = 3;
        String[][][] g = new String[3][w][w];
        for (int z = 0; z < w; z++)
            for (int x = 0; x < w; x++)
                for (int y = 0; y < 3; y++)
                    g[y][z][x] = casing;
        for (int y : new int[]{0, 2})
            for (int z : new int[]{0, 2})
                for (int x : new int[]{0, 2})
                    g[y][z][x] = FRAME;
        g[0][1][1] = ScaffoldPattern.HOPPER_ID;     // salida
        g[1][1][1] = ScaffoldPattern.CRUSHER_ID;    // módulo
        g[1][0][1] = ScaffoldPattern.CONTROLLER_ID; // cara norte
        g[2][1][1] = ScaffoldPattern.FUNNEL_ID;      // embudo
        return g;
    }

    private static String[][][] gridMid(String casing) {
        int w = 5;
        String[][][] g = new String[3][w][w];
        for (int z = 0; z < w; z++)
            for (int x = 0; x < w; x++)
                for (int y = 0; y < 3; y++)
                    g[y][z][x] = casing;
        for (int y : new int[]{0, 2})
            for (int z : new int[]{0, 4})
                for (int x : new int[]{0, 4})
                    g[y][z][x] = FRAME;
        g[0][2][2] = ScaffoldPattern.HOPPER_ID;         // salida 1
        g[0][2][3] = ScaffoldPattern.OUTPUT_FUNNEL_ID;  // salida 2 (este)
        g[1][2][2] = ScaffoldPattern.CRUSHER_ID;        // módulo
        g[1][0][2] = ScaffoldPattern.CONTROLLER_ID;     // cara norte exterior
        g[2][2][2] = ScaffoldPattern.FUNNEL_ID;          // embudo
        return g;
    }

    @Test
    public void basic_forma_tier1() {
        ScaffoldPattern.Validation v = ScaffoldPattern.validateFramed(gridBasic(TIER_1), 1);
        assertTrue(v.formed());
        assertEquals(1, v.tier());
        assertEquals(ScaffoldPattern.CRUSHER_ID, v.module());
        assertEquals(3, v.size());
        assertNull(v.reason());
    }

    @Test
    public void basic_hierro_tier2_y_diamante_tier3() {
        assertEquals(2, ScaffoldPattern.validateFramed(gridBasic("minecraft:iron_block"), 1).tier());
        assertEquals(3, ScaffoldPattern.validateFramed(gridBasic("minecraft:diamond_block"), 1).tier());
    }

    @Test
    public void roca_pelada_ya_no_es_tier1() {
        assertFalse(ScaffoldPattern.validateFramed(gridBasic("minecraft:cobblestone"), 1).formed());
    }

    @Test
    public void basic_con_half2_no_forma() {
        // La misma rejilla 3x3 no cuela como mid.
        assertFalse(ScaffoldPattern.validateFramed(gridBasic(TIER_1), 2).formed());
    }

    @Test
    public void salida_con_embudo_de_salida_forma() {
        String[][][] g = gridBasic(TIER_1);
        g[0][1][1] = ScaffoldPattern.OUTPUT_FUNNEL_ID;
        assertTrue(ScaffoldPattern.validateFramed(g, 1).formed());
    }

    @Test
    public void embudo_de_entrada_en_la_salida_no_forma() {
        String[][][] g = gridBasic(TIER_1);
        g[0][1][1] = ScaffoldPattern.FUNNEL_ID;
        assertFalse(ScaffoldPattern.validateFramed(g, 1).formed());
    }

    @Test
    public void chimenea_sellada_con_soporte_forma() {
        String[][][] g = gridBasic(TIER_1);
        g[2][1][1] = TIER_1;
        assertTrue(ScaffoldPattern.validateFramed(g, 1).formed());
    }

    @Test
    public void controlador_en_cada_lateral_forma() {
        int[][] sides = {{0, 1}, {2, 1}, {1, 0}, {1, 2}};
        for (int[] s : sides) {
            String[][][] g = gridBasic(TIER_1);
            g[1][0][1] = TIER_1;
            g[1][s[0]][s[1]] = ScaffoldPattern.CONTROLLER_ID;
            assertTrue("lateral " + s[0] + "," + s[1],
                    ScaffoldPattern.validateFramed(g, 1).formed());
        }
    }

    @Test
    public void dos_controladores_no_forma_con_motivo() {
        String[][][] g = gridBasic(TIER_1);
        g[1][1][2] = ScaffoldPattern.CONTROLLER_ID;
        ScaffoldPattern.Validation v = ScaffoldPattern.validateFramed(g, 1);
        assertFalse(v.formed());
        assertNotNull(v.reason());
        assertTrue(v.reason(), v.reason().contains("controlador"));
    }

    @Test
    public void sin_controlador_no_forma_con_motivo() {
        String[][][] g = gridBasic(TIER_1);
        g[1][0][1] = TIER_1;
        ScaffoldPattern.Validation v = ScaffoldPattern.validateFramed(g, 1);
        assertFalse(v.formed());
        assertTrue(v.reason(), v.reason().contains("controlador"));
    }

    @Test
    public void sin_marco_no_forma_con_motivo() {
        String[][][] g = gridBasic(TIER_1);
        g[0][0][0] = TIER_1;
        ScaffoldPattern.Validation v = ScaffoldPattern.validateFramed(g, 1);
        assertFalse(v.formed());
        assertTrue(v.reason(), v.reason().contains("marco"));
    }

    @Test
    public void sin_modulo_central_no_forma() {
        String[][][] g = gridBasic(TIER_1);
        g[1][1][1] = "minecraft:cobblestone";
        ScaffoldPattern.Validation v = ScaffoldPattern.validateFramed(g, 1);
        assertFalse(v.formed());
        assertNull(v.module());
    }

    @Test
    public void cada_modulo_forma_e_informa() {
        for (String module : new String[]{ScaffoldPattern.SMELTER_ID, ScaffoldPattern.WASHER_ID,
                ScaffoldPattern.CENTRIFUGE_ID, ScaffoldPattern.COKE_OVEN_ID,
                ScaffoldPattern.COMPACTOR_ID, ScaffoldPattern.BOILER_ID}) {
            String[][][] g = gridBasic(TIER_1);
            g[1][1][1] = module;
            ScaffoldPattern.Validation v = ScaffoldPattern.validateFramed(g, 1);
            assertTrue(module, v.formed());
            assertEquals(module, v.module());
        }
    }

    @Test
    public void puerto_en_hatch_lateral_forma() {
        String[][][] g = gridBasic(TIER_1);
        g[1][1][2] = ScaffoldPattern.FLUID_INPUT_ID; // cara este, controlador al norte
        ScaffoldPattern.Validation v = ScaffoldPattern.validateFramed(g, 1);
        assertTrue(v.formed());
        assertEquals(3, v.size());
    }

    @Test
    public void puerto_en_arista_ya_no_forma_ruptura_limpia() {
        String[][][] g = gridBasic(TIER_1);
        g[1][0][0] = ScaffoldPattern.FLUID_OUTPUT_ID;
        ScaffoldPattern.Validation v = ScaffoldPattern.validateFramed(g, 1);
        assertFalse(v.formed());
        assertTrue(v.reason(), v.reason().contains("hatch"));
    }

    @Test
    public void puerto_en_base_ya_no_forma() {
        String[][][] g = gridBasic(TIER_1);
        g[0][2][0] = ScaffoldPattern.FLUID_INPUT_ID;
        assertFalse(ScaffoldPattern.validateFramed(g, 1).formed());
    }

    @Test
    public void andamio_mezclado_no_forma_con_motivo() {
        String[][][] g = gridBasic(TIER_1);
        g[2][0][1] = "minecraft:iron_block";
        ScaffoldPattern.Validation v = ScaffoldPattern.validateFramed(g, 1);
        assertFalse(v.formed());
        assertTrue(v.reason(), v.reason().contains("mezclado"));
    }

    @Test
    public void rejilla_nula_o_mal_dimensionada_no_forma() {
        assertFalse(ScaffoldPattern.validateFramed(null, 1).formed());
        assertFalse(ScaffoldPattern.validateFramed(new String[2][3][3], 1).formed());
        assertFalse(ScaffoldPattern.validateFramed(gridBasic(TIER_1), 3).formed());
    }

    // ------------------------------------------------------------------
    // Nivel mid 5x5x3
    // ------------------------------------------------------------------

    @Test
    public void mid_forma_tier1_con_dos_salidas() {
        ScaffoldPattern.Validation v = ScaffoldPattern.validateFramed(gridMid(TIER_1), 2);
        assertTrue(v.formed());
        assertEquals(1, v.tier());
        assertEquals(5, v.size());
        assertEquals(ScaffoldPattern.CRUSHER_ID, v.module());
    }

    @Test
    public void mid_hierro_tier2() {
        assertEquals(2, ScaffoldPattern.validateFramed(gridMid("minecraft:iron_block"), 2).tier());
    }

    @Test
    public void mid_sin_segunda_salida_forma() {
        String[][][] g = gridMid(TIER_1);
        g[0][2][3] = TIER_1;
        assertTrue(ScaffoldPattern.validateFramed(g, 2).formed());
    }

    @Test
    public void mid_salidas_extra_en_cualquier_brazo_de_la_base() {
        // Los 4 brazos de la base aceptan tolva/salida (no solo el este).
        int[][] brazos = {{2, 1}, {2, 3}, {1, 2}, {3, 2}};
        for (int[] b : brazos) {
            String[][][] g = gridMid(TIER_1);
            g[0][2][3] = TIER_1;
            g[0][b[0]][b[1]] = ScaffoldPattern.HOPPER_ID;
            assertTrue("brazo base " + b[0] + "," + b[1],
                    ScaffoldPattern.validateFramed(g, 2).formed());
        }
    }

    @Test
    public void mid_dos_controladores_no_forma() {
        String[][][] g = gridMid(TIER_1);
        g[1][2][4] = ScaffoldPattern.CONTROLLER_ID;
        assertFalse(ScaffoldPattern.validateFramed(g, 2).formed());
    }

    @Test
    public void mid_controlador_en_brazo_no_forma() {
        // El controlador va en el CENTRO de la cara, no en un brazo.
        String[][][] g = gridMid(TIER_1);
        g[1][0][2] = TIER_1;
        g[1][0][1] = ScaffoldPattern.CONTROLLER_ID;
        assertFalse(ScaffoldPattern.validateFramed(g, 2).formed());
    }

    @Test
    public void mid_sin_embudo_no_forma() {
        String[][][] g = gridMid(TIER_1);
        g[2][2][2] = ScaffoldPattern.AIR_ID;
        assertFalse(ScaffoldPattern.validateFramed(g, 2).formed());
    }

    @Test
    public void mid_sin_marco_no_forma_con_motivo() {
        String[][][] g = gridMid(TIER_1);
        g[2][4][4] = TIER_1;
        ScaffoldPattern.Validation v = ScaffoldPattern.validateFramed(g, 2);
        assertFalse(v.formed());
        assertTrue(v.reason(), v.reason().contains("marco"));
    }

    @Test
    public void mid_puerto_en_brazo_forma() {
        String[][][] g = gridMid(TIER_1);
        g[1][0][1] = ScaffoldPattern.FLUID_OUTPUT_ID; // brazo norte (no centro)
        assertTrue(ScaffoldPattern.validateFramed(g, 2).formed());
    }

    @Test
    public void mid_puerto_en_interior_no_forma() {
        String[][][] g = gridMid(TIER_1);
        g[1][1][2] = ScaffoldPattern.FLUID_INPUT_ID; // enterrado: las pipes no llegan
        ScaffoldPattern.Validation v = ScaffoldPattern.validateFramed(g, 2);
        assertFalse(v.formed());
        assertNotNull(v.reason());
    }

    @Test
    public void mid_sin_salida_principal_no_forma() {
        String[][][] g = gridMid(TIER_1);
        g[0][2][2] = TIER_1;
        assertFalse(ScaffoldPattern.validateFramed(g, 2).formed());
    }
}
