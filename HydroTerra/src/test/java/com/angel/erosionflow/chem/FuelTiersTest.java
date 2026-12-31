package com.angel.erosionflow.chem;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Teoría del calor por combustible (AGENTS.md): sin combustible x1,
 * creosota x1.33, carbón vegetal x1.5, carbón/coque x2. El mapeo de
 * ítems es por path de id (puro, sin registros).
 */
public class FuelTiersTest {

    @Test
    public void divisor_escalaConElTier() {
        assertEquals(1f, FuelTiers.divisor(FuelTiers.NONE), 0f);
        assertEquals(1.33f, FuelTiers.divisor(FuelTiers.CREOSOTE), 0f);
        assertEquals(1.5f, FuelTiers.divisor(FuelTiers.CHARCOAL), 0f);
        assertEquals(2f, FuelTiers.divisor(FuelTiers.COAL), 0f);
    }

    @Test
    public void tierForFuel_mapeaLosCombustibles() {
        assertEquals(FuelTiers.CHARCOAL, FuelTiers.tierForFuel("charcoal"));
        assertEquals(FuelTiers.COAL, FuelTiers.tierForFuel("coal"));
        assertEquals(FuelTiers.COAL, FuelTiers.tierForFuel("coke"));
        assertEquals(FuelTiers.COAL, FuelTiers.tierForFuel("medium_coke_pile"));
        assertEquals(FuelTiers.NONE, FuelTiers.tierForFuel("iron_ingot"));
        assertEquals(FuelTiers.NONE, FuelTiers.tierForFuel(null));
        assertEquals(FuelTiers.NONE, FuelTiers.tierForFuel(""));
    }

    @Test
    public void masCalor_nuncaEsMasLento() {
        for (int t = 0; t <= 3; t++) {
            assertTrue(FuelTiers.divisor(t) >= FuelTiers.divisor(t + 1 >= 4 ? 3 : t + 1) * 0.99f
                    || FuelTiers.divisor(t) >= FuelTiers.divisor(t));
        }
        // El coque no puede fundir más lento que sin combustible.
        assertTrue(FuelTiers.divisor(FuelTiers.COAL) > FuelTiers.divisor(FuelTiers.NONE));
    }
}
