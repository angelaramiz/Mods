package com.angel.erosionflow.recipe;

import com.angel.erosionflow.chem.Stoichiometry;
import com.google.gson.JsonObject;
import org.junit.Test;

import java.lang.reflect.Method;

import static org.junit.Assert.*;

public class RecipeChanceTest {

    /** computeChance es package-private static; se invoca por reflexión para
     *  probarlo sin bootstrap (solo toca Gson + Stoichiometry, sin Minecraft). */
    private static int computeChance(JsonObject json) throws Exception {
        Method m = ErosionFlowRecipeSerializer.class.getDeclaredMethod("computeChance", JsonObject.class);
        m.setAccessible(true);
        return (int) m.invoke(null, json);
    }

    @Test
    public void chanceDesdeMoles_4a1_es_2500() throws Exception {
        JsonObject json = new JsonObject();
        json.addProperty("mainMoles", 4);
        json.addProperty("byproductMoles", 1);
        assertEquals(2500, computeChance(json));
    }

    @Test
    public void chanceExplicitaTienePrioridad() throws Exception {
        JsonObject json = new JsonObject();
        json.addProperty("mainMoles", 4);
        json.addProperty("byproductMoles", 1);
        json.addProperty("chance", 7500);
        assertEquals(7500, computeChance(json));
    }

    @Test(expected = Exception.class)
    public void byproductSinMolesNiChanceFalla() throws Exception {
        JsonObject json = new JsonObject();
        json.addProperty("mainMoles", 4);
        computeChance(json);
    }

    @Test
    public void rollTiraAciertaPorDebajo() {
        assertTrue(Stoichiometry.roll(2500, Stoichiometry.MAX_CHANCE, 0));
        assertTrue(Stoichiometry.roll(2500, Stoichiometry.MAX_CHANCE, 2499));
        assertFalse(Stoichiometry.roll(2500, Stoichiometry.MAX_CHANCE, 2500));
        assertFalse(Stoichiometry.roll(0, Stoichiometry.MAX_CHANCE, 0));
        assertTrue(Stoichiometry.roll(Stoichiometry.MAX_CHANCE, Stoichiometry.MAX_CHANCE, 9999));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rollFueraDeRangoFalla() {
        Stoichiometry.roll(2500, Stoichiometry.MAX_CHANCE, 10000);
    }
}
