package com.angel.erosionflow.compat.jei;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.EFBlocks;
import com.angel.erosionflow.recipe.ErosionFlowRecipe;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;


/**
 * Categoría JEI POR MÓDULO (estilo GT: una por máquina, nada mezclado).
 * La clase es la misma; cada instancia se crea con el módulo que filtra,
 * su tipo de receta propio ({@code erosionflow:<modulo>}) y su icono.
 */
public class ScaffoldCategory implements IRecipeCategory<ErosionFlowRecipe> {
    /** path del módulo sin namespace (p. ej. "scaffold_crusher"). */
    private final String modulePath;
    private final mezz.jei.api.recipe.RecipeType<ErosionFlowRecipe> type;
    private final java.util.function.Supplier<net.minecraft.world.level.block.Block> iconBlock;

    public ScaffoldCategory(IGuiHelper guiHelper, String modulePath,
                            java.util.function.Supplier<net.minecraft.world.level.block.Block> iconBlock) {
        this.modulePath = modulePath;
        this.type = mezz.jei.api.recipe.RecipeType.create(ErosionFlow.MODID, modulePath, ErosionFlowRecipe.class);
        this.iconBlock = iconBlock;
        this.background = guiHelper.createBlankDrawable(120, 54);
        this.icon = guiHelper.createDrawableIngredient(mezz.jei.api.constants.VanillaTypes.ITEM_STACK,
                new net.minecraft.world.item.ItemStack(iconBlock.get()));
    }

    /** Id de módulo completo que filtra esta categoría ("erosionflow:scaffold_crusher"). */
    public String moduleId() {
        return ErosionFlow.MODID + ":" + modulePath;
    }

    public mezz.jei.api.recipe.RecipeType<ErosionFlowRecipe> recipeType() {
        return type;
    }

    private final IDrawable background;
    private final IDrawable icon;

    @Override
    public mezz.jei.api.recipe.RecipeType<ErosionFlowRecipe> getRecipeType() {
        return type;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jade.erosionflow.module." + modulePath);
    }

    @Override
    public IDrawable getBackground() {
        return background;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return 120;
    }

    @Override
    public int getHeight() {
        return 66;
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder extras, ErosionFlowRecipe recipe, IFocusGroup focuses) {
        extras.addText(Component.translatable("jei.erosionflow.duration", recipe.getDuration()), 110, 12)
                .setPosition(5, 41);
        // Con categoría por módulo, la línea de máquina ya la pone el título;
        // aquí solo queda la duración (+ lo que consume si es más de 1).
        if (recipe.getConsume() > 1) {
            extras.addText(Component.translatable("jei.erosionflow.consume", recipe.getConsume()), 110, 12)
                    .setPosition(5, 51);
        }
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, ErosionFlowRecipe recipe, IFocusGroup focuses) {
        builder.addInputSlot(9, 19)
                .addIngredients(recipe.getInput())
                .setStandardSlotBackground();
        var outSlot = builder.addOutputSlot(67, 19)
                .addItemStack(recipe.getResultItem(RegistryAccess.EMPTY))
                .setOutputSlotBackground();
        if (recipe.getResultChance() < com.angel.erosionflow.chem.Stoichiometry.MAX_CHANCE) {
            String pct = pct(recipe.getResultChance());
            outSlot.addRichTooltipCallback((slot, tooltip) ->
                    tooltip.add(Component.translatable("jei.erosionflow.chance", pct)));
        }
        if (!recipe.getByproduct().isEmpty()) {
            String pct = pct(recipe.getChance());
            builder.addSlot(RecipeIngredientRole.OUTPUT, 97, 19)
                    .addItemStack(recipe.getByproduct())
                    .setOutputSlotBackground()
                    .addRichTooltipCallback((slot, tooltip) ->
                            tooltip.add(Component.translatable("jei.erosionflow.chance", pct)));
        }
    }

    /** 2500 → "25", 2550 → "25.5" (para el % del tooltip). */
    private static String pct(int chance) {
        return chance % 100 == 0 ? String.valueOf(chance / 100) : String.valueOf(chance / 100.0);
    }
}
