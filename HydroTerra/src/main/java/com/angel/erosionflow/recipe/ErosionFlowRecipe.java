package com.angel.erosionflow.recipe;

import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Receta del multibloque de andamio (tipo {@code erosionflow:scaffold}).
 * Un ingrediente → resultado tras {@code duration} ticks (escalado por tier)
 * más un subproducto con probabilidad calculada por estequiometría.
 */
public class ErosionFlowRecipe implements Recipe<Container> {
    private final ResourceLocation id;
    private final Ingredient input;
    private final ItemStack result;
    private final ItemStack byproduct;
    private final int duration;
    private final int chance;
    private final int consume;
    /** Id del módulo que la procesa (p. ej. trituradora o fundidora). */
    private final String module;
    /** Chance del resultado sobre 10000 (defecto 10000 = siempre). */
    private final int resultChance;
    /** Agua (u otro fluido) que consume la receta. Vacío si no usa. */
    private final net.minecraftforge.fluids.FluidStack fluidInput;
    /** Subproducto líquido (p. ej. agua sucia del lavado). Vacío si no hay. */
    private final net.minecraftforge.fluids.FluidStack byproductFluid;

    public ErosionFlowRecipe(ResourceLocation id, Ingredient input, ItemStack result,
                             ItemStack byproduct, int duration, int chance, int consume,
                             String module, int resultChance,
                             net.minecraftforge.fluids.FluidStack fluidInput,
                             net.minecraftforge.fluids.FluidStack byproductFluid) {
        this.id = id;
        this.input = input;
        this.result = result;
        this.byproduct = byproduct;
        this.duration = duration;
        this.chance = chance;
        this.consume = consume;
        this.module = module;
        this.resultChance = resultChance;
        this.fluidInput = fluidInput;
        this.byproductFluid = byproductFluid;
    }

    public Ingredient getInput() {
        return input;
    }

    public ItemStack getByproduct() {
        return byproduct;
    }

    /** Ticks base de proceso (se dividen por tier del multibloque). */
    public int getDuration() {
        return duration;
    }

    /** Chance del subproducto sobre 10000 (ChanceLogic GTCEu-like). */
    public int getChance() {
        return chance;
    }

    /** Unidades de input consumidas por cocción. */
    public int getConsume() {
        return consume;
    }

    /** Módulo que procesa esta receta (id de su bloque). */
    public String getModule() {
        return module;
    }

    /** Chance del RESULTADO sobre 10000 (10000 = siempre sale; lavado usa menos). */
    public int getResultChance() {
        return resultChance;
    }

    public net.minecraftforge.fluids.FluidStack getFluidInput() {
        return fluidInput;
    }

    public net.minecraftforge.fluids.FluidStack getByproductFluid() {
        return byproductFluid;
    }

    /** Todas las recetas del módulo que aceptan el contenido (el módulo elige una al azar). */
    public static java.util.List<ErosionFlowRecipe> findAllFor(net.minecraft.world.level.Level level,
                                                               Container container, String moduleId) {
        return level.getRecipeManager()
                .getAllRecipesFor(com.angel.erosionflow.recipe.EFRecipes.SCAFFOLD_TYPE.get()).stream()
                .filter(r -> r.getModule().equals(moduleId) && r.matches(container, level))
                .collect(java.util.stream.Collectors.toList());
    }

    @Override
    public boolean matches(Container container, Level level) {
        return input.test(container.getItem(0));
    }

    @Override
    public ItemStack assemble(Container container, RegistryAccess registryAccess) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registryAccess) {
        return result.copy();
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return EFRecipes.SCAFFOLD_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return EFRecipes.SCAFFOLD_TYPE.get();
    }
}
