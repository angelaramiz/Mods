package com.angel.erosionflow.temperatura;

import org.junit.Test;

import static org.junit.Assert.*;

/** H3-F3: máximos por fuente, coque con/sin aire forzado y lava por altura. */
public class FuentesCalorTest {

    @Test
    public void maximosPorDefectoDeCadaFuente() {
        FuentesCalor.Limites l = FuentesCalor.Limites.POR_DEFECTO;
        assertEquals(600.0, l.fogataC(), 1e-9);
        assertEquals(900.0, l.carbonVegetalC(), 1e-9);
        assertEquals(1150.0, l.carbonVegetalFuelleC(), 1e-9);
        assertEquals(1200.0, l.carbonMineralC(), 1e-9);
        assertEquals(1350.0, l.carbonMineralFuelleC(), 1e-9);
        assertEquals(1400.0, l.coqueC(), 1e-9);
        assertEquals(1650.0, l.coqueAireForzadoC(), 1e-9);
        assertTrue("coque con aire forzado funde acero/hierro",
                l.coqueAireForzadoC() > 1538.0);
    }

    @Test
    public void maximaPorTipoConYSinAireForzado() {
        assertEquals(600.0, FuentesCalor.maxima(FuentesCalor.TipoFuente.FOGATA, false), 1e-9);
        assertEquals("la fogata no sube con fuelle", 600.0,
                FuentesCalor.maxima(FuentesCalor.TipoFuente.FOGATA, true), 1e-9);
        assertEquals(900.0, FuentesCalor.maxCarbonVegetal(false), 1e-9);
        assertEquals(1150.0, FuentesCalor.maxCarbonVegetal(true), 1e-9);
        assertTrue("carbón vegetal con fuelle funde cobre (1085 °C)",
                FuentesCalor.maxCarbonVegetal(true) >= 1085.0);
        assertEquals(1200.0, FuentesCalor.maxCarbonMineral(false), 1e-9);
        assertEquals(1350.0, FuentesCalor.maxCarbonMineral(true), 1e-9);
        assertEquals(1400.0, FuentesCalor.maxCoque(false), 1e-9);
        assertEquals(1650.0, FuentesCalor.maxCoque(true), 1e-9);
        // la lava usa la curva de profundidad, no un valor duplicado
        assertEquals(TemperaturaLava.temperatura(63), FuentesCalor.maxLava(63), 1e-9);
        assertEquals(TemperaturaLava.temperatura(-64), FuentesCalor.maxLava(-64), 1e-9);
        assertEquals(1200.0, FuentesCalor.maxLava(100), 1e-9);
        assertEquals(2000.0, FuentesCalor.maxLava(-70), 1e-9);
    }

    @Test
    public void combustiblesDeFuelTiersYApagados() {
        assertEquals(FuentesCalor.TipoFuente.CARBON_VEGETAL,
                FuentesCalor.tipoDeCombustible("charcoal"));
        assertEquals(FuentesCalor.TipoFuente.CARBON_MINERAL,
                FuentesCalor.tipoDeCombustible("coal"));
        assertEquals(FuentesCalor.TipoFuente.COQUE,
                FuentesCalor.tipoDeCombustible("coke"));
        assertEquals(FuentesCalor.TipoFuente.COQUE,
                FuentesCalor.tipoDeCombustible("medium_coke_pile"));
        assertNull(FuentesCalor.tipoDeCombustible("iron_ingot"));
        // sin combustible/fogata apagada no se calienta por encima del ambiente
        assertEquals(ModeloTemperatura.AMBIENTE_C,
                FuentesCalor.maxParaCombustible("iron_ingot", true), 1e-9);
        assertEquals(ModeloTemperatura.AMBIENTE_C,
                FuentesCalor.fuenteApagada(), 1e-9);
        assertEquals(1650.0, FuentesCalor.maxParaCombustible("coke", true), 1e-9);
        assertEquals(600.0, FuentesCalor.maxima(FuentesCalor.TipoFuente.FOGATA, false, 999), 1e-9);
    }

    @Test
    public void limitesSegurosAnteValoresRaros() {
        FuentesCalor.Limites malos = new FuentesCalor.Limites(-1, Double.NaN, 0, 100, 1200, 1400, 1300);
        FuentesCalor.Limites s = malos.seguros();
        assertEquals(600.0, s.fogataC(), 1e-9);
        assertEquals(900.0, s.carbonVegetalC(), 1e-9);
        assertTrue(s.carbonVegetalFuelleC() >= s.carbonVegetalC());
        assertTrue(s.carbonMineralFuelleC() >= s.carbonMineralC());
        assertTrue(s.coqueAireForzadoC() >= s.coqueC());
    }
}
