package com.angel.erosionflow.temperatura;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

/** H3-F9: daño radiante, prendas, muro refractario y tope. */
public class RadiacionTermicaTest {

    @Test
    public void danioSegunTemperaturaYDistancia() {
        assertEquals(0.0, RadiacionTermica.danioBase(150, 1), 1e-9);
        assertEquals(0.0, RadiacionTermica.danioBase(80, 1), 1e-9);
        double d1 = RadiacionTermica.danioBase(1200, 1);
        double d2 = RadiacionTermica.danioBase(1200, 2);
        double d3 = RadiacionTermica.danioBase(1200, 3);
        assertTrue(d1 > d2 && d2 > d3 && d3 > 0);
        assertEquals(0.0, RadiacionTermica.danioBase(1200, 0), 1e-9);
        assertEquals(0.0, RadiacionTermica.danioBase(1200, 5), 1e-9);
        assertTrue(RadiacionTermica.danioBase(2000, 1) > d1);
        // más cerca de lava profunda hay más daño
        assertTrue(RadiacionTermica.danioBase(TemperaturaLava.temperatura(-64), 1)
                > RadiacionTermica.danioBase(TemperaturaLava.temperatura(63), 1));
    }

    @Test
    public void prendasReducen25_50_y80PorCiento() {
        double base = RadiacionTermica.danioFinal(1200, 1, false, null,
                RadiacionTermica.Prenda.NINGUNA, false, false, false);
        assertEquals(base * 0.75, RadiacionTermica.danioFinal(1200, 1, false, null,
                RadiacionTermica.Prenda.DELANTAL, false, false, false), 1e-9);
        assertEquals(base * 0.50, RadiacionTermica.danioFinal(1200, 1, false, null,
                RadiacionTermica.Prenda.AISLADO, false, false, false), 1e-9);
        assertEquals(base * 0.20, RadiacionTermica.danioFinal(1200, 1, false, null,
                RadiacionTermica.Prenda.TERMICO, false, false, false), 1e-9);
        assertEquals(RadiacionTermica.Prenda.DELANTAL,
                RadiacionTermica.Prenda.porItem("leather_apron"));
        assertEquals(RadiacionTermica.Prenda.AISLADO,
                RadiacionTermica.Prenda.porItem("insulated_suit"));
        assertEquals(RadiacionTermica.Prenda.TERMICO,
                RadiacionTermica.Prenda.porItem("thermal_suit"));
        assertEquals(RadiacionTermica.Prenda.NINGUNA, RadiacionTermica.Prenda.porItem("stone"));
    }

    @Test
    public void muroRefractarioReduceOCambiaPorNivel() {
        double sin = RadiacionTermica.danioFinal(1200, 1, false, null,
                RadiacionTermica.Prenda.NINGUNA, false, false, false);
        double n1 = RadiacionTermica.danioFinal(1200, 1, true, Aislamiento.Nivel.NIVEL_1,
                RadiacionTermica.Prenda.NINGUNA, false, false, false);
        double n2 = RadiacionTermica.danioFinal(1200, 1, true, Aislamiento.Nivel.NIVEL_2,
                RadiacionTermica.Prenda.NINGUNA, false, false, false);
        double n3 = RadiacionTermica.danioFinal(1200, 1, true, Aislamiento.Nivel.NIVEL_3,
                RadiacionTermica.Prenda.NINGUNA, false, false, false);
        assertTrue(n1 < sin && n2 < n1 && n3 == 0.0);
        assertEquals(0.25, RadiacionTermica.factorMuro(Aislamiento.Nivel.NIVEL_1), 1e-9);
        assertEquals(0.10, RadiacionTermica.factorMuro(Aislamiento.Nivel.NIVEL_2), 1e-9);
        assertEquals(0.0, RadiacionTermica.factorMuro(Aislamiento.Nivel.NIVEL_3), 1e-9);
        // muro no refractario bloquea
        assertEquals(0.0, RadiacionTermica.danioFinal(1200, 1, true, Aislamiento.Nivel.NINGUNO,
                RadiacionTermica.Prenda.NINGUNA, false, false, false), 1e-9);
    }

    @Test
    public void creativoEspectadorYResistenciaAlFuegoNoRecibenDano() {
        assertEquals(0.0, RadiacionTermica.danioFinal(2000, 1, false, null,
                RadiacionTermica.Prenda.NINGUNA, true, false, false), 1e-9);
        assertEquals(0.0, RadiacionTermica.danioFinal(2000, 1, false, null,
                RadiacionTermica.Prenda.NINGUNA, false, true, false), 1e-9);
        assertEquals(0.0, RadiacionTermica.danioFinal(2000, 1, false, null,
                RadiacionTermica.Prenda.NINGUNA, false, false, true), 1e-9);
    }

    @Test
    public void variasFuentesTienenTopeComun() {
        double d = RadiacionTermica.danioFinal(1200, 1);
        double total = RadiacionTermica.sumarFuentes(List.of(d, d, d, d, d, d, d, d, d, d));
        assertEquals(RadiacionTermica.CAP_POR_SEGUNDO, total, 1e-9);
        double dLejos = RadiacionTermica.danioFinal(1200, 2);
        assertEquals(dLejos * 2, RadiacionTermica.sumarFuentes(List.of(dLejos, dLejos)), 1e-9);
        assertEquals(0.0, RadiacionTermica.sumarFuentes(List.of()), 1e-9);
        assertEquals(0.0, RadiacionTermica.sumarFuentes(null), 1e-9);
    }
}
