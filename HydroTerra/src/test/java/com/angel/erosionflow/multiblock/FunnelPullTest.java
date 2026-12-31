package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.BootstrapTest;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.items.ItemStackHandler;
import org.junit.Test;

import static org.junit.Assert.*;

/** Lógica pura del pull del embudo: qué slot cede 1 ítem al buffer. */
public class FunnelPullTest extends BootstrapTest {

    private static ItemStackHandler source(ItemStack... stacks) {
        ItemStackHandler h = new ItemStackHandler(stacks.length);
        for (int i = 0; i < stacks.length; i++) h.setStackInSlot(i, stacks[i]);
        return h;
    }

    private static ItemStackHandler dest(ItemStack... stacks) {
        ItemStackHandler h = new ItemStackHandler(2);
        for (int i = 0; i < stacks.length && i < 2; i++) h.setStackInSlot(i, stacks[i]);
        return h;
    }

    @Test
    public void bufferVacio_tiraDelPrimerSlotConAlgo() {
        ItemStackHandler src = source(ItemStack.EMPTY, new ItemStack(Items.COBBLESTONE, 3));
        assertEquals(1, ScaffoldFunnelBlockEntity.findPullSlot(src, dest()));
    }

    @Test
    public void bufferMismoItemConHueco_tira() {
        ItemStackHandler src = source(new ItemStack(Items.COBBLESTONE, 2));
        assertEquals(0, ScaffoldFunnelBlockEntity.findPullSlot(src,
                dest(new ItemStack(Items.COBBLESTONE, 60))));
    }

    @Test
    public void bufferLleno_noTira() {
        ItemStackHandler src = source(new ItemStack(Items.COBBLESTONE, 2));
        assertEquals(-1, ScaffoldFunnelBlockEntity.findPullSlot(src,
                dest(new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.SAND, 64))));
    }

    @Test
    public void slot0LlenoPeroSlot1Libre_tira() {
        ItemStackHandler src = source(new ItemStack(Items.COBBLESTONE, 2));
        assertEquals(0, ScaffoldFunnelBlockEntity.findPullSlot(src,
                dest(new ItemStack(Items.SAND, 64))));
    }

    @Test
    public void bufferOtroItemSinHueco_noTira() {
        ItemStackHandler src = source(new ItemStack(Items.COBBLESTONE, 2));
        assertEquals(-1, ScaffoldFunnelBlockEntity.findPullSlot(src,
                dest(new ItemStack(Items.SAND, 64), new ItemStack(Items.GRAVEL, 64))));
    }

    @Test
    public void fuenteVacia_noTira() {
        ItemStackHandler src = source(ItemStack.EMPTY, ItemStack.EMPTY);
        assertEquals(-1, ScaffoldFunnelBlockEntity.findPullSlot(src, dest()));
    }

    @Test
    public void simularNoConsumeLaFuente() {
        ItemStackHandler src = source(new ItemStack(Items.COBBLESTONE, 3));
        ScaffoldFunnelBlockEntity.findPullSlot(src, dest());
        assertEquals(3, src.getStackInSlot(0).getCount());
    }

    @Test
    public void peek_devuelveElPrimerNoVacio() {
        ItemStackHandler h = dest(ItemStack.EMPTY, new ItemStack(Items.SAND, 5));
        assertEquals(Items.SAND, ScaffoldFunnelBlockEntity.peekFirstNonEmpty(h).getItem());
        assertTrue(ScaffoldFunnelBlockEntity.peekFirstNonEmpty(dest()).isEmpty());
    }

    @Test
    public void consume_reparteEnOrden() {
        ItemStackHandler h = dest(new ItemStack(Items.SAND, 3), new ItemStack(Items.SAND, 4));
        ItemStack taken = ScaffoldFunnelBlockEntity.consumeAcross(h, 5);
        assertEquals(Items.SAND, taken.getItem());
        assertEquals(5, taken.getCount());
        assertTrue(h.getStackInSlot(0).isEmpty());
        assertEquals(2, h.getStackInSlot(1).getCount());
    }

    @Test
    public void insert_llenaSlot0YLuegoSlot1() {
        ItemStackHandler h = dest();
        ItemStack rest = ScaffoldFunnelBlockEntity.insertInto(h, new ItemStack(Items.SAND, 70));
        assertEquals(64, h.getStackInSlot(0).getCount());
        assertEquals(6, h.getStackInSlot(1).getCount());
        assertTrue(rest.isEmpty());
    }

    @Test
    public void insert_llenoDevuelveSobrante() {
        ItemStackHandler h = dest(new ItemStack(Items.SAND, 64), new ItemStack(Items.SAND, 64));
        ItemStack rest = ScaffoldFunnelBlockEntity.insertInto(h, new ItemStack(Items.SAND, 5));
        assertEquals(5, rest.getCount());
    }
}
