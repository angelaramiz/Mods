package com.angel.erosionflow.temperatura;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/**
 * H3-F13 adenda H3-F15 (fix ronda 1): conservación EXACTA de masa. Un bloque
 * fundido (81 pepitas / 1,296 mB) se esparce descontando de la fuente el coste
 * de cada celda de flujo; al solidificar o retirar, la suma de bloque +
 * pepitas de fuente + pepitas de flujo debe ser exactamente 81, sin duplicar
 * ni perder metal. Cubre hierro y cobre (y el resto de metales), caída
 * vertical, varias fuentes conectadas y corte/retiro de flujo o de la fuente.
 */
public class ConservacionFundidoTest {

    private static final String[] METALES = {
            "iron", "copper", "gold", "steel", "tin", "lead", "zinc",
            "silver", "bronze", "brass", "aluminum"
    };

    /** Costes del charco plano natural medido: 4 celdas level 2, 8 level 4, 12 level 6. */
    private static List<Integer> costesCharcoPlano() {
        List<Integer> costes = new ArrayList<>();
        for (int i = 0; i < 4; i++) costes.add(MasaFundido.costeFlujo(2));   // 6 pepitas
        for (int i = 0; i < 8; i++) costes.add(MasaFundido.costeFlujo(4));   // 4 pepitas
        for (int i = 0; i < 12; i++) costes.add(MasaFundido.costeFlujo(6));  // 2 pepitas
        return costes;
    }

    @Test
    public void charcoPlanoDeUnBloqueConservaExactamente81Pepitas() {
        List<Integer> costes = costesCharcoPlano();
        int totalFlujos = costes.stream().mapToInt(Integer::intValue).sum();
        assertEquals("el charco plano cuesta 80 pepitas", 80, totalFlujos);
        for (String metal : METALES) {
            int restante = MasaFundido.PEPITAS_POR_BLOQUE; // 81
            for (int coste : costes) {
                int[] despues = MasaFundido.cobrar(new int[]{restante}, coste);
                assertNotNull(metal + ": masa suficiente para el flujo", despues);
                restante = despues[0];
                assertTrue(metal + ": la fuente nunca queda negativa", restante >= 0);
            }
            // En el caso plano: 81 - 80 = 1 pepita restante en la fuente.
            assertEquals(metal + ": fuente con 1 pepita", 1, restante);
            // No puede dar un bloque sólido; suelta su pepita restante.
            assertEquals(metal + ": sin bloque completo", 0, MasaFundido.pepitasBloqueSolido(restante));
            assertEquals(metal + ": la fuente suelta 1 pepita", 1,
                    MasaFundido.pepitasFuenteAlSolidificar(restante));
            long recuperado = MasaFundido.pepitasBloqueSolido(restante)
                    + MasaFundido.pepitasFuenteAlSolidificar(restante) + totalFlujos;
            assertEquals(metal + ": total exacto 81 pepitas", 81, recuperado);
            assertEquals(metal + ": 1,296 mB exactos", 1296.0,
                    MasaFundido.masaTotalPepitas(MasaFundido.pepitasFuenteAlSolidificar(restante),
                            costes.stream().mapToInt(Integer::intValue).toArray(),
                            new int[]{MasaFundido.pepitasBloqueSolido(restante)}) * MasaFundido.MB_POR_PEPITA,
                    1e-9);
        }
    }

    @Test
    public void fuenteSinFlujoDaBloqueCompletoDe81Pepitas() {
        for (String metal : METALES) {
            int restante = MasaFundido.PEPITAS_POR_BLOQUE;
            assertEquals(metal + ": bloque completo", 81, MasaFundido.pepitasBloqueSolido(restante));
            assertEquals(metal + ": sin pepitas sueltas", 0, MasaFundido.pepitasFuenteAlSolidificar(restante));
            assertEquals(81, MasaFundido.masaTotalPepitas(restante, new int[0], new int[0]));
        }
        // Una fuente con 80 ya no da bloque: suelta 80 pepitas.
        assertEquals(0, MasaFundido.pepitasBloqueSolido(80));
        assertEquals(80, MasaFundido.pepitasFuenteAlSolidificar(80));
        assertEquals(0, MasaFundido.pepitasFuenteAlSolidificar(0));
    }

    @Test
    public void variasFuentesConectadasConservanLaSuma() {
        // Dos fuentes de 81 cada una comparten el flujo: el coste se reparte.
        int[] fuentes = {81, 81};
        int totalCobrado = 0;
        for (int i = 0; i < 20; i++) { // 20 celdas de coste 6 = 120 pepitas
            int coste = 6;
            int[] despues = MasaFundido.cobrar(fuentes, coste);
            assertNotNull("hay masa entre ambas fuentes", despues);
            fuentes = despues;
            totalCobrado += coste;
        }
        assertEquals(162, sum(fuentes) + totalCobrado);
        // Al solidificar cada fuente por separado: una quedó <81 (pepitas) y otra puede dar bloque.
        long recuperado = totalCobrado;
        for (int r : fuentes) {
            recuperado += MasaFundido.pepitasBloqueSolido(r) + MasaFundido.pepitasFuenteAlSolidificar(r);
        }
        assertEquals("2 bloques = 162 pepitas exactas", 162, recuperado);
        assertEquals(2 * 1296.0, recuperado * MasaFundido.MB_POR_PEPITA, 1e-9);

        // Cuando entre todas no alcanza, no se cobra nada ni se crea la celda.
        int[] casiAgotadas = {2, 3};
        assertFalse(MasaFundido.puedeCobrar(casiAgotadas, 6));
        assertNull(MasaFundido.cobrar(casiAgotadas, 6));
        assertArrayEquals(new int[]{2, 3}, casiAgotadas);
        // Exacto: 2+4=6 sí alcanza.
        int[] exactas = MasaFundido.cobrar(new int[]{2, 4}, 6);
        assertArrayEquals(new int[]{0, 0}, exactas);
    }

    @Test
    public void caidaVerticalRestaMasaYCortaAlAgotarse() {
        int restante = 81;
        int celdasCaida = 0;
        // Cada celda de caída (level 8, llenado 8) cuesta 8 pepitas.
        while (true) {
            int[] despues = MasaFundido.cobrar(new int[]{restante}, MasaFundido.costeFlujo(8));
            if (despues == null) break;
            restante = despues[0];
            celdasCaida++;
            assertTrue("tope de seguridad", celdasCaida < 100);
        }
        assertEquals("10 celdas de caída x 8 = 80 pepitas", 10, celdasCaida);
        assertEquals("queda 1 pepita en la fuente", 1, restante);
        assertEquals("la celda 11 no se crea (no hay masa)", 1, restante);
        long recuperado = celdasCaida * 8L + MasaFundido.pepitasFuenteAlSolidificar(restante);
        assertEquals(81, recuperado);
        // Si la caída se corta a la mitad (p. ej. 4 celdas), las 4 devuelven 32 y la fuente conserva 49.
        int r2 = 81 - 4 * 8;
        assertEquals(49, r2);
        assertEquals(81, 4 * 8 + MasaFundido.pepitasFuenteAlSolidificar(r2)
                + MasaFundido.pepitasBloqueSolido(r2));
    }

    @Test
    public void cortarRetirarFlujoOFuenteNuncaPierdeNiDuplica() {
        List<Integer> costes = costesCharcoPlano();
        int[] fuentes = {81};

        // Se cobran todas las celdas del charco (80 peplitas); fuente queda en 1.
        List<Integer> asignadas = new ArrayList<>();
        for (int coste : costes) {
            int[] despues = MasaFundido.cobrar(fuentes, coste);
            assertNotNull(despues);
            fuentes = despues;
            asignadas.add(coste);
        }
        assertEquals(1, fuentes[0]);

        // Caso A: se corta/retira una celda de flujo antes de solidificar (devuelve su coste).
        int retirada = asignadas.remove(0); // 6 pepitas
        assertEquals(6, retirada);
        long totalEnJuego = fuentes[0] + retirada + sum(asignadas);
        assertEquals("tras cortar una celda de flujo", 81, totalEnJuego);
        // La fuente con 1 pepita no puede pagar una celda nueva de coste 6.
        assertNull(MasaFundido.cobrar(fuentes, 6));

        // Caso B: se retira también la fuente antes de solidificar: devuelve sus 1 pepita restante.
        int deFuente = MasaFundido.pepitasFuenteAlSolidificar(fuentes[0]);
        assertEquals(1, deFuente);
        assertEquals(81, retirada + sum(asignadas) + deFuente);

        // Caso C: se retira la fuente primero, con todo el flujo aún presente:
        // fuente 1 + flujos 80 = 81 (los flujos devuelven lo ya cobrado, no masa nueva).
        int[] f2 = {81};
        List<Integer> asig2 = new ArrayList<>();
        for (int coste : costes) {
            f2 = MasaFundido.cobrar(f2, coste);
            asig2.add(coste);
        }
        int fuenteRetirada = MasaFundido.pepitasFuenteAlSolidificar(f2[0]);
        assertEquals(81, fuenteRetirada + sum(asig2));
    }

    @Test
    public void masaTotalEquivaleA1296mBPorBloqueYCostesCoincidenConNiveles() {
        assertEquals(81, MasaFundido.PEPITAS_POR_BLOQUE);
        assertEquals(16.0, MasaFundido.MB_POR_PEPITA, 1e-9);
        assertEquals(1296.0, 81 * MasaFundido.MB_POR_PEPITA, 1e-9);
        for (int level = 1; level <= 7; level++) {
            assertEquals(8 - level, MasaFundido.costeFlujo(level));
        }
        assertEquals(8, MasaFundido.costeFlujo(8));
        assertEquals(1, MasaFundido.costeFlujo(15));
        assertEquals(0, MasaFundido.costeFlujo(0));
    }

    private static int sum(List<Integer> v) {
        int s = 0;
        for (int x : v) s += x;
        return s;
    }

    private static int sum(int[] v) {
        int s = 0;
        for (int x : v) s += x;
        return s;
    }
}
