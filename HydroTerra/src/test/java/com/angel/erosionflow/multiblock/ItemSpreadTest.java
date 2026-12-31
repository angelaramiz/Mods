package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.BootstrapTest;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

/** Reparto de ítems entre VARIOS inventarios de salida detectados. */
public class ItemSpreadTest extends BootstrapTest {

    private static ItemStackHandler handler(int slots) {
        return new ItemStackHandler(slots);
    }

    @Test
    public void llenaElPrimeroYReparteAlSegundo() {
        ItemStackHandler a = handler(1);
        a.setStackInSlot(0, new ItemStack(Items.SAND, 64)); // lleno
        ItemStackHandler b = handler(1);
        ItemStack leftover = ScaffoldModuleBlockEntity.insertAcross(
                List.<IItemHandler>of(a, b), new ItemStack(Items.SAND, 70));
        assertEquals(64, a.getStackInSlot(0).getCount());
        assertEquals(64, b.getStackInSlot(0).getCount());
        assertEquals(6, leftover.getCount());
    }

    @Test
    public void completaElParcialAntesDePasarAlSiguiente() {
        ItemStackHandler a = handler(1);
        a.setStackInSlot(0, new ItemStack(Items.SAND, 60)); // caben 4
        ItemStackHandler b = handler(1);
        ItemStack leftover = ScaffoldModuleBlockEntity.insertAcross(
                List.<IItemHandler>of(a, b), new ItemStack(Items.SAND, 64));
        assertEquals(64, a.getStackInSlot(0).getCount());
        assertEquals(60, b.getStackInSlot(0).getCount());
        assertTrue(leftover.isEmpty());
    }

    @Test
    public void sinHuecoDevuelveTodo() {
        ItemStackHandler full = handler(1);
        full.setStackInSlot(0, new ItemStack(Items.SAND, 64));
        ItemStack leftover = ScaffoldModuleBlockEntity.insertAcross(
                List.<IItemHandler>of(full), new ItemStack(Items.SAND, 10));
        assertEquals(10, leftover.getCount());
    }

    @Test
    public void rechazaItemDistintoYPasaAlSiguiente() {
        ItemStackHandler a = handler(1);
        a.setStackInSlot(0, new ItemStack(Items.SAND, 10));
        ItemStackHandler b = handler(1);
        ItemStack leftover = ScaffoldModuleBlockEntity.insertAcross(
                List.<IItemHandler>of(a, b), new ItemStack(Items.GRAVEL, 5));
        assertEquals(10, a.getStackInSlot(0).getCount());
        assertEquals(5, b.getStackInSlot(0).getCount());
        assertTrue(leftover.isEmpty());
    }

    @Test
    public void listaVaciaDevuelveLaPila() {
        ItemStack leftover = ScaffoldModuleBlockEntity.insertAcross(
                List.of(), new ItemStack(Items.SAND, 3));
        assertEquals(3, leftover.getCount());
    }

    @Test
    public void noModificaLaPilaOriginal() {
        ItemStackHandler a = handler(1);
        ItemStack src = new ItemStack(Items.SAND, 8);
        ScaffoldModuleBlockEntity.insertAcross(List.<IItemHandler>of(a), src);
        assertEquals(8, src.getCount());
    }
}
