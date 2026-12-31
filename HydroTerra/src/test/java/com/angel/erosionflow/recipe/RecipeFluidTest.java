package com.angel.erosionflow.recipe;

import com.angel.erosionflow.BootstrapTest;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import org.junit.Test;

import static org.junit.Assert.*;

/** Parseo de fluidos del JSON (requiere registros: BootstrapTest). */
public class RecipeFluidTest extends BootstrapTest {

    private static JsonObject parent(String key, String fluid, int amount) {
        String raw = "{\"ingredient\":{\"item\":\"minecraft:cobblestone\"},"
                + "\"result\":{\"item\":\"minecraft:stone\"},"
                + "\"" + key + "\":{\"fluid\":\"" + fluid + "\",\"amount\":" + amount + "}}";
        return JsonParser.parseString(raw).getAsJsonObject();
    }

    @Test
    public void ausente_vacio() {
        JsonObject json = JsonParser.parseString("{\"duration\":200}").getAsJsonObject();
        assertTrue(ErosionFlowRecipeSerializer.fluidOrEmpty(json, "fluidInput").isEmpty());
    }

    @Test
    public void agua_1000() {
        FluidStack s = ErosionFlowRecipeSerializer.fluidOrEmpty(
                parent("fluidInput", "minecraft:water", 1000), "fluidInput");
        assertEquals(Fluids.WATER, s.getFluid());
        assertEquals(1000, s.getAmount());
    }

    @Test(expected = com.google.gson.JsonSyntaxException.class)
    public void desconocido_falla() {
        ErosionFlowRecipeSerializer.fluidOrEmpty(
                parent("fluidInput", "erosionflow:no_existe", 100), "fluidInput");
    }
}
