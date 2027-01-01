package com.angel.erosionflow.temperatura;

import org.junit.Test;

import static org.junit.Assert.*;

/** H3-F3: tres niveles de ladrillo refractario, pérdida decreciente y aviso. */
public class AislamientoTest {

    @Test
    public void temperaturasDeUsoDeLosTresNiveles() {
        Aislamiento.Parametros p = Aislamiento.Parametros.POR_DEFECTO;
        assertEquals(1500.0, Aislamiento.temperaturaMaximaUso(Aislamiento.Nivel.NIVEL_1, p), 1e-9);
        assertEquals(1700.0, Aislamiento.temperaturaMaximaUso(Aislamiento.Nivel.NIVEL_2, p), 1e-9);
        assertEquals(2000.0, Aislamiento.temperaturaMaximaUso(Aislamiento.Nivel.NIVEL_3, p), 1e-9);
        assertEquals(Aislamiento.Nivel.NIVEL_1, Aislamiento.nivelDeBloque("erosionflow:fire_clay_bricks"));
        assertEquals(Aislamiento.Nivel.NIVEL_2, Aislamiento.nivelDeBloque("erosionflow:silica_bricks"));
        assertEquals(Aislamiento.Nivel.NIVEL_3, Aislamiento.nivelDeBloque("erosionflow:magnesia_bricks"));
        assertEquals(Aislamiento.Nivel.NINGUNO, Aislamiento.nivelDeBloque("minecraft:stone"));
    }

    @Test
    public void cadaNivelReduceMasLaPerdidaQueElAnterior() {
        double sin = Aislamiento.perdidaBase(Aislamiento.Nivel.NINGUNO, null);
        double n1 = Aislamiento.perdidaBase(Aislamiento.Nivel.NIVEL_1, null);
        double n2 = Aislamiento.perdidaBase(Aislamiento.Nivel.NIVEL_2, null);
        double n3 = Aislamiento.perdidaBase(Aislamiento.Nivel.NIVEL_3, null);
        assertEquals(1.0, sin, 1e-9);
        assertTrue("n1 < sin", n1 < sin);
        assertTrue("n2 < n1", n2 < n1);
        assertTrue("n3 < n2", n3 < n2);
        assertTrue(n3 > 0);
        // τ efectivo mayor con mejor aislamiento: se retiene más calor
        double tau = 1000.0;
        assertTrue(Aislamiento.tauEfectivo(tau, Aislamiento.Nivel.NIVEL_3, 900, null)
                > Aislamiento.tauEfectivo(tau, Aislamiento.Nivel.NIVEL_2, 900, null));
        assertTrue(Aislamiento.tauEfectivo(tau, Aislamiento.Nivel.NIVEL_2, 900, null)
                > Aislamiento.tauEfectivo(tau, Aislamiento.Nivel.NIVEL_1, 900, null));
        assertTrue(Aislamiento.tauEfectivo(tau, Aislamiento.Nivel.NIVEL_1, 900, null)
                > Aislamiento.tauEfectivo(tau, Aislamiento.Nivel.NINGUNO, 900, null));
    }

    @Test
    public void porEncimaDeSuUsoPierdeEficaciaYAvisa() {
        // nivel 1 usa hasta 1500; a 1800 avisa y pierde retención
        Aislamiento.Evaluacion normal = Aislamiento.evaluar(Aislamiento.Nivel.NIVEL_1, 1400, null);
        assertFalse(normal.sobrecalentado());
        assertEquals(0.65, normal.factorPerdida(), 1e-9);
        Aislamiento.Evaluacion excedido = Aislamiento.evaluar(Aislamiento.Nivel.NIVEL_1, 1800, null);
        assertTrue(excedido.sobrecalentado());
        assertTrue(excedido.factorPerdida() > normal.factorPerdida());
        assertTrue(excedido.factorPerdida() <= 1.0);
        // nivel 2 y 3 resisten más
        assertFalse(Aislamiento.evaluar(Aislamiento.Nivel.NIVEL_2, 1600, null).sobrecalentado());
        assertTrue(Aislamiento.evaluar(Aislamiento.Nivel.NIVEL_3, 2100, null).sobrecalentado());
        // el aislamiento no cambia el máximo de la fuente
        assertEquals(600.0, FuentesCalor.maxFogata(), 1e-9);
        assertEquals(600.0, FuentesCalor.maxima(FuentesCalor.TipoFuente.FOGATA, true), 1e-9);
        // evento de ciclos de calor disponible para H19
        EventoCicloCalor ev = new EventoCicloCalor(net.minecraft.core.BlockPos.ZERO,
                Aislamiento.Nivel.NIVEL_1, 1800, 3);
        assertEquals(1800.0, ev.temperaturaC(), 1e-9);
        assertEquals(Aislamiento.Nivel.NIVEL_1, ev.nivel());
        assertEquals(3, ev.ciclos());
    }

    @Test
    public void parametrosSegurosMantienenOrden() {
        Aislamiento.Parametros p = new Aislamiento.Parametros(0, 1000, 500, -1, 0.9, 0.9, 2.0).seguros();
        assertTrue(p.usoTemperaturaNivel1C() > 0);
        assertTrue(p.usoTemperaturaNivel2C() >= p.usoTemperaturaNivel1C());
        assertTrue(p.usoTemperaturaNivel3C() >= p.usoTemperaturaNivel2C());
        assertTrue(p.perdidaNivel1() <= p.perdidaSinAislamiento());
        assertTrue(p.perdidaNivel2() <= p.perdidaNivel1());
        assertTrue(p.perdidaNivel3() <= p.perdidaNivel2());
        assertTrue(p.perdidaNivel3() >= 0.01);
    }
}
