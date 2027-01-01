package com.angel.erosionflow.atmos;

import com.angel.erosionflow.net.EfectosSync;
import net.minecraft.network.FriendlyByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.Test;

import static org.junit.Assert.*;

/** H6-F4: umbrales, configurabilidad, niebla, hojas, lluvia ácida y máscara. */
public class EfectosTest {

    private static Efectos.Config cfg(boolean maestro, boolean neblina, boolean hojas,
                                      boolean lluvia, boolean cultivos, boolean bloques,
                                      boolean jugador, boolean mascara) {
        return new Efectos.Config(maestro, neblina, hojas, lluvia, cultivos, bloques, jugador,
                true, mascara, 400, 1800, 1.0, 1.0, 1.0, 100, 2, 0.35, 1.0).saneada();
    }

    private static Efectos.Config porDefecto() {
        return Efectos.Config.POR_DEFECTO;
    }

    private static int[] niveles(AtmosGas gas, int v) {
        int[] a = new int[AtmosGas.values().length];
        a[gas.index] = v;
        return a;
    }

    private static int[] dos(AtmosGas g1, int v1, AtmosGas g2, int v2) {
        int[] a = new int[AtmosGas.values().length];
        a[g1.index] = v1;
        a[g2.index] = v2;
        return a;
    }

    @Test
    public void umbrales_limpioBajoAltoYVaporNoCuenta() {
        assertEquals(Efectos.Nivel.LIMPIO, Efectos.nivel(niveles(AtmosGas.CO2, 399), porDefecto()));
        assertEquals(Efectos.Nivel.BAJO, Efectos.nivel(niveles(AtmosGas.CO2, 400), porDefecto()));
        assertEquals(Efectos.Nivel.BAJO, Efectos.nivel(niveles(AtmosGas.SO2, 1799), porDefecto()));
        assertEquals(Efectos.Nivel.ALTO, Efectos.nivel(niveles(AtmosGas.SO2, 1800), porDefecto()));
        assertEquals("el vapor no cuenta como contaminación dañina",
                Efectos.Nivel.LIMPIO, Efectos.nivel(niveles(AtmosGas.STEAM, 9999), porDefecto()));
        assertEquals("CO y polvo cuentan como dañinos",
                Efectos.Nivel.ALTO, Efectos.nivel(dos(AtmosGas.CO, 900, AtmosGas.DUST, 1800), porDefecto()));
        assertEquals(AtmosGas.SO2, Efectos.dominanteDanino(
                dos(AtmosGas.STEAM, 9000, AtmosGas.SO2, 500)));
    }

    @Test
    public void contaminacionBaja_neblinaVisibleYHojasPardas() {
        int[] bajo = niveles(AtmosGas.CO2, 600);
        Efectos.Config c = porDefecto();
        assertTrue(Efectos.hayNeblina(bajo, c));
        assertTrue(Efectos.factorNeblina(bajo, c) > 0f);
        assertTrue(Efectos.hayHojasPardas(bajo, c));
        assertFalse("en contaminación baja no hay lluvia ácida", Efectos.hayLluviaAcida(bajo, true, c));
        assertFalse("en contaminación baja no daña al jugador",
                Efectos.debeDanarJugador(bajo, false, false, c));
        int[] limpio = new int[AtmosGas.values().length];
        assertFalse(Efectos.hayNeblina(limpio, c));
        assertEquals(0f, Efectos.factorNeblina(limpio, c), 0f);
        assertFalse(Efectos.hayHojasPardas(limpio, c));
    }

    @Test
    public void hojas_masPardasConMasContaminacionYRecuperanColor() {
        Efectos.Config c = porDefecto();
        int original = 0x4E9A2F;
        int[] limpio = new int[AtmosGas.values().length];
        assertEquals("en aire limpio se conserva el color original",
                original, Efectos.colorHoja(original, limpio, c));
        int bajo = Efectos.colorHoja(original, niveles(AtmosGas.CO2, 500), c);
        int alto = Efectos.colorHoja(original, niveles(AtmosGas.CO2, 1800), c);
        assertNotEquals("con contaminación baja las hojas cambian de color", original, bajo);
        assertNotEquals("con contaminación alta cambian más", bajo, alto);
        // Acercarse al pardo (R sube o G baja) sin dejar de ser un color válido.
        assertTrue(((alto >> 16) & 0xFF) > ((original >> 16) & 0xFF)
                || ((alto >> 8) & 0xFF) < ((original >> 8) & 0xFF));
        // Al recuperarse el aire, vuelve exactamente al original.
        assertEquals(original, Efectos.colorHoja(original, limpio, c));
        // Configurable: intensidad 0 o efecto apagado.
        Efectos.Config sinHojas = cfg(true, true, false, true, true, true, true, true);
        assertEquals(original, Efectos.colorHoja(original, niveles(AtmosGas.CO2, 1800), sinHojas));
        Efectos.Config intensidadCero = new Efectos.Config(true, true, true, true, true, true,
                true, true, true, 400, 1800, 1.0, 0.0, 1.0, 100, 2, 0.35, 1.0);
        assertEquals(original, Efectos.colorHoja(original, niveles(AtmosGas.CO2, 1800), intensidadCero));
    }

    @Test
    public void neblina_esConfigurable() {
        int[] alto = niveles(AtmosGas.CO2, 1800);
        Efectos.Config c = porDefecto();
        float normal = Efectos.factorNeblina(alto, c);
        assertTrue(normal > 0);
        assertEquals(0f, Efectos.factorNeblina(alto, cfg(false, true, true, true, true, true, true, true)), 0f);
        assertEquals(0f, Efectos.factorNeblina(alto, cfg(true, false, true, true, true, true, true, true)), 0f);
        Efectos.Config doble = new Efectos.Config(true, true, true, true, true, true, true,
                true, true, 400, 1800, 2.0, 1.0, 1.0, 100, 2, 0.35, 1.0);
        assertEquals(normal * 2.0, Efectos.factorNeblina(alto, doble), 1e-4f);
        Efectos.Config cero = new Efectos.Config(true, true, true, true, true, true, true,
                true, true, 400, 1800, 0.0, 1.0, 1.0, 100, 2, 0.35, 1.0);
        assertEquals(0f, Efectos.factorNeblina(alto, cero), 0f);
    }

    @Test
    public void lluviaAcida_soloAltaConLluviaYConfigurable() {
        Efectos.Config c = porDefecto();
        int[] bajo = niveles(AtmosGas.SO2, 500);
        int[] alto = niveles(AtmosGas.SO2, 1800);
        assertFalse(Efectos.hayLluviaAcida(bajo, true, c));
        assertFalse(Efectos.hayLluviaAcida(alto, false, c));
        assertTrue(Efectos.hayLluviaAcida(alto, true, c));
        assertEquals(0, Efectos.intentosLluvia(bajo, true, c));
        assertEquals(0, Efectos.intentosLluvia(alto, false, c));
        assertEquals(2, Efectos.intentosLluvia(alto, true, c));
        assertTrue(Efectos.debeDanarCultivos(alto, true, c));
        assertTrue(Efectos.debeDanarBloques(alto, true, c));
        assertFalse(Efectos.hayLluviaAcida(alto, true,
                cfg(false, true, true, true, true, true, true, true)));
        assertFalse(Efectos.hayLluviaAcida(alto, true,
                cfg(true, true, true, false, true, true, true, true)));
        assertFalse(Efectos.debeDanarCultivos(alto, true,
                cfg(true, true, true, true, false, true, true, true)));
        assertFalse(Efectos.debeDanarBloques(alto, true,
                cfg(true, true, true, true, true, false, true, true)));
        Efectos.Config sinPresupuesto = new Efectos.Config(true, true, true, true, true, true,
                true, true, true, 400, 1800, 1, 1, 1, 100, 0, 0.35, 1);
        assertEquals(0, Efectos.intentosLluvia(alto, true, sinPresupuesto));
        assertFalse(Efectos.debeDanarBloques(alto, true, sinPresupuesto));
    }

    @Test
    public void danioJugador_soloAltaSinMascaraYConfigurable() {
        Efectos.Config c = porDefecto();
        int[] alto = niveles(AtmosGas.CO2, 1800);
        int[] bajo = niveles(AtmosGas.CO2, 600);
        assertFalse(Efectos.debeDanarJugador(bajo, false, false, c));
        assertTrue(Efectos.debeDanarJugador(alto, false, false, c));
        assertTrue("la máscara protege", !Efectos.debeDanarJugador(alto, false, true, c));
        assertFalse("creativo/espectador inmune", Efectos.debeDanarJugador(alto, true, false, c));
        assertTrue("si la máscara no protege (config), hay daño",
                Efectos.debeDanarJugador(alto, false, true,
                        cfg(true, true, true, true, true, true, true, false)));
        assertFalse("efecto de daño al jugador desactivado",
                Efectos.debeDanarJugador(alto, false, false,
                        cfg(true, true, true, true, true, true, false, true)));
        assertFalse("interruptor general desactivado",
                Efectos.debeDanarJugador(alto, false, false,
                        cfg(false, true, true, true, true, true, true, true)));
    }

    @Test
    public void configSincronizada_seConservaEnRoundtrip() {
        EfectosSync sync = new EfectosSync(true, true, false, true, 450, 1900, 1.5f, 0.8f);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        sync.encode(buf);
        EfectosSync leido = new EfectosSync(buf);
        assertEquals(sync, leido);
    }

    @Test
    public void chunksLimpiosYEmisoresApagados_noSeProcesan() {
        assertFalse(AtmosphereTicker.debeProcesar(false, false, false));
        assertTrue(AtmosphereTicker.debeProcesar(true, false, false));
        assertTrue(AtmosphereTicker.debeProcesar(false, true, false));
        int[] cero = new int[AtmosGas.values().length];
        assertFalse(SincronizacionAire.contaminado(cero));
    }
}
