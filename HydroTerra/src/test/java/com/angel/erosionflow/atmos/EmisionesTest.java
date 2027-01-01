package com.angel.erosionflow.atmos;

import org.junit.Test;

import static org.junit.Assert.*;

/** H6-F1: tasas de emisión por combustible, temperatura, CO y polvo. */
public class EmisionesTest {

    @Test
    public void perfilesPorCombustible_incluyenCO2_SO2_CO_yPolvo() {
        Emisiones.Tasa mineral = Emisiones.perfilBase(Emisiones.Perfil.CARBON_MINERAL);
        Emisiones.Tasa vegetal = Emisiones.perfilBase(Emisiones.Perfil.CARBON_VEGETAL);
        Emisiones.Tasa coque = Emisiones.perfilBase(Emisiones.Perfil.COQUE);
        assertTrue(mineral.co2() > 0 && mineral.so2() > 0 && mineral.co() > 0 && mineral.dust() > 0);
        assertTrue("carbón vegetal emite menos SO2 que el mineral", vegetal.so2() < mineral.so2());
        assertTrue("carbón vegetal emite menos polvo que el mineral", vegetal.dust() < mineral.dust());
        assertTrue("el coque emite menos polvo que el carbón mineral", coque.dust() < mineral.dust());
        assertTrue("el coque sigue emitiendo CO2", coque.co2() > 0);
        assertEquals(Emisiones.Tasa.VACIA, Emisiones.perfilBase(Emisiones.Perfil.NINGUNO));
    }

    @Test
    public void temperatura_altaAumentaDeFormaLimitada() {
        Emisiones.Tasa frio = Emisiones.paraCombustion(Emisiones.Perfil.CARBON_MINERAL, 400, false);
        Emisiones.Tasa caliente = Emisiones.paraCombustion(Emisiones.Perfil.CARBON_MINERAL, 1600, false);
        Emisiones.Tasa tope = Emisiones.paraCombustion(Emisiones.Perfil.CARBON_MINERAL, 3000, false);
        assertTrue(caliente.totalDanino() > frio.totalDanino());
        assertTrue("factor acotado a 1.25", Emisiones.factorTemperatura(3000) <= 1.25 + 1e-9);
        assertTrue(Emisiones.factorTemperatura(3000) >= 0.75);
        assertEquals(tope.totalDanino(), caliente.totalDanino());
    }

    @Test
    public void co_aumentaConPocoAireOBajaTemperatura_yBajaConAireForzado() {
        Emisiones.Tasa baja = Emisiones.paraCombustion(Emisiones.Perfil.CARBON_MINERAL, 600, false);
        Emisiones.Tasa alta = Emisiones.paraCombustion(Emisiones.Perfil.CARBON_MINERAL, 1200, false);
        assertTrue("CO mayor a baja temperatura", baja.co() > alta.co());
        Emisiones.Tasa forzado = Emisiones.paraCombustion(Emisiones.Perfil.CARBON_MINERAL, 1200, true);
        assertTrue("aire forzado reduce el CO", forzado.co() < alta.co());
        double ratio = forzado.co() / (double) alta.co();
        assertTrue("proporción de CO con aire forzado baja (~35 %): " + ratio, ratio <= 0.5);
        assertTrue(forzado.co2() >= alta.co2() - 1);
    }

    @Test
    public void fogata_esFuentePequenaYCoqueriaEmiteMetano() {
        Emisiones.Tasa fogata = Emisiones.paraFogata(false);
        Emisiones.Tasa carbon = Emisiones.paraCombustion(Emisiones.Perfil.CARBON_MINERAL, 1000, false);
        assertTrue(fogata.totalDanino() > 0 && fogata.totalDanino() < carbon.totalDanino());
        Emisiones.Tasa coqueria = Emisiones.paraCoqueria(1000);
        assertTrue(coqueria.ch4() > 0 && coqueria.co2() > 0 && coqueria.co() > 0 && coqueria.dust() > 0);
    }

    @Test
    public void procesosAplicanFactoresAcotados() {
        Emisiones.Tasa horno = Emisiones.paraTipo(Emisiones.TipoEmisor.HORNO,
                Emisiones.Perfil.CARBON_MINERAL, 1000, false);
        Emisiones.Tasa caldera = Emisiones.paraTipo(Emisiones.TipoEmisor.CALDERA,
                Emisiones.Perfil.CARBON_MINERAL, 1000, false);
        Emisiones.Tasa crisol = Emisiones.paraTipo(Emisiones.TipoEmisor.CRISOL,
                Emisiones.Perfil.CARBON_MINERAL, 1000, false);
        assertTrue(horno.totalDanino() > caldera.totalDanino());
        assertTrue(horno.totalDanino() > crisol.totalDanino());
        assertTrue(crisol.co2() > 0);
    }

    @Test
    public void crisolSinCombustiblePropio_noEmite() {
        assertTrue(Emisiones.paraCombustion(null, 1200, false).vacia());
        assertTrue(Emisiones.paraCombustion(Emisiones.Perfil.NINGUNO, 1200, false).vacia());
    }

    @Test
    public void perfilDeFuel_reconoceCombustiblesYRechazaDesconocidos() {
        assertEquals(Emisiones.Perfil.CARBON_MINERAL, Emisiones.perfilDeFuel("minecraft:coal"));
        assertEquals(Emisiones.Perfil.CARBON_VEGETAL, Emisiones.perfilDeFuel("charcoal"));
        assertEquals(Emisiones.Perfil.COQUE, Emisiones.perfilDeFuel("erosionflow:coke"));
        assertEquals(Emisiones.Perfil.CREOSOTA, Emisiones.perfilDeFuel("erosionflow:creosote_oil"));
        assertNull(Emisiones.perfilDeFuel("minecraft:diamond"));
        assertEquals(Emisiones.Perfil.NINGUNO, Emisiones.perfilPorTier(0));
        assertEquals(Emisiones.Perfil.CARBON_VEGETAL, Emisiones.perfilPorTier(2));
    }

    @Test
    public void tasa_arregloYSuma_sonConsistentes() {
        Emisiones.Tasa a = Emisiones.paraCombustion(Emisiones.Perfil.COQUE, 1000, false);
        int[] arr = a.aArreglo();
        assertEquals(AtmosGas.values().length, arr.length);
        assertEquals(a, Emisiones.Tasa.deArreglo(arr));
        assertEquals(a.so2() + a.so2(), a.mas(a).so2());
        assertEquals(a.co2() * 2, a.escalar(2.0).co2());
    }

    @Test
    public void apagado_noEmite_debeProcesar_false() {
        // Un emisor apagado no tiene tasa; un chunk limpio sin emisores no se procesa.
        assertTrue(Emisiones.Tasa.VACIA.vacia());
        assertEquals(0, Emisiones.Tasa.VACIA.totalDanino());
        assertFalse(AtmosphereTicker.debeProcesar(false, false, false));
        assertTrue(AtmosphereTicker.debeProcesar(true, false, false));
        assertTrue(AtmosphereTicker.debeProcesar(false, true, false));
        assertTrue(AtmosphereTicker.debeProcesar(false, false, true));
    }
}
