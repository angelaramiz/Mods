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
    public static final float RECUP_CO2 = 0.000128f;
    public static final float RECUP_CH4 = 0.00016f;
    public static final float RECUP_N2O = 0.00014f;
    public static final float RECUP_SO2 = 0.000085f;
    public static final float RECUP_HFC = 0.00010f;
    public static final float RECUP_SF6 = 0.00005f;
    public static final float RECUP_STEAM = 0.00500f;
    public static final float RECUP_CO = 0.000115f;
    public static final float RECUP_DUST = 0.00400f;
    /** Lavado extra de recuperación cuando llueve (fracción por segundo). */
    public static final float RECUP_LLUVIA = 0.00040f;
    /** Bono máximo de árboles cercanos en la recuperación (fracción). */
    public static final float RECUP_ARBOLES = 0.00005f;
    /** Fracción de la masa que el viento arrastra por paso (fuerza 1, peso 1). */
    public static final float ADVECTION = 0.05f;
    /** Peso lateral del viento respecto al primario (0.2 = 20 %). */
    public static final float WIND_SIDE = 0.20f;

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

    // ------------------------------------------------------------------
    // H6-F2: viento, dispersión con viento y recuperación natural
    // ------------------------------------------------------------------

    /**
     * Pesos de los 4 vecinos en orden {+x, -x, +z, -z} para un viento de
     * dirección {@code angulo} (radianes; 0 = +x, PI/2 = +z) y fuerza 0..1.
     * Con viento la mayor parte va en la dirección del viento y una parte
     * menor a los lados; sin viento queda una difusión isotrópica pequeña.
     */
    public static float[] windWeights(float angulo, float fuerza) {
        float s = Math.max(0f, Math.min(1f, fuerza));
        double dx = Math.cos(angulo);
        double dz = Math.sin(angulo);
        double latX = WIND_SIDE * Math.abs(dz);
        double latZ = WIND_SIDE * Math.abs(dx);
        double[] raw = {
                Math.max(0.0, dx) + latX,
                Math.max(0.0, -dx) + latX,
                Math.max(0.0, dz) + latZ,
                Math.max(0.0, -dz) + latZ};
        double suma = raw[0] + raw[1] + raw[2] + raw[3];
        float[] out = new float[4];
        if (suma <= 0) {
            for (int i = 0; i < 4; i++) out[i] = 0.25f;
            return out;
        }
        for (int i = 0; i < 4; i++) {
            float dir = (float) (raw[i] / suma);
            out[i] = s * dir + (1f - s) * 0.25f;
        }
        return out;
    }

    /** Flujo de un gas hacia un vecino con viento (gradiente + arrastre). */
    public static int outflowWind(int self, int neighbor, float weight, float fuerza) {
        if (self <= 0 || weight <= 0f) return 0;
        float s = Math.max(0f, Math.min(1f, fuerza));
        double gradiente = Math.max(0, self - neighbor) * SPREAD * weight;
        double arrastre = self * ADVECTION * s * weight;
        double raw = gradiente + arrastre;
        if (raw <= 0.0) return 0;
        if (self > neighbor) return Math.max(1, (int) Math.round(raw));
        return (int) Math.round(raw);
    }

    /**
     * Transferencias de un chunk a sus 4 vecinos en orden {+x,-x,+z,-z},
     * respetando el tope del vecino y la masa del origen. Los vecinos no
     * cargados no reciben nada (no se crean entradas ni se cargan chunks).
     */
    public static int[] transferenciasConViento(int self, int[] vecinos, boolean[] cargados,
                                                float[] pesos, float fuerza) {
        int[] flujos = new int[4];
        if (self <= 0) return flujos;
        int restante = self;
        for (int i = 0; i < 4; i++) {
            if (!cargados[i] || pesos[i] <= 0f) continue;
            int vecino = vecinos.length > i ? vecinos[i] : 0;
            int hueco = CAP - Math.max(0, vecino);
            if (hueco <= 0) continue;
            int flujo = outflowWind(self, vecino, pesos[i], fuerza);
            flujo = Math.min(flujo, Math.min(restante, hueco));
            if (flujo > 0) {
                flujos[i] = flujo;
                restante -= flujo;
            }
            if (restante <= 0) break;
        }
        return flujos;
    }

    /** Paso de recuperación natural (H6-F2) con parte fraccionaria estocástica. */
    public static int recuperar(int amount, float rate, boolean raining, boolean arboles, double rnd) {
        if (amount <= 0) return 0;
        double total = Math.max(0f, rate)
                + (raining ? RECUP_LLUVIA : 0.0)
                + (arboles ? RECUP_ARBOLES : 0.0);
        double esperado = amount * total;
        int perdida = (int) Math.floor(esperado);
        double frac = esperado - perdida;
        if (rnd >= 0.0 && rnd < frac) perdida++;
        perdida = Math.max(0, Math.min(amount, perdida));
        return amount - perdida;
    }

    /** Recuperación determinista de un chunk descargado tras {@code segundos}. */
    public static int recuperarTiempo(int amount, float rate, double segundos) {
        if (amount <= 0) return 0;
        if (segundos <= 0 || rate <= 0) return amount;
        double next = amount * Math.exp(-rate * segundos);
        if (next < 0.5) return 0;
        return Math.max(0, Math.min(amount, (int) Math.floor(next)));
    }

    /** Mezcla un canal 0..1 hacia el color del gas según el factor. */
    public static float blendChannel(float base, int gasColor, int shift, float factor) {
        float target = ((gasColor >> shift) & 0xFF) / 255f;
        return base + (target - base) * factor;
    }
}
