package com.angel.erosionflow.multiblock;

import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Contenedor mínimo para consultar recetas en el RecipeManager:
 * slot 0 = entrada, slot 1 = salida. Desacopla la receta del BlockEntity.
 */
public class SingleStackContainer implements Container {
    private final NonNullList<ItemStack> items = NonNullList.withSize(2, ItemStack.EMPTY);

    public ItemStack getInput() {
        return items.get(0);
    }

    public void setInput(ItemStack stack) {
        items.set(0, stack);
    }

    @Override
    public int getContainerSize() {
        return 2;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack st : items) {
            if (!st.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack st = items.get(slot);
        if (st.isEmpty()) return ItemStack.EMPTY;
        ItemStack taken = st.copy();
        taken.setCount(Math.min(amount, st.getCount()));
        st.shrink(taken.getCount());
        if (st.isEmpty()) items.set(slot, ItemStack.EMPTY);
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack st = items.get(slot);
        items.set(slot, ItemStack.EMPTY);
        return st;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
    }

    @Override
    public void setChanged() {
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void clearContent() {
        for (int i = 0; i < items.size(); i++) items.set(i, ItemStack.EMPTY);
    }
}
