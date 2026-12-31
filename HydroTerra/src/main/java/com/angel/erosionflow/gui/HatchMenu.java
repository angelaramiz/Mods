package com.angel.erosionflow.gui;

import com.angel.erosionflow.registry.EFMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.SlotItemHandler;

/**
 * Interfaz de los hatches de ítems (embudo de entrada y de salida):
 * 4 slots en fila + inventario del jugador debajo. Sin shift-clic
 * (buffer diagnóstico, no cofre).
 */
public class HatchMenu extends AbstractContainerMenu {
    public HatchMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, inv, leerHandler(inv, buf.readBlockPos()));
    }

    /** Apertura directa del servidor (el bloque la llama con su posición). */
    public HatchMenu(int id, Inventory inv, BlockPos pos) {
        this(id, inv, leerHandler(inv, pos));
    }

    public HatchMenu(int id, Inventory inv, IItemHandler handler) {
        super(EFMenus.HATCH.get(), id);
        for (int i = 0; i < 4 && i < handler.getSlots(); i++) {
            addSlot(new SlotItemHandler(handler, i, 26 + i * 36, 35));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inv, col, 8 + col * 18, 142));
        }
    }

    private static IItemHandler leerHandler(Inventory inv, BlockPos pos) {
        BlockEntity be = inv.player.level().getBlockEntity(pos);
        if (be != null) {
            IItemHandler h = be.getCapability(ForgeCapabilities.ITEM_HANDLER, null).orElse(null);
            if (h != null && h.getSlots() >= 4) return h;
        }
        // Handler fantasma: el menú abre vacío en vez de crashear (bloque roto).
        return new net.minecraftforge.items.ItemStackHandler(4);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
