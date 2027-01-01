package com.angel.erosionflow.atmos;

import org.junit.Test;

import static org.junit.Assert.*;

/** H6-F2: dispersión con viento entre chunks, conservación y tope. */
public class DispersionVientoTest {

    private static final float[] SIN_VIENTO = {0.25f, 0.25f, 0.25f, 0.25f};

    @Test
    public void pesosDeViento_primarioDominaYSidesSonMenores() {
        float[] este = AtmosphereSim.windWeights(0f, 1f);
        assertEquals(1f, este[0] + este[1] + este[2] + este[3], 1e-5f);
        assertTrue("+x domina", este[0] > 0.65f);
        assertEquals("nada contraviento", 0f, este[1], 1e-5f);
        assertTrue("los lados son una parte menor", este[2] > 0f && este[2] < este[0] / 3f);
        assertEquals(este[2], este[3], 1e-5f);

        float[] sur = AtmosphereSim.windWeights((float) Math.PI / 2f, 1f);
        assertTrue("+z domina", sur[2] > 0.65f);
        assertEquals(0f, sur[3], 1e-5f);
        assertTrue(sur[0] > 0f && sur[0] < sur[2] / 3f);
        assertEquals(sur[0], sur[1], 1e-5f);

        float[] calma = AtmosphereSim.windWeights(0f, 0f);
        for (int i = 0; i < 4; i++) assertEquals(0.25f, calma[i], 1e-5f);
    }

    @Test
    public void flujo_conViento_mayorParteEnDireccionDelViento() {
        float[] pesos = AtmosphereSim.windWeights(0f, 1f);
        int[] flujos = AtmosphereSim.transferenciasConViento(10000,
                new int[]{0, 0, 0, 0}, new boolean[]{true, true, true, true}, pesos, 1f);
        assertTrue(flujos[0] > 0);
        assertEquals("contraviento (-x) no recibe", 0, flujos[1]);
        assertTrue("la mayor parte va al este (+x): " + flujos[0],
                flujos[0] > flujos[2] + flujos[3]);
        assertTrue(flujos[2] > 0 && flujos[3] > 0);
    }

    /** Simula un paso simultáneo sobre una rejilla 5x5 usando la función pura. */
    private static int[] paso(int[] grid, int n, float angulo, float fuerza, boolean todosCargados) {
        float[] pesos = AtmosphereSim.windWeights(angulo, fuerza);
        int[] next = grid.clone();
        for (int x = 0; x < n; x++) {
            for (int z = 0; z < n; z++) {
                int idx = z * n + x;
                int self = grid[idx];
                if (self <= 0) continue;
                int[] vec = new int[4];
                boolean[] carg = new boolean[4];
                int[] nx = {x + 1, x - 1, x, x};
                int[] nz = {z, z, z + 1, z - 1};
                for (int i = 0; i < 4; i++) {
                    boolean dentro = nx[i] >= 0 && nx[i] < n && nz[i] >= 0 && nz[i] < n;
                    carg[i] = todosCargados && dentro;
                    vec[i] = dentro ? grid[nz[i] * n + nx[i]] : 0;
                }
                int[] flujos = AtmosphereSim.transferenciasConViento(self, vec, carg, pesos, fuerza);
                for (int i = 0; i < 4; i++) {
                    if (flujos[i] <= 0) continue;
                    next[idx] -= flujos[i];
                    if (carg[i]) next[nz[i] * n + nx[i]] += flujos[i];
                }
            }
        }
        return next;
    }

    private static int total(int[] grid) {
        int s = 0;
        for (int v : grid) s += v;
        return s;
    }

    private static double centroideX(int[] grid, int n) {
        long masa = 0, sx = 0;
        for (int z = 0; z < n; z++)
            for (int x = 0; x < n; x++) {
                int v = grid[z * n + x];
                masa += v;
                sx += (long) v * x;
            }
        return masa == 0 ? 2 : sx / (double) masa;
    }

    private static double centroideZ(int[] grid, int n) {
        long masa = 0, sz = 0;
        for (int z = 0; z < n; z++)
            for (int x = 0; x < n; x++) {
                int v = grid[z * n + x];
                masa += v;
                sz += (long) v * z;
            }
        return masa == 0 ? 2 : sz / (double) masa;
    }

    @Test
    public void simulacion_esteYSur_seMuevenEnSuDireccionYConservanMasa() {
        int n = 5;
        int[] este = new int[n * n];
        este[2 * n + 2] = 9000;
        int[] sur = este.clone();
        int masaInicial = total(este);
        for (int paso = 0; paso < 15; paso++) {
            este = paso(este, n, 0f, 0.9f, true);
            sur = paso(sur, n, (float) Math.PI / 2f, 0.9f, true);
        }
        assertEquals("la dispersión conserva la masa", masaInicial, total(este));
        assertEquals(masaInicial, total(sur));
        assertTrue("el centro de masa se movió al este (+x): " + centroideX(este, n),
                centroideX(este, n) > 2.25);
        assertTrue("el centro de masa se movió al sur (+z): " + centroideZ(sur, n),
                centroideZ(sur, n) > 2.25);
        assertTrue("el este no se va al sur", Math.abs(centroideZ(este, n) - 2.0) < 0.2);
        assertTrue("el sur no se va al este", Math.abs(centroideX(sur, n) - 2.0) < 0.2);
    }

    @Test
    public void vecinoDescargado_noRecibeNiCreaEntradas() {
        float[] pesos = AtmosphereSim.windWeights(0f, 1f);
        int[] flujos = AtmosphereSim.transferenciasConViento(5000,
                new int[]{0, 0, 0, 0}, new boolean[]{false, false, false, false}, pesos, 1f);
        for (int f : flujos) assertEquals(0, f);
        // Solo el este cargado: el resto del flujo no sale.
        int[] soloEste = AtmosphereSim.transferenciasConViento(5000,
                new int[]{0, 0, 0, 0}, new boolean[]{true, false, false, false}, pesos, 1f);
        assertTrue(soloEste[0] > 0);
        assertEquals(0, soloEste[1]);
        assertEquals(0, soloEste[2]);
        assertEquals(0, soloEste[3]);
    }

    @Test
    public void respetaTopeDelVecinoYNoPierdeMasa() {
        float[] pesos = AtmosphereSim.windWeights(0f, 1f);
        int[] vecinos = {AtmosphereSim.CAP, AtmosphereSim.CAP, AtmosphereSim.CAP, AtmosphereSim.CAP};
        int[] flujos = AtmosphereSim.transferenciasConViento(5000, vecinos,
                new boolean[]{true, true, true, true}, pesos, 1f);
        for (int f : flujos) assertEquals("vecino lleno no acepta más", 0, f);
        // Un vecino con hueco pequeño recibe solo hasta su hueco.
        int[] vecinos2 = {AtmosphereSim.CAP - 10, 0, 0, 0};
        int[] f2 = AtmosphereSim.transferenciasConViento(5000, vecinos2,
                new boolean[]{true, true, true, true}, pesos, 1f);
        assertEquals(10, f2[0]);
        assertTrue(f2[0] <= 10);
    }

    @Test
    public void sinViento_difusionIsotropicaPequena() {
        int[] flujos = AtmosphereSim.transferenciasConViento(10000,
                new int[]{0, 0, 0, 0}, new boolean[]{true, true, true, true}, SIN_VIENTO, 0f);
        assertEquals(flujos[0], flujos[1]);
        assertEquals(flujos[0], flujos[2]);
        assertEquals(flujos[0], flujos[3]);
        assertTrue(flujos[0] > 0 && flujos[0] < 200);
    }
}
