package com.angel.erosionflow.atmos;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.*;

/** H6-F2: recuperación natural lenta, lluvia, árboles y offline. */
public class RecuperacionTest {

    private static long pasosHastaCero(int inicial, AtmosGas gas, boolean lluvia, boolean arboles, long semilla) {
        Random r = new Random(semilla);
        int v = inicial;
        long pasos = 0;
        while (v > 0 && pasos < 300000) {
            v = AtmosphereSim.recuperar(v, AtmosphereSim.recoveryRateFor(gas), lluvia, arboles, r.nextDouble());
            pasos++;
            assertTrue(v >= 0);
        }
        return pasos;
    }

    @Test
    public void contaminacionAlta_tardaDiasDeMinecraft_enLimpiarse() {
        long pasos = pasosHastaCero(10000, AtmosGas.CO2, false, false, 42L);
        double dias = pasos / 24000.0; // 1 paso ≈ 1 s, 1 día = 24000 s
        assertTrue("tardó " + dias + " días (esperado 1.5–5)", dias >= 1.5 && dias <= 5.0);
        assertEquals(0, AtmosphereSim.recuperar(0, 0.001f, false, false, 0.5));
        assertEquals(0, AtmosphereSim.recuperar(-10, 0.001f, true, true, 0.0));
    }

    @Test
    public void polvoSeDepositaAntesQueLosGases() {
        long polvo = pasosHastaCero(5000, AtmosGas.DUST, false, false, 7L);
        long so2 = pasosHastaCero(5000, AtmosGas.SO2, false, false, 7L);
        assertTrue("polvo (" + polvo + ") debe limpiarse antes que SO2 (" + so2 + ")", polvo < so2 / 4);
        long vapor = pasosHastaCero(5000, AtmosGas.STEAM, false, false, 3L);
        assertTrue("el vapor condensa rápido", vapor < polvo);
    }

    @Test
    public void lluviaYArboles_ayudanUnPoco() {
        Random r1 = new Random(9L), r2 = new Random(9L), r3 = new Random(9L);
        int seco = 8000, lluvia = 8000, arboles = 8000;
        for (int i = 0; i < 2000; i++) {
            seco = AtmosphereSim.recuperar(seco, AtmosSimRate.CO2, false, false, r1.nextDouble());
            lluvia = AtmosphereSim.recuperar(lluvia, AtmosSimRate.CO2, true, false, r2.nextDouble());
            arboles = AtmosphereSim.recuperar(arboles, AtmosSimRate.CO2, false, true, r3.nextDouble());
        }
        assertTrue("lluvia lava más", lluvia < seco);
        assertTrue("árboles ayudan un poco", arboles < seco);
        assertTrue("árboles ayudan poco frente a la lluvia", (seco - arboles) < (seco - lluvia));
    }

    /** Evita depender de constantes privadas en el bucle de prueba. */
    private static final class AtmosSimRate {
        static final float CO2 = AtmosphereSim.recoveryRateFor(AtmosGas.CO2);
    }

    @Test
    public void recuperacionOffline_esDeterministaYNoBajaDeCero() {
        int dosDias = AtmosphereSim.recuperarTiempo(10000, AtmosphereSim.RECUP_CO2, 2 * 24000);
        int cuatroDias = AtmosphereSim.recuperarTiempo(10000, AtmosphereSim.RECUP_CO2, 4 * 24000);
        assertTrue(tres(dosDias, 1, 1000));
        assertEquals(0, cuatroDias);
        assertEquals(10000, AtmosphereSim.recuperarTiempo(10000, AtmosphereSim.RECUP_CO2, 0));
        assertEquals(0, AtmosphereSim.recuperarTiempo(0, AtmosphereSim.RECUP_CO2, 99999));
        // Polvo depositado antes que SO2 a igual tiempo.
        assertTrue(AtmosphereSim.recuperarTiempo(5000, AtmosphereSim.RECUP_DUST, 3600)
                < AtmosphereSim.recuperarTiempo(5000, AtmosphereSim.RECUP_SO2, 3600));
    }

    private static boolean tres(int v, int min, int max) { return v >= min && v <= max; }

    @Test
    public void almacen_eliminaLaEntradaCuandoQuedaLimpia() {
        AtmosphereStorage storage = new AtmosphereStorage();
        ChunkPos pos = new ChunkPos(4, 4);
        storage.add(pos, AtmosGas.CO2, 30);
        Random r = new Random(1L);
        for (int i = 0; i < 200000 && storage.hasAny(pos); i++) {
            int v = storage.copyOf(pos)[AtmosGas.CO2.index];
            int next = AtmosphereSim.recuperar(v, AtmosphereSim.recoveryRateFor(AtmosGas.CO2),
                    false, false, r.nextDouble());
            storage.shift(pos, AtmosGas.CO2, next - v);
        }
        assertFalse("la entrada del chunk limpio se elimina", storage.hasAny(pos));
        assertEquals(0, storage.totalChunks());
        // recuperarOffline también limpia y elimina.
        storage.add(pos, AtmosGas.DUST, 10);
        storage.recuperarOffline(pos, 2 * 24000);
        assertFalse(storage.hasAny(pos));
    }

    @Test
    public void roundtrip_guardaVientoFijoyUltimoTick() {
        AtmosphereStorage st = new AtmosphereStorage();
        ChunkPos pos = new ChunkPos(2, 3);
        st.add(pos, AtmosGas.SO2, 400);
        st.fijarViento(0.5f, 0.75f);
        st.marcarTick(pos, 987654L);
        CompoundTag tag = st.save(new CompoundTag());
        AtmosphereStorage loaded = AtmosphereStorage.load(tag);
        assertTrue(loaded.vientoFijo());
        assertEquals(0.5f, loaded.vientoAngulo(), 1e-6f);
        assertEquals(0.75f, loaded.vientoFuerza(), 1e-6f);
        assertEquals(987654L, loaded.ultimoTick(pos));
        assertEquals(400, loaded.copyOf(pos)[AtmosGas.SO2.index]);
    }
}
