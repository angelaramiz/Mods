package com.angel.erosionflow.compat.jei;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.EFBlocks;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;

/**
 * Categoría JEI "Estructuras": cada tamaño (basic/mid) × cada módulo, con * las 3 capas dibujadas como rejillas de slots con el ítem 3D real de cada
 * bloque (tooltips con el nombre). Sin código GL: robusto y solo API pública.
 * Los datos de las capas siguen en {@link StructureDiagrams} (puros).
 */
public class StructureCategory implements IRecipeCategory<StructureCategory.Entry> {
    public record Entry(String descKey, List<String> diagram, Block module) {}

    public static final mezz.jei.api.recipe.RecipeType<Entry> TYPE =
            mezz.jei.api.recipe.RecipeType.create(ErosionFlow.MODID, "structure", Entry.class);

    private static Entry basic(Block module) {
        return new Entry("jei.erosionflow.structure_basic_desc", StructureDiagrams.basic(), module);
    }

    private static Entry mid(Block module) {
        return new Entry("jei.erosionflow.structure_mid_desc", StructureDiagrams.mid(), module);
    }

    public static final List<Entry> ALL = List.of(
            basic(EFBlocks.SCAFFOLD_CRUSHER.get()),
            basic(EFBlocks.SCAFFOLD_SMELTER.get()),
            basic(EFBlocks.SCAFFOLD_WASHER.get()),
            basic(EFBlocks.SCAFFOLD_CENTRIFUGE.get()),
            basic(EFBlocks.SCAFFOLD_COKE_OVEN.get()),
            basic(EFBlocks.SCAFFOLD_COMPACTOR.get()),
            mid(EFBlocks.SCAFFOLD_CRUSHER.get()),
            mid(EFBlocks.SCAFFOLD_SMELTER.get()),
            mid(EFBlocks.SCAFFOLD_WASHER.get()),
            mid(EFBlocks.SCAFFOLD_CENTRIFUGE.get()),
            mid(EFBlocks.SCAFFOLD_COKE_OVEN.get()),
            mid(EFBlocks.SCAFFOLD_COMPACTOR.get()),
            basic(EFBlocks.SCAFFOLD_BOILER.get()),
            mid(EFBlocks.SCAFFOLD_BOILER.get()));

    private static final int W = 284;
    private static final int H = 154;
    private static final int CELL = 18;
    private static final int GAP = 6;
    private static final int GRID_TOP = 14;
    private static final int GRID_REF_H = 90; // alto de referencia (capa mid 5x5)

    private final IDrawable background;
    private final IDrawable icon;

    public StructureCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(W, H);
        this.icon = guiHelper.createDrawableIngredient(mezz.jei.api.constants.VanillaTypes.ITEM_STACK,
                new net.minecraft.world.item.ItemStack(EFBlocks.SCAFFOLD_CONTROLLER.get()));
    }

    @Override
    public mezz.jei.api.recipe.RecipeType<Entry> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.erosionflow.structures");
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
        return W;
    }

    @Override
    public int getHeight() {
        return H;
    }

    private static ItemStack stackFor(char c, Block module) {
        if (c == '#') return new ItemStack(EFBlocks.PRIMITIVE_SUPPORT.get());
        if (c == 'S' || c == 'H') return new ItemStack(EFBlocks.PRIMITIVE_SUPPORT.get());
        if (c == 'F') return new ItemStack(EFBlocks.SCAFFOLD_FRAME.get());
        if (c == 'C') return new ItemStack(EFBlocks.SCAFFOLD_CONTROLLER.get());
        if (c == 'M') return new ItemStack(module);
        if (c == '^') return new ItemStack(EFBlocks.SCAFFOLD_FUNNEL.get());
        if (c == 'v') return new ItemStack(EFBlocks.SCAFFOLD_OUTPUT_FUNNEL.get());
        return null;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Entry recipe, IFocusGroup focuses) {
        List<List<String>> layers = new ArrayList<>();
        List<String> cur = null;
        for (String row : recipe.diagram()) {
            if (row.startsWith("y")) {
                cur = new ArrayList<>();
                layers.add(cur);
            } else if (cur != null) {
                cur.add(row);
            }
        }
        if (layers.size() != 3) return;
        int n = layers.get(0).size();
        int layerW = n * CELL;
        int x0 = (W - (3 * layerW + 2 * GAP)) / 2;
        int y0 = GRID_TOP + (GRID_REF_H - n * CELL) / 2;
        for (int l = 0; l < 3; l++) {
            List<String> grid = layers.get(l);
            for (int z = 0; z < grid.size(); z++) {
                String row = grid.get(z);
                for (int x = 0; x < row.length(); x++) {
                    ItemStack st = stackFor(row.charAt(x), recipe.module());
                    if (st == null) continue;
                    builder.addSlot(RecipeIngredientRole.RENDER_ONLY,
                                    x0 + l * (layerW + GAP) + x * CELL, y0 + z * CELL)
                            .addItemStack(st);
                }
            }
        }
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder extras, Entry recipe, IFocusGroup focuses) {
        List<FormattedText> lines = new ArrayList<>();
        lines.add(Component.translatable(recipe.descKey()));
        lines.add(Component.translatable("jei.erosionflow.structure_layers"));
        lines.add(Component.translatable("jei.erosionflow.structure_legend"));
        extras.addText(lines, W - 10, 44).setPosition(5, GRID_TOP + GRID_REF_H + 4);
    }
}
