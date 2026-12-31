package com.angel.erosionflow.recipe;

import com.angel.erosionflow.chem.Stoichiometry;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * Serializer de {@link ErosionFlowRecipe}: JSON de datapack + sync de red.
 *
 * <p>JSON esperado:</p>
 * <pre>
 * {
 *   "type": "erosionflow:scaffold",
 *   "ingredient": {"item": "minecraft:gravel"},
 *   "result": {"item": "minecraft:sand", "count": 1},
 *   "byproduct": {"item": "erosionflow:dust_layer", "count": 1},
 *   "duration": 200,
 *   "mainMoles": 4, "byproductMoles": 1
 * }
 * </pre>
 * Si hay byproduct, la chance se calcula con {@link Stoichiometry#chanceForByproduct}
 * a partir de {@code mainMoles}/{@code byproductMoles} (o con {@code "chance"}. explícito).
 */
public class ErosionFlowRecipeSerializer implements RecipeSerializer<ErosionFlowRecipe> {

    @Override
    public ErosionFlowRecipe fromJson(ResourceLocation id, JsonObject json) {
        Ingredient input = Ingredient.fromJson(GsonHelper.getAsJsonObject(json, "ingredient"));
        JsonObject resultJson = GsonHelper.getAsJsonObject(json, "result");
        ItemStack result = itemStack(resultJson, "result");
        ItemStack byproduct = ItemStack.EMPTY;
        int chance = 0;
        if (json.has("byproduct")) {
            byproduct = itemStack(GsonHelper.getAsJsonObject(json, "byproduct"), "byproduct");
            chance = computeChance(json);
        }
        int duration = GsonHelper.getAsInt(json, "duration", 200);
        int consume = GsonHelper.getAsInt(json, "consume", 1);
        String module = moduleFromJson(json);
        int resultChance = resultChanceFromJson(json);
        net.minecraftforge.fluids.FluidStack fluidInput = fluidOrEmpty(json, "fluidInput");
        net.minecraftforge.fluids.FluidStack byproductFluid = fluidOrEmpty(json, "byproductFluid");
        return new ErosionFlowRecipe(id, input, result, byproduct, duration, chance, consume,
                module, resultChance, fluidInput, byproductFluid);
    }

    /** Módulo dueño de la receta; sin campo, es de la trituradora. */
    static String moduleFromJson(JsonObject json) {
        return GsonHelper.getAsString(json, "module",
                com.angel.erosionflow.multiblock.ScaffoldPattern.CRUSHER_ID);
    }

    /** Chance del resultado; sin campo, siempre sale (10000). */
    static int resultChanceFromJson(JsonObject json) {
        return GsonHelper.getAsInt(json, "resultChance", Stoichiometry.MAX_CHANCE);
    }

    /** {"fluid": "id", "amount": mb}; ausente = vacío. Falla si el fluido no existe. */
    static net.minecraftforge.fluids.FluidStack fluidOrEmpty(JsonObject parent, String key) {
        if (!parent.has(key)) return net.minecraftforge.fluids.FluidStack.EMPTY;
        JsonObject o = GsonHelper.getAsJsonObject(parent, key);
        String fluidName = GsonHelper.getAsString(o, "fluid");
        net.minecraft.world.level.material.Fluid fluid =
                ForgeRegistries.FLUIDS.getValue(new ResourceLocation(fluidName));
        if (fluid == null || fluid == net.minecraft.world.level.material.Fluids.EMPTY) {
            throw new JsonSyntaxException("fluido desconocido: " + fluidName);
        }
        return new net.minecraftforge.fluids.FluidStack(fluid, GsonHelper.getAsInt(o, "amount", 1000));
    }

    @Nullable
    @Override
    public ErosionFlowRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
        try {
            Ingredient input = Ingredient.fromNetwork(buf);
            ItemStack result = buf.readItem();
            ItemStack byproduct = buf.readItem();
            int duration = buf.readVarInt();
            int chance = buf.readVarInt();
            int consume = buf.readVarInt();
            String module = buf.readUtf();
            int resultChance = buf.readVarInt();
            net.minecraftforge.fluids.FluidStack fluidInput = buf.readFluidStack();
            net.minecraftforge.fluids.FluidStack byproductFluid = buf.readFluidStack();
            return new ErosionFlowRecipe(id, input, result, byproduct, duration, chance, consume,
                    module, resultChance, fluidInput, byproductFluid);
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public void toNetwork(FriendlyByteBuf buf, ErosionFlowRecipe recipe) {
        recipe.getInput().toNetwork(buf);
        buf.writeItem(recipe.getResultItem(RegistryAccess.EMPTY));
        buf.writeItem(recipe.getByproduct());
        buf.writeVarInt(recipe.getDuration());
        buf.writeVarInt(recipe.getChance());
        buf.writeVarInt(recipe.getConsume());
        buf.writeUtf(recipe.getModule());
        buf.writeVarInt(recipe.getResultChance());
        buf.writeFluidStack(recipe.getFluidInput());
        buf.writeFluidStack(recipe.getByproductFluid());
    }

    /** Chance (0..10000) desde mainMoles/byproductMoles o "chance" explícito. */
    static int computeChance(JsonObject json) {
        if (json.has("chance")) {
            return GsonHelper.getAsInt(json, "chance");
        }
        if (!json.has("mainMoles") || !json.has("byproductMoles")) {
            throw new JsonSyntaxException("byproduct requiere mainMoles+byproductMoles o chance explícita");
        }
        int main = GsonHelper.getAsInt(json, "mainMoles");
        int by = GsonHelper.getAsInt(json, "byproductMoles");
        return Stoichiometry.chanceForByproduct(main, by, Stoichiometry.MAX_CHANCE);
    }

    private static ItemStack itemStack(JsonObject json, String name) {
        String itemName = GsonHelper.getAsString(json, "item");
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(itemName));
        if (item == null || item == Items.AIR) {
            throw new JsonSyntaxException("item desconocido en " + name + ": " + itemName);
        }
        int count = GsonHelper.getAsInt(json, "count", 1);
        return new ItemStack(item, count);
    }
}
