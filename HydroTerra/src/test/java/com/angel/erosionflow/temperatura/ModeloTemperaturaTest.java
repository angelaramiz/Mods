package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.materiales.TablaMateriales;
import org.junit.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.Assert.*;

/** H3-F1: modelo analítico de calentamiento/enfriamiento, masa y multiplicador. */
public class ModeloTemperaturaTest {

    private static final double EPS = 1e-6;

    private static Material hierro() {
        return Materiales.porId("iron").orElseThrow();
    }

    @Test
    public void enfriamientoAnaliticoEnTresMomentosYConvergenciaSinPasarse() {
        double t0 = 1500.0;
        double tau = 500.0;
        // t = 0: conserva T0
        assertEquals(t0, ModeloTemperatura.enfriar(t0, 0.0, tau), EPS);
        // intermedio: Tamb + (T0-Tamb) e^(-t/tau)
        double esperado = 20.0 + (t0 - 20.0) * Math.exp(-250.0 / tau);
        assertEquals(esperado, ModeloTemperatura.enfriar(t0, 20.0, 250.0, tau), EPS);
        // t largo: converge al ambiente sin bajar de él ni pasarse
        double largo = ModeloTemperatura.enfriar(t0, 20.0, 100_000.0, tau);
        assertTrue("debe converger al ambiente", Math.abs(largo - 20.0) < 1e-6);
        assertTrue("nunca por debajo del ambiente", largo >= 20.0);
        assertTrue("monótono", largo <= esperado && esperado <= t0);
        // objeto ya a ambiente no se enfría por debajo
        assertEquals(20.0, ModeloTemperatura.enfriar(20.0, 20.0, 1000.0, tau), EPS);
        // entradas inválidas no producen NaN/negativos
        assertEquals(20.0, ModeloTemperatura.enfriar(Double.NaN, 20.0, 10, tau), EPS);
        assertEquals(t0, ModeloTemperatura.enfriar(t0, 20.0, -5, tau), EPS);
    }

    @Test
    public void calentamientoNuncaSuperaLaTemperaturaDeLaFuente() {
        double fuente = 900.0;
        double t = 20.0;
        for (int i = 0; i < 100; i++) {
            t = ModeloTemperatura.calentar(t, fuente, 100.0, 300.0);
            assertTrue("no supera la fuente", t <= fuente + EPS);
            assertTrue("no baja", t >= 20.0 - EPS);
        }
        assertTrue("se acerca a la fuente", t > fuente - 1.0);
        // fuente más fría que el objeto no lo calienta
        assertEquals(800.0, ModeloTemperatura.calentar(800.0, 600.0, 1000.0, 100.0), EPS);
        // límite de fuente aplicado a temperaturas
        assertEquals(900.0, ModeloTemperatura.limitarAFuente(1200.0, 900.0), EPS);
    }

    @Test
    public void lingoteDeHierroA1500TardaEntreUnoYDosMinutosEnSerSeguro() {
        Material hierro = hierro();
        double tau = ModeloTemperatura.tauTicks(hierro, ModeloTemperatura.MASA_LINGOTE_MB, 1.0);
        double ticks = ModeloTemperatura.tiempoHastaSeguro(hierro,
                ModeloTemperatura.MASA_LINGOTE_MB, 1500.0, 1.0);
        assertTrue("90 s aprox (1800 ticks), fue " + ticks, ticks >= 1200 && ticks <= 2400);
        assertEquals(1800.0, ticks, 1.0);
        double segundos = ticks / 20.0;
        assertTrue("entre 1 y 2 minutos: " + segundos, segundos >= 60 && segundos <= 120);
        // temperatura real a los 90 s ya es segura (<= 50 °C)
        double t = ModeloTemperatura.enfriar(1500.0, 20.0, ticks, tau);
        assertTrue(t <= 50.0 + 1e-6);
        assertEquals(50.0, t, 1e-3);
    }

    @Test
    public void bloqueTardaClaramenteMasQueElLingote() {
        Material hierro = hierro();
        double tauLingote = ModeloTemperatura.tauTicks(hierro, ModeloTemperatura.MASA_LINGOTE_MB, 1.0);
        double tauBloque = ModeloTemperatura.tauTicks(hierro, ModeloTemperatura.MASA_BLOQUE_MB, 1.0);
        assertEquals("1 bloque = 9 lingotes = 1,296 mB / 144 mB", 9.0, tauBloque / tauLingote, 1e-9);
        double ticksLingote = ModeloTemperatura.tiempoHastaSeguro(hierro, 144, 1500, 1.0);
        double ticksBloque = ModeloTemperatura.tiempoHastaSeguro(hierro, 1296, 1500, 1.0);
        assertEquals(9.0 * ticksLingote, ticksBloque, 2.0);
        double tLingote = ModeloTemperatura.enfriar(1500, 20, 1800, tauLingote);
        double tBloque = ModeloTemperatura.enfriar(1500, 20, 1800, tauBloque);
        assertTrue("a los 90 s el bloque sigue mucho más caliente (" + tBloque + " vs " + tLingote + ")",
                tBloque > tLingote + 300.0);
        // lámina = 144 mB, igual que lingote
        assertEquals(tauLingote, ModeloTemperatura.tauTicks(hierro, ModeloTemperatura.MASA_LAMINA_MB, 1.0), EPS);
    }

    @Test
    public void enfriamientoEnAguaEsRapidoEnPocosSegundos() {
        Material hierro = hierro();
        double tau = ModeloTemperatura.tauTicks(hierro, 144, 1.0);
        double enAgua = ModeloTemperatura.tiempoHasta(1500.0, 50.0, 20.0,
                tau * ModeloTemperatura.FACTOR_TAU_AGUA);
        assertTrue("pocos segundos en agua: " + (enAgua / 20.0) + " s", enAgua < 100.0);
        assertTrue("no instantáneo", enAgua > 10.0);
        assertTrue(ModeloTemperatura.enfriarEnAgua(1500, 20, 60, tau) < 60.0);
        // comparado con aire, mucho más rápido
        double enAire = ModeloTemperatura.tiempoHasta(1500.0, 50.0, 20.0, tau);
        assertTrue(enAgua < enAire / 10.0);
    }

    @Test
    public void multiplicadorGlobalAceleraOAmbosProcesosYSeSanea() {
        Material hierro = hierro();
        double tau1 = ModeloTemperatura.tauTicks(hierro, 144, 1.0);
        double tau2 = ModeloTemperatura.tauTicks(hierro, 144, 2.0);
        assertEquals("2 = doble velocidad (mitad de τ)", tau1 / 2.0, tau2, EPS);
        double t1 = ModeloTemperatura.tiempoHastaSeguro(hierro, 144, 1500, 1.0);
        double t2 = ModeloTemperatura.tiempoHastaSeguro(hierro, 144, 1500, 2.0);
        assertEquals(t1 / 2.0, t2, 1.0);
        // calentamiento también responde al multiplicador
        double cal1 = ModeloTemperatura.calentar(20, 900, 200, tau1);
        double cal2 = ModeloTemperatura.calentar(20, 900, 200, tau2);
        assertTrue("a doble velocidad calienta más rápido", cal2 > cal1);
        // multiplicador inválido o nulo se normaliza a 1
        assertEquals(1.0, ModeloTemperatura.velocidadSegura(0), EPS);
        assertEquals(1.0, ModeloTemperatura.velocidadSegura(-3), EPS);
        assertEquals(1.0, ModeloTemperatura.velocidadSegura(Double.NaN), EPS);
        assertEquals(tau1, ModeloTemperatura.tauTicks(hierro, 144, 0), EPS);
        assertTrue(ModeloTemperatura.tauTicks(hierro, 144, 1e9) > 0);
    }

    @Test
    public void laTablaDeMaterialesActivaCambiaElComportamiento() {
        Material hierro = hierro();
        Map<String, Material> nueva = new LinkedHashMap<>(Materiales.tablaPorDefecto().mapa());
        Material caliente = new Material("iron", "Hierro", 1700, 1700, 0.9, 80.4, 4.0,
                hierro.tipo(), false, false, "prueba");
        nueva.put("iron", caliente);
        double tauConTabla = ModeloTemperatura.tauTicks(caliente, 144, 1.0);
        double tauBase = ModeloTemperatura.tauTicks(hierro, 144, 1.0);
        assertTrue("mayor cp = mayor τ", tauConTabla > tauBase);
        // el estado fundido usa el nuevo punto de fusión
        assertEquals(EstadoTermico.FUNDIDO, ModeloTemperatura.estado(1700, caliente));
        assertEquals(EstadoTermico.AL_ROJO, ModeloTemperatura.estado(1600, caliente));
        assertEquals(EstadoTermico.FUNDIDO, ModeloTemperatura.estado(1600, hierro));
    }

    @Test
    public void masasEstandarDeForge() {
        assertEquals(144.0, ModeloTemperatura.masaMb(com.angel.erosionflow.materiales.FormaMaterial.LINGOTE), EPS);
        assertEquals(144.0, ModeloTemperatura.masaMb(com.angel.erosionflow.materiales.FormaMaterial.LAMINA), EPS);
        assertEquals(1296.0, ModeloTemperatura.masaMb(com.angel.erosionflow.materiales.FormaMaterial.BLOQUE), EPS);
        // coeficiente de cobre (401) conduce más que hierro (80.4) y ladrillo (0.7): datos de H1
        Material cobre = Materiales.porId("copper").orElseThrow();
        Material ladrillo = Materiales.porId("fire_brick").orElseThrow();
        assertTrue(cobre.conduccionTermica() > hierro().conduccionTermica());
        assertTrue(hierro().conduccionTermica() > ladrillo.conduccionTermica());
    }
}
