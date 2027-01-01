package com.angel.erosionflow.atmos;

import com.angel.erosionflow.BootstrapTest;
import net.minecraft.world.effect.MobEffects;
import org.junit.Test;

import static org.junit.Assert.*;

/** Umbrales puros de los ganchos ambientales (el muestreo vive en el ticker). */
public class AtmosphereGatesTest extends BootstrapTest {

    @Test
    public void cropBoost_sinCo2_nada() {
        assertEquals(0, AtmosphereTicker.cropBoostAttempts(0, false));
        assertEquals(0, AtmosphereTicker.cropBoostAttempts(399, true));
    }

    @Test
    public void cropBoost_tier1_unEmpujon_tier2_cuatro() {
        assertEquals(1, AtmosphereTicker.cropBoostAttempts(400, false));
        assertEquals(1, AtmosphereTicker.cropBoostAttempts(1799, false));
        assertEquals(4, AtmosphereTicker.cropBoostAttempts(1800, false));
        assertEquals(4, AtmosphereTicker.cropBoostAttempts(9000, false));
    }

    @Test
    public void cropBoost_lluviaCarbonica_rindeMas() {
        assertEquals(3, AtmosphereTicker.cropBoostAttempts(400, true));
        assertEquals(5, AtmosphereTicker.cropBoostAttempts(1800, true));
        assertEquals(5, AtmosphereTicker.cropBoostAttempts(9000, true));
    }

    @Test
    public void acidRain_sinLluviaOSinSo2_nada() {
        assertEquals(0, AtmosphereTicker.acidRainAttempts(5000, false));
        assertEquals(0, AtmosphereTicker.acidRainAttempts(0, true));
        assertEquals(0, AtmosphereTicker.acidRainAttempts(399, true));
        // H6-F4: con la configuración predeterminada la lluvia ácida ya no
        // empieza a 400: solo con contaminación alta (>= 1,800).
        assertEquals(0, AtmosphereTicker.acidRainAttempts(400, true));
        assertEquals(0, AtmosphereTicker.acidRainAttempts(1799, true));
    }

    @Test
    public void acidRain_lloviendoYSo2_alto_alcanza() {
        // H6-F4: umbral alto 1,800 (antes 400 en H3).
        assertEquals(5, AtmosphereTicker.acidRainAttempts(1800, true));
        assertEquals(5, AtmosphereTicker.acidRainAttempts(9000, true));
    }

    private static int[] levels(AtmosGas gas, int amount) {
        int[] v = new int[AtmosGas.values().length];
        v[gas.index] = amount;
        return v;
    }

    @Test
    public void harmTier_ignoraVapor() {
        assertEquals(0, AtmosphereTicker.harmTier(new int[AtmosGas.values().length]));
        assertEquals(0, AtmosphereTicker.harmTier(levels(AtmosGas.STEAM, 9000)));
        assertEquals(1, AtmosphereTicker.harmTier(levels(AtmosGas.SO2, 500)));
        assertEquals(3, AtmosphereTicker.harmTier(levels(AtmosGas.CO2, 5000)));
        assertEquals(4, AtmosphereTicker.harmTier(levels(AtmosGas.SO2, 9000)));
    }

    @Test
    public void effects_tierBajo_nada() {
        assertTrue(AtmosphereTicker.effectsForTier(0).isEmpty());
        assertTrue(AtmosphereTicker.effectsForTier(2).isEmpty());
    }

    @Test
    public void effects_tier3_hambre_tier4_masNausea() {
        var t3 = AtmosphereTicker.effectsForTier(3);
        assertEquals(1, t3.size());
        assertEquals(MobEffects.HUNGER, t3.get(0).getEffect());
        var t4 = AtmosphereTicker.effectsForTier(4);
        assertEquals(2, t4.size());
        assertEquals(MobEffects.HUNGER, t4.get(0).getEffect());
        assertEquals(MobEffects.CONFUSION, t4.get(1).getEffect());
    }

    @Test
    public void mobEffects_tier3_lentitud_tier4_masVeneno() {
        assertTrue(AtmosphereTicker.mobEffectsForTier(0).isEmpty());
        assertTrue(AtmosphereTicker.mobEffectsForTier(2).isEmpty());
        var t3 = AtmosphereTicker.mobEffectsForTier(3);
        assertEquals(1, t3.size());
        assertEquals(MobEffects.MOVEMENT_SLOWDOWN, t3.get(0).getEffect());
        var t4 = AtmosphereTicker.mobEffectsForTier(4);
        assertEquals(2, t4.size());
        assertEquals(MobEffects.MOVEMENT_SLOWDOWN, t4.get(0).getEffect());
        assertEquals(MobEffects.POISON, t4.get(1).getEffect());
    }
}
