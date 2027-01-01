package com.angel.erosionflow.atmos;

/**
 * Matemática pura de la atmósfera: tiers, difusión, decaimiento y
 * parámetros visuales. Sin dependencias Minecraft (testeable al 100%).
 *
 * <p>Un número por gas y chunk con emisión → dispersión a vecinos →
 * decaimiento → efectos por umbrales. Tasas por paso (1 paso ≈ 1 s).</p>
 */
public final class AtmosphereSim {
    private AtmosphereSim() {}

    // Tiers de concentración (espejo de Smog: 400 / 1800 / 4500 / 8000).
    public static final int HAZE = 400;
    public static final int POLLUTED = 1800;
    public static final int HEAVY = 4500;
    public static final int TOXIC = 8000;
    /** Tope por gas y chunk: acota memoria, paquetes y niebla. */
    public static final int CAP = 10000;

    /** Fracción que migra a cada vecino (4-vecindad) por paso. */
    public static final float SPREAD = 0.03f;
    /** Decaimiento por paso y gas (el SO2 y los fluorados resisten; el vapor condensa). */
    public static final float DECAY_CO2 = 0.002f;
    public static final float DECAY_CH4 = 0.004f;
    public static final float DECAY_N2O = 0.003f;
    public static final float DECAY_SO2 = 0.001f;
    public static final float DECAY_HFC = 0.001f;
    public static final float DECAY_SF6 = 0.0005f;
    public static final float DECAY_STEAM = 0.02f;
    public static final float DECAY_CO = 0.0012f;
    public static final float DECAY_DUST = 0.008f;
    /** Lavado extra por lluvia (combustión y vapor; el SO2 resiste más). */
    public static final float RAIN_WASH = 0.02f;

    /**
     * Tasas de recuperación natural (H6-F2), por segundo y por gas. Mucho
     * más lentas que el decaimiento antiguo: sin emisiones, un chunk con
     * contaminación alta tarda del orden de 2 a 4 días de Minecraft en
     * quedar limpio. El polvo se deposita antes que los gases y el vapor
     * condensa rápido.
     */
    public static final float RECUP_CO2 = 0.00020f;
    public static final float RECUP_CH4 = 0.00025f;
    public static final float RECUP_N2O = 0.00022f;
    public static final float RECUP_SO2 = 0.00013f;
    public static final float RECUP_HFC = 0.00015f;
    public static final float RECUP_SF6 = 0.00008f;
    public static final float RECUP_STEAM = 0.00500f;
    public static final float RECUP_CO = 0.00018f;
    public static final float RECUP_DUST = 0.00400f;
    /** Lavado extra de recuperación cuando llueve (fracción por segundo). */
    public static final float RECUP_LLUVIA = 0.00040f;
    /** Bono máximo de árboles cercanos en la recuperación (fracción). */
    public static final float RECUP_ARBOLES = 0.00005f;

    /** Tier 0 (limpio) a 4 (tóxico) según el gas dominante. */
    public static int tierOf(int amount) {
        if (amount >= TOXIC) return 4;
        if (amount >= HEAVY) return 3;
        if (amount >= POLLUTED) return 2;
        if (amount >= HAZE) return 1;
        return 0;
    }

    /** Tier del chunk = tier del gas con más concentración. */
    public static int chunkTier(int... levels) {
        int max = 0;
        for (int v : levels) max = Math.max(max, v);
        return tierOf(max);
    }

    /** Capas de smog (estilo nieve, 1-8) según el tier: la fracción visible. */
    public static int layersForTier(int tier) {
        return switch (tier) {
            case 1 -> 2;
            case 2 -> 4;
            case 3 -> 6;
            case 4 -> 8;
            default -> 0;
        };
    }

    /** Suma con tope (emisiones). */
    public static int addCapped(int current, int amount) {
        return Math.min(CAP, Math.max(0, current + amount));
    }

    /** Flujo hacia un vecino: fracción del excedente sobre su nivel. */
    public static int outflow(int self, int neighbor) {
        if (self <= neighbor) return 0;
        return Math.max(1, Math.round((self - neighbor) * SPREAD));
    }

    /** Decaimiento de un paso (más lluvia opcional). */
    public static int decay(int amount, float rate, boolean raining) {
        if (amount <= 0) return 0;
        float total = rate + (raining ? RAIN_WASH : 0f);
        int loss = Math.max(1, Math.round(amount * total));
        return Math.max(0, amount - loss);
    }

    public static float decayRateFor(AtmosGas gas) {
        return switch (gas) {
            case CO2 -> DECAY_CO2;
            case CH4 -> DECAY_CH4;
            case N2O -> DECAY_N2O;
            case SO2 -> DECAY_SO2;
            case HFC -> DECAY_HFC;
            case SF6 -> DECAY_SF6;
            case STEAM -> DECAY_STEAM;
            case CO -> DECAY_CO;
            case DUST -> DECAY_DUST;
        };
    }

    /** Tasa de recuperación natural lenta (H6-F2) por gas. */
    public static float recoveryRateFor(AtmosGas gas) {
        return switch (gas) {
            case CO2 -> RECUP_CO2;
            case CH4 -> RECUP_CH4;
            case N2O -> RECUP_N2O;
            case SO2 -> RECUP_SO2;
            case HFC -> RECUP_HFC;
            case SF6 -> RECUP_SF6;
            case STEAM -> RECUP_STEAM;
            case CO -> RECUP_CO;
            case DUST -> RECUP_DUST;
        };
    }

    /** Factor de niebla 0..1 por tier (discreto: evita parpadeo y recálculo). */
    public static float fogFactor(int tier) {
        return switch (tier) {
            case 1 -> 0.25f;
            case 2 -> 0.5f;
            case 3 -> 0.75f;
            case 4 -> 1.0f;
            default -> 0.0f;
        };
    }

    /** Gas dominante (desempata hacia el índice menor: CO2 primero). */
    public static AtmosGas dominant(int... levels) {
        AtmosGas best = AtmosGas.CO2;
        int max = -1;
        for (AtmosGas gas : AtmosGas.values()) {
            int v = gas.index < levels.length ? levels[gas.index] : 0;
            if (v > max) {
                max = v;
                best = gas;
            }
        }
        return best;
    }

    /** Mezcla un canal 0..1 hacia el color del gas según el factor. */
    public static float blendChannel(float base, int gasColor, int shift, float factor) {
        float target = ((gasColor >> shift) & 0xFF) / 255f;
        return base + (target - base) * factor;
    }
}
