package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.recipe.ErosionFlowRecipe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.junit.Test;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;

import static org.junit.Assert.*;

/** Multi-yield: cada lavado tira TODAS sus recetas, no solo la elegida. */
public class MultiYieldTest extends BootstrapTest {

    private static ErosionFlowRecipe receta(String id, int resultChance) {
        return new ErosionFlowRecipe(
                new ResourceLocation("erosionflow:" + id),
                Ingredient.of(new ItemStack(Items.SAND)),
                new ItemStack(Items.GLASS),
                ItemStack.EMPTY, 200, 0, 1,
                ScaffoldPattern.CRUSHER_ID, resultChance,
                net.minecraftforge.fluids.FluidStack.EMPTY,
                net.minecraftforge.fluids.FluidStack.EMPTY);
    }

    private static java.util.function.IntSupplier rolls(int... values) {
        Queue<Integer> q = new ArrayDeque<>();
        for (int v : values) q.add(v);
        return q::remove;
    }

    @Test
    public void principal_noSeRepite() {
        ErosionFlowRecipe main = receta("wash_a", 10000);
        ErosionFlowRecipe other = receta("wash_b", 10000);
        var won = ScaffoldModuleBlockEntity.rollExtras(
                List.of(main, other), main.getId(), rolls(0, 0));
        assertEquals(1, won.size());
        assertEquals(other.getId(), won.get(0).getId());
    }

    @Test
    public void cadaUnaTiraSuChance() {
        ErosionFlowRecipe main = receta("wash_a", 10000);
        ErosionFlowRecipe rica = receta("wash_b", 10000); // roll 0 < 10000: sale
        ErosionFlowRecipe pobre = receta("wash_c", 0); // roll 0 < 0: falso, no sale
        var won = ScaffoldModuleBlockEntity.rollExtras(
                List.of(main, rica, pobre), main.getId(), rolls(0, 0));
        assertEquals(1, won.size());
        assertEquals(rica.getId(), won.get(0).getId());
    }

    @Test
    public void tiradaAlta_noSale() {
        ErosionFlowRecipe main = receta("wash_a", 10000);
        ErosionFlowRecipe other = receta("wash_b", 2500); // roll 5000 >= 2500: no sale
        var won = ScaffoldModuleBlockEntity.rollExtras(
                List.of(main, other), main.getId(), rolls(5000));
        assertTrue(won.isEmpty());
    }
}
