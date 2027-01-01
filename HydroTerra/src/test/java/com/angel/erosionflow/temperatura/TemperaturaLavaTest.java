package com.angel.erosionflow.temperatura;

import org.junit.Test;

import static org.junit.Assert.*;

/** H3-F3/F6: curva de lava por profundidad (valores y configuración). */
public class TemperaturaLavaTest {

    @Test
    public void curvaPorDefectoEnSuperficieIntermediosMenos40YBedrock() {
        TemperaturaLava.Parametros p = TemperaturaLava.POR_DEFECTO;
        assertEquals(1200.0, TemperaturaLava.temperatura(63, p), 1e-6);
        assertEquals(1200.0, TemperaturaLava.temperatura(100, p), 1e-6);
        assertEquals(1200.0, TemperaturaLava.temperatura(200, p), 1e-6);
        double y0 = TemperaturaLava.temperatura(0, p);
        assertTrue("y=0 ~1245, fue " + y0, Math.abs(y0 - 1245.0) < 3.0);
        double y20 = TemperaturaLava.temperatura(-20, p);
        assertTrue(y20 > y0 && y20 < 1400);
        double y40 = TemperaturaLava.temperatura(-40, p);
        assertTrue("y=-40 alcanza el punto de fusión del hierro (1538): " + y40, y40 >= 1538.0);
        assertTrue("y=-39 queda por debajo de 1538: " + TemperaturaLava.temperatura(-39, p),
                TemperaturaLava.temperatura(-39, p) < 1538.0);
        assertEquals(2000.0, TemperaturaLava.temperatura(-64, p), 1e-6);
        assertEquals(2000.0, TemperaturaLava.temperatura(-80, p), 1e-6);
        // monótona creciente con la profundidad
        double previa = 1200;
        for (int y = 63; y >= -64; y--) {
            double t = TemperaturaLava.temperatura(y, p);
            assertTrue(t >= previa - 1e-9);
            previa = t;
        }
    }

    @Test
    public void curvaConfigurableCambiaTemperaturasYAlturasYForma() {
        TemperaturaLava.Parametros p = new TemperaturaLava.Parametros(1000, 2500, 50, -50, 2.0);
        assertEquals(1000.0, TemperaturaLava.temperatura(60, p), 1e-6);
        assertEquals(2500.0, TemperaturaLava.temperatura(-60, p), 1e-6);
        double medio = TemperaturaLava.temperatura(0, p); // x=0.5 -> 1000+1500*0.25=1375
        assertEquals(1375.0, medio, 1e-6);
        TemperaturaLava.Parametros otraForma = new TemperaturaLava.Parametros(1000, 2500, 50, -50, 4.0);
        assertTrue(TemperaturaLava.temperatura(0, otraForma) < medio);
    }

    @Test
    public void parametrosInvalidosSeSanean() {
        TemperaturaLava.Parametros p = new TemperaturaLava.Parametros(
                Double.NaN, -5, -64, 100, Double.POSITIVE_INFINITY).seguros();
        assertTrue(p.tempSuperficieC() > 0);
        assertTrue(p.alturaSuperficie() > p.alturaBedrock());
        assertTrue(p.exponente() > 0 && p.exponente() <= 20);
        assertEquals(1200.0, TemperaturaLava.temperatura(63, new TemperaturaLava.Parametros(
                Double.NaN, -5, -64, 100, Double.NaN)), 1e-6);
    }
}
