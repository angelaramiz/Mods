package com.angel.erosionflow.chem;

/**
 * Niveles de calor por combustible (física razonada): sin combustible el
 * proceso corre a su ritmo base; creosota (líquido residual) alcanza una
 * temperatura baja; carbón vegetal media; carbón mineral y coque altos
 * (el coque es carbón con las impurezas quemadas: puro y caliente).
 *
 * <p>El divisor multiplica la velocidad de la cocción: mejor combustible,
 * más temperatura, más eficiencia de combustión/fundición.</p>
 */
public final class FuelTiers {
    private FuelTiers() {}

    /** Tier 0: sin combustible (x1). 1: creosota. 2: carbón vegetal. 3: carbón/coque. */
    public static final int NONE = 0;
    public static final int CREOSOTE = 1;
    public static final int CHARCOAL = 2;
    public static final int COAL = 3;

    /** Divisor de duración por tier: x1 / x1.33 / x1.5 / x2. */
    public static float divisor(int tier) {
        return switch (tier) {
            case CREOSOTE -> 1.33f;
            case CHARCOAL -> 1.5f;
            case COAL -> 2f;
            default -> 1f;
        };
    }

    /**
     * Tier por id de ítem (puro, sin registros): "charcoal" → 2;
     * "coal", "coke" y "medium_coke_pile" → 3; cualquier otra cosa → 0.
     */
    public static int tierForFuel(String itemIdPath) {
        if (itemIdPath == null) return NONE;
        return switch (itemIdPath) {
            case "charcoal" -> CHARCOAL;
            case "coal", "coke", "medium_coke_pile" -> COAL;
            default -> NONE;
        };
    }
}
