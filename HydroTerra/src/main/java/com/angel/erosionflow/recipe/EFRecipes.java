package com.angel.erosionflow.recipe;

import com.angel.erosionflow.ErosionFlow;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Registro de recetas propio (Forge puro, sin dependencias de otros mods). */
public final class EFRecipes {
    private EFRecipes() {}

    public static final DeferredRegister<RecipeType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.RECIPE_TYPES, ErosionFlow.MODID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, ErosionFlow.MODID);

    public static final RegistryObject<RecipeType<ErosionFlowRecipe>> SCAFFOLD_TYPE =
            TYPES.register("scaffold", () -> new RecipeType<>() {
                @Override
                public String toString() {
                    return ErosionFlow.MODID + ":scaffold";
                }
            });

    public static final RegistryObject<RecipeSerializer<ErosionFlowRecipe>> SCAFFOLD_SERIALIZER =
            SERIALIZERS.register("scaffold", ErosionFlowRecipeSerializer::new);

    /** H3-F20: limpieza de metal oxidado en mesa de trabajo (receta dinámica). */
    public static final RegistryObject<RecipeSerializer<LimpiezaMetalRecipe>> LIMPIEZA_SERIALIZER =
            SERIALIZERS.register("limpieza", LimpiezaMetalRecipe.Serializer::new);
}
