package com.angel.erosionflow.atmos;

import org.junit.Test;

import static org.junit.Assert.*;

/** H6-F3: captura de cada filtro, capacidad, llenado y subproductos. */
public class FiltrosTest {

    private static Emisiones.Tasa mezcla() {
        return new Emisiones.Tasa(1000, 10, 5, 100, 4, 2, 50, 100, 100);
    }

    @Test
    public void filtroDeCeniza_capturaPolvoCO_yPocoSO2() {
        Filtros.Captura c = Filtros.capturar(Filtros.TipoFiltro.CENIZA, mezcla(), 0, 0, 0, 0);
        assertEquals(85, c.capturado().dust());
        assertEquals(25, c.capturado().co());
        assertEquals(20, c.capturado().so2());
        assertEquals(130, c.carga());
        assertEquals(15, c.restante().dust());
        assertEquals(75, c.restante().co());
        assertEquals(80, c.restante().so2());
        // No captura CO2 ni otros gases.
        assertEquals(1000, c.restante().co2());
        assertEquals(10, c.restante().ch4());
        assertEquals(50, c.restante().steam());
    }

    @Test
    public void filtroDeAzufre_capturaSO2_yMasCO() {
        Filtros.Captura c = Filtros.capturar(Filtros.TipoFiltro.AZUFRE, mezcla(), 0, 0, 0, 0);
        assertEquals(85, c.capturado().so2());
        assertEquals(40, c.capturado().co());
        assertEquals(60, c.capturado().dust());
        assertEquals(185, c.carga());
        assertEquals(15, c.restante().so2());
        assertEquals(60, c.restante().co());
        assertEquals(40, c.restante().dust());
        assertEquals(1000, c.restante().co2());
    }

    @Test
    public void alLlenarse_dejaDeCapturar() {
        for (Filtros.TipoFiltro tipo : Filtros.TipoFiltro.values()) {
            int carga = 0, polvo = 0, so2 = 0, co = 0;
            Emisiones.Tasa entrada = new Emisiones.Tasa(0, 0, 0, 500, 0, 0, 0, 500, 500);
            for (int i = 0; i < 200 && carga < tipo.capacidad; i++) {
                Filtros.Captura c = Filtros.capturar(tipo, entrada, carga, polvo, so2, co);
                int capturadoTotal = c.capturado().totalDanino();
                assertTrue("captura nunca supera la capacidad: " + carga + "+" + capturadoTotal + " > " + tipo.capacidad,
                        c.carga() <= tipo.capacidad);
                carga = c.carga(); polvo = c.polvo(); so2 = c.so2(); co = c.co();
            }
            assertEquals("el filtro se llena hasta su capacidad", tipo.capacidad, carga);
            Filtros.Captura lleno = Filtros.capturar(tipo, entrada, carga, polvo, so2, co);
            assertTrue("lleno no captura nada", lleno.capturado().vacia());
            assertEquals(entrada, lleno.restante());
            assertEquals(tipo.capacidad, lleno.carga());
        }
    }

    @Test
    public void subproductos_salenDelPolvoYDElSO2Capturados() {
        int escoria = Filtros.escoriaDe(240);
        int azufre = Filtros.azufreDe(90);
        assertTrue(escoria >= 1);
        assertTrue(azufre >= 1);
        assertEquals(0, Filtros.escoriaDe(0));
        assertEquals(0, Filtros.azufreDe(29));
        assertEquals(1, Filtros.azufreDe(30));
        // Captura real de un filtro de ceniza hasta llenarlo y subproductos resultantes.
        int carga = 0, polvo = 0, so2 = 0, co = 0;
        Emisiones.Tasa entrada = new Emisiones.Tasa(1000, 0, 0, 100, 0, 0, 0, 100, 100);
        while (carga < Filtros.TipoFiltro.CENIZA.capacidad) {
            Filtros.Captura c = Filtros.capturar(Filtros.TipoFiltro.CENIZA, entrada, carga, polvo, so2, co);
            carga = c.carga(); polvo = c.polvo(); so2 = c.so2(); co = c.co();
        }
        assertTrue("ceniza da escoria", Filtros.escoriaDe(polvo) >= 1);
        assertTrue("SO2 capturado da residuo de azufre", Filtros.azufreDe(so2) >= 1);
    }

    @Test
    public void filtrosSonDeEraPosteriorALasChimeneas() {
        int ordenChimeneaBase = EraContaminacion.CHIMENEA_LADRILLO.orden;
        for (Filtros.TipoFiltro tipo : Filtros.TipoFiltro.values()) {
            assertTrue("el filtro debe ser posterior a la chimenea de ladrillo",
                    tipo.era.orden > ordenChimeneaBase);
            assertTrue(tipo.era.codigo.startsWith("H"));
        }
        assertTrue(Filtros.TipoFiltro.AZUFRE.era.orden > Filtros.TipoFiltro.CENIZA.era.orden);
        assertTrue(EraContaminacion.CHIMENEA_ARCILLA.factorDispersion
                > EraContaminacion.CHIMENEA_LADRILLO.factorDispersion);
        assertTrue(EraContaminacion.CHIMENEA_MAGNESITA.factorDispersion
                > EraContaminacion.CHIMENEA_SILICE.factorDispersion);
    }

    @Test
    public void filtroCapturaAntesDeDispersarYReduceElTotalEmitido() {
        Emisiones.Tasa entrada = Emisiones.perfilBase(Emisiones.Perfil.CARBON_MINERAL);
        Filtros.Captura c = Filtros.capturar(Filtros.TipoFiltro.AZUFRE, entrada, 0, 0, 0, 0);
        assertTrue(c.restante().totalDanino() < entrada.totalDanino());
        java.util.List<Humos.Reparto> rep = Humos.repartir(c.restante(), 16, 1f, 0f, 32, false);
        assertEquals(c.restante(), Humos.sumar(rep));
    }
}
