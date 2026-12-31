package com.angel.erosionflow.lith;

import org.junit.Test;

import static org.junit.Assert.*;

/**
 * TDD-RED: compuerta pura de tick extraída de {@link LithificationTicker}.
 *
 * <p>La lógica de gating ({@code tickCount % interval}) hoy vive acoplada a
 * {@code EFConfig} + {@code ServerLevel} y no es verificable en unit test.
 * Estos tests definen el contrato de la clase pura {@code TickGate} que aún
 * no existe: deben fallar (ni siquiera compilar) hasta implementarla.</p>
 */
public class TickGateTest {

    @Test
    public void defaultInterval_es20_comoLaConfig() {
        assertEquals(20, TickGate.DEFAULT_INTERVAL);
    }

    @Test
    public void normalizeInterval_respetaRangoValido() {
        assertEquals(1, TickGate.normalizeInterval(1));
        assertEquals(20, TickGate.normalizeInterval(20));
        assertEquals(1200, TickGate.normalizeInterval(1200));
    }

    @Test
    public void normalizeInterval_noPositivo_devuelveDefault() {
        assertEquals(20, TickGate.normalizeInterval(0));
        assertEquals(20, TickGate.normalizeInterval(-1));
        assertEquals(20, TickGate.normalizeInterval(Integer.MIN_VALUE));
    }

    @Test
    public void shouldTick_multiploDelIntervalo_true() {
        assertTrue(TickGate.shouldTick(0, 20));
        assertTrue(TickGate.shouldTick(20, 20));
        assertTrue(TickGate.shouldTick(40, 20));
        assertTrue(TickGate.shouldTick(1200, 1200));
    }

    @Test
    public void shouldTick_noMultiplo_false() {
        assertFalse(TickGate.shouldTick(1, 20));
        assertFalse(TickGate.shouldTick(21, 20));
        assertFalse(TickGate.shouldTick(19, 20));
        assertFalse(TickGate.shouldTick(1201, 1200));
    }

    @Test
    public void shouldTick_intervaloUno_siempreTrue() {
        assertTrue(TickGate.shouldTick(0, 1));
        assertTrue(TickGate.shouldTick(1, 1));
        assertTrue(TickGate.shouldTick(137, 1));
    }

    @Test
    public void shouldTick_intervaloNoPositivo_normalizaADefault() {
        assertTrue(TickGate.shouldTick(20, 0));
        assertFalse(TickGate.shouldTick(21, 0));
        assertTrue(TickGate.shouldTick(40, -5));
        assertFalse(TickGate.shouldTick(41, -5));
    }

    @Test
    public void shouldTick_tickNegativo_false_documentaSemanticaDeModulo() {
        // CommonEvents enmascara con & Integer.MAX_VALUE, así que en
        // producción el tick nunca es negativo; esto fija la semántica.
        assertFalse(TickGate.shouldTick(-1, 20));
    }

    @Test
    public void staggerOffset_chunkOrigen_esCero() {
        assertEquals(0, TickGate.staggerOffset(0, 0, 20));
    }

    @Test
    public void staggerOffset_siempreDentroDelIntervalo() {
        assertEquals(0, TickGate.staggerOffset(0, 0, 20));
        assertEquals(Math.floorMod(31 * 5 + 3, 20), TickGate.staggerOffset(5, 3, 20));
        assertEquals(Math.floorMod(31 * -3 + 7, 20), TickGate.staggerOffset(-3, 7, 20));
        assertEquals(0, TickGate.staggerOffset(123, -456, 1));
    }

    @Test
    public void staggerOffset_intervaloNoPositivo_usaDefault() {
        assertEquals(TickGate.staggerOffset(5, 3, 20), TickGate.staggerOffset(5, 3, 0));
        assertEquals(TickGate.staggerOffset(5, 3, 20), TickGate.staggerOffset(5, 3, -5));
    }

    @Test
    public void shouldTickForChunk_reparteChunksEnTicksDistintos() {
        // Con intervalo 20, el chunk (0,0) toca en tick 0 pero el (-3,7)
        // (offset 14) no; le toca en tick 6 (6 + 14 = 20).
        assertTrue(TickGate.shouldTickForChunk(0, 0, 0, 20));
        assertFalse(TickGate.shouldTickForChunk(0, -3, 7, 20));
        assertTrue(TickGate.shouldTickForChunk(6, -3, 7, 20));
    }

    @Test
    public void shouldTickForChunk_intervaloUno_siempreTrue() {
        assertTrue(TickGate.shouldTickForChunk(0, 4, -9, 1));
        assertTrue(TickGate.shouldTickForChunk(137, 4, -9, 1));
    }

    // ------------------------------------------------------------------
    // TDD-RED: muestreo determinista de columnas extraído de
    // LithificationTicker (base + i*53 módulo 256). Ese cálculo debería
    // vivir aquí siendo puro y testeable, como el resto de la compuerta.
    // ------------------------------------------------------------------

    @Test
    public void sampleIndices_casoBase_tickYChunkOrigen() {
        // tick 0, chunk (0,0): base 0, salidas (i*53) mod 256.
        assertArrayEquals(new int[]{0, 53, 106, 159, 212, 9, 62, 115,
                168, 221, 18, 71, 124, 177, 230, 27}, TickGate.sampleIndices(0, 0, 0, 16));
    }

    @Test
    public void sampleIndices_desfasaPorChunkConLosMismosPesos() {
        // Pesos heredados del ticker: tickCount*31 + chunkX*17 + chunkZ.
        // chunk (1,1), tick 0 → base 18.
        assertEquals(18, TickGate.sampleIndices(0, 1, 1, 1)[0]);
        assertEquals(18, TickGate.sampleIndices(0, 1, 1, 16)[0]);
    }

    @Test
    public void sampleIndices_esDeterminista() {
        assertArrayEquals(TickGate.sampleIndices(7, 3, -2, 16), TickGate.sampleIndices(7, 3, -2, 16));
    }

    @Test
    public void sampleIndices_dejarTendidosDistintosEntreTicks() {
        assertFalse(java.util.Arrays.equals(
                TickGate.sampleIndices(0, 0, 0, 16), TickGate.sampleIndices(1, 0, 0, 16)));
        assertFalse(java.util.Arrays.equals(
                TickGate.sampleIndices(0, 0, 0, 16), TickGate.sampleIndices(100, 0, 0, 16)));
        assertFalse(java.util.Arrays.equals(
                TickGate.sampleIndices(0, 0, 0, 16), TickGate.sampleIndices(0, 0, 5, 16)));
    }

    @Test
    public void sampleIndices_las16Muestras_noRepitenCelda() {
        // 53 es coprimo con 256: los primeros 16 índices saltan a celdas distintas.
        int[] indices = TickGate.sampleIndices(42, -7, 5, 16);
        java.util.Set<String> celdas = new java.util.HashSet<>();
        for (int idx : indices) {
            assertTrue("índice fuera de [0,256): " + idx, idx >= 0 && idx < 256);
            celdas.add((idx & 15) + "," + ((idx >> 4) & 15));
        }
        assertEquals("el muestreo de un tick debe pisar 16 columnas distintas", 16, celdas.size());
    }

    @Test
    public void sampleIndices_muestrasNoPositivas_devuelveVacio() {
        assertEquals(0, TickGate.sampleIndices(0, 0, 0, 0).length);
        assertEquals(0, TickGate.sampleIndices(0, 0, 0, -3).length);
    }

    @Test
    public void sampleIndices_unaMuestra_unElementoDentroDeRango() {
        int[] out = TickGate.sampleIndices(13, -4, 11, 1);
        assertEquals(1, out.length);
        assertTrue(out[0] >= 0 && out[0] < 256);
    }
}
