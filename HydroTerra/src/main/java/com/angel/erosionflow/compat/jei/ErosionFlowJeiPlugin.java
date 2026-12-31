package com.angel.erosionflow.compat.jei;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.EFBlocks;
import com.angel.erosionflow.recipe.EFRecipes;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Plugin de JEI (descubierto por anotación; esta clase solo se carga si
 * JEI está instalado, así el mod funciona sin él). Referencia
 * {@code net.minecraft.client.Minecraft}: jamás cargar en servidor
 * dedicado (solo JEI la toca, y JEI es solo-cliente).
 *
 * <p>Categorías POR MÓDULO (estilo GT): cada máquina tiene su propia
 * categoría con sus recetas y su icono — nada mezclado en una sola.
 * La bomba de aire no tiene categoría: es un bloque standalone sin recetas.</p>
 */
@JeiPlugin
public class ErosionFlowJeiPlugin implements IModPlugin {
    /** Registro por módulo: (path del módulo, bloque icono). */
    private record Mod(String path,
                       net.minecraftforge.registries.RegistryObject<net.minecraft.world.level.block.Block> block) {}

    private static final List<Mod> MODULOS = List.of(
            new Mod("scaffold_crusher", EFBlocks.SCAFFOLD_CRUSHER),
            new Mod("scaffold_smelter", EFBlocks.SCAFFOLD_SMELTER),
            new Mod("scaffold_washer", EFBlocks.SCAFFOLD_WASHER),
            new Mod("scaffold_centrifuge", EFBlocks.SCAFFOLD_CENTRIFUGE),
            new Mod("scaffold_coke_oven", EFBlocks.SCAFFOLD_COKE_OVEN),
            new Mod("scaffold_compactor", EFBlocks.SCAFFOLD_COMPACTOR),
            new Mod("scaffold_boiler", EFBlocks.SCAFFOLD_BOILER));

    private final java.util.List<ScaffoldCategory> categorias = new java.util.ArrayList<>();

    @Override
    public ResourceLocation getPluginUid() {
        return new ResourceLocation(ErosionFlow.MODID, "jei_plugin");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        categorias.clear();
        var guiHelper = registration.getJeiHelpers().getGuiHelper();
        for (Mod m : MODULOS) {
            ScaffoldCategory cat = new ScaffoldCategory(guiHelper, m.path(), m.block());
            categorias.add(cat);
            registration.addRecipeCategories(cat);
        }
        registration.addRecipeCategories(
                new StructureCategory(guiHelper));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var todas = mc.level.getRecipeManager().getAllRecipesFor(EFRecipes.SCAFFOLD_TYPE.get());
        for (ScaffoldCategory cat : categorias) {
            registration.addRecipes(cat.recipeType(), todas.stream()
                    .filter(r -> cat.moduleId().equals(r.getModule()))
                    .collect(java.util.stream.Collectors.toList()));
        }
        registration.addRecipes(StructureCategory.TYPE, StructureCategory.ALL);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (int i = 0; i < categorias.size(); i++) {
            registration.addRecipeCatalysts(categorias.get(i).recipeType(),
                    new net.minecraft.world.item.ItemStack(MODULOS.get(i).block().get()));
        }
        registration.addRecipeCatalysts(StructureCategory.TYPE, EFBlocks.SCAFFOLD_CONTROLLER.get());
    }
}
