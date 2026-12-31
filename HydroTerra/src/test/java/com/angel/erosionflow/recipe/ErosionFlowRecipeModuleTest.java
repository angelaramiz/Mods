package com.angel.erosionflow.recipe;

import com.angel.erosionflow.chem.Stoichiometry;
import com.angel.erosionflow.multiblock.ScaffoldPattern;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;

import static org.junit.Assert.*;

/**
 * El campo "module" del JSON ata cada receta a su módulo. Sin campo,
 * la receta es de la trituradora (compatibilidad con las primeras).
 * Solo toca Gson + strings: sin bootstrap.
 */
public class ErosionFlowRecipeModuleTest {

    private static JsonObject json(String module) {
        String raw = "{\"ingredient\":{\"item\":\"minecraft:cobblestone\"},"
                + "\"result\":{\"item\":\"minecraft:stone\"},"
                + "\"duration\":200"
                + (module == null ? "" : ",\"module\":\"" + module + "\"") + "}";
        return JsonParser.parseString(raw).getAsJsonObject();
    }

    @Test
    public void sinModule_es_trituradora() {
        assertEquals(ScaffoldPattern.CRUSHER_ID, ErosionFlowRecipeSerializer.moduleFromJson(json(null)));
    }

    @Test
    public void conModule_fundidora() {
        assertEquals(ScaffoldPattern.SMELTER_ID,
                ErosionFlowRecipeSerializer.moduleFromJson(json(ScaffoldPattern.SMELTER_ID)));
    }

    @Test
    public void resultChance_porDefecto_siempre() {
        assertEquals(Stoichiometry.MAX_CHANCE,
                ErosionFlowRecipeSerializer.resultChanceFromJson(json(null)));
    }

    @Test
    public void resultChance_explicita() {
        JsonObject j = json(null);
        j.addProperty("resultChance", 2500);
        assertEquals(2500, ErosionFlowRecipeSerializer.resultChanceFromJson(j));
    }
}
