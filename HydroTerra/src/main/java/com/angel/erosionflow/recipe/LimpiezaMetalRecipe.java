package com.angel.erosionflow.recipe;

import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.oxidacion.CascarillaItems;
import com.angel.erosionflow.oxidacion.OxidacionNbt;
import com.angel.erosionflow.oxidacion.OxidacionEventos;
import com.google.gson.JsonObject;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.inventory.CraftingContainer;


/**
 * H3-F20: receta de mesa de trabajo para limpiar metal oxidado con una lima,
 * martillo u otra herramienta simple. Un ítem oxidado (pila de 1) + una
 * herramienta → el mismo ítem limpio; la herramienta no se consume y en el
 * hueco del metal quedan los ítems de cascarilla/óxido de la masa perdida.
 */
public class LimpiezaMetalRecipe implements CraftingRecipe {

    private final ResourceLocation id;

    public LimpiezaMetalRecipe(ResourceLocation id) {
        this.id = id;
    }

    @Override
    public boolean matches(CraftingContainer inv, Level level) {
        int oxidados = 0;
        int herramientas = 0;
        int total = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (st.isEmpty()) continue;
            total++;
            if (OxidacionNbt.esOxidable(st, Materiales.tablaActiva())
                    && OxidacionNbt.tieneOxidacion(st)) {
                // La pila completa se limpia a la vez; la cascarilla resultante debe caber en una pila.
                if (OxidacionNbt.cicloMb(st) * st.getCount() > 64) return false;
                oxidados++;
            } else if (OxidacionEventos.esHerramientaLimpieza(st)) {
                if (st.getCount() != 1) return false;
                herramientas++;
            } else {
                return false;
            }
        }
        return oxidados == 1 && herramientas == 1 && total == 2;
    }

    private static ItemStack oxidadoEn(CraftingContainer inv) {
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty() && OxidacionNbt.esOxidable(st, Materiales.tablaActiva())
                    && OxidacionNbt.tieneOxidacion(st)) {
                return st;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack assemble(CraftingContainer inv, RegistryAccess registryAccess) {
        ItemStack ox = oxidadoEn(inv);
        if (ox.isEmpty()) return ItemStack.EMPTY;
        ItemStack resultado = ox.copy();
        OxidacionNbt.limpiarItem(resultado);
        return resultado;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer inv) {
        NonNullList<ItemStack> restos = NonNullList.withSize(inv.getContainerSize(), ItemStack.EMPTY);
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (st.isEmpty()) continue;
            if (OxidacionNbt.esOxidable(st, Materiales.tablaActiva())
                    && OxidacionNbt.tieneOxidacion(st)) {
                int porUnidad = OxidacionNbt.limpiarItem(st.copy());
                int total = porUnidad * Math.max(1, st.getCount());
                String mat = OxidacionNbt.materialId(st);
                if (total > 0) restos.set(i, CascarillaItems.crearPila(mat, total));
            } else if (OxidacionEventos.esHerramientaLimpieza(st)) {
                // La lima/martillo simple no se gasta al limpiar en la mesa.
                restos.set(i, st.copy());
            }
        }
        return restos;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registryAccess) {
        return ItemStack.EMPTY;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> lista = NonNullList.create();
        lista.add(Ingredient.of(com.angel.erosionflow.registry.EFItems.LIMA.get(),
                com.angel.erosionflow.registry.EFItems.HAMMER.get(),
                com.angel.erosionflow.registry.EFItems.COPPER_HAMMER.get(),
                com.angel.erosionflow.registry.EFItems.BRONZE_HAMMER.get()));
        return lista;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return EFRecipes.LIMPIEZA_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return RecipeType.CRAFTING;
    }

    @Override
    public CraftingBookCategory category() {
        return CraftingBookCategory.MISC;
    }

    /** Serializer JSON vacío: la receta es dinámica y mira el NBT de oxidación. */
    public static class Serializer implements RecipeSerializer<LimpiezaMetalRecipe> {
        @Override
        public LimpiezaMetalRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new LimpiezaMetalRecipe(id);
        }

        @Override
        public LimpiezaMetalRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            return new LimpiezaMetalRecipe(id);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, LimpiezaMetalRecipe recipe) {
            // sin datos adicionales
        }
    }
}
