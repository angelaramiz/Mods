package com.angel.erosionflow.gui;

import com.angel.erosionflow.multiblock.ScaffoldControllerBlockEntity;
import com.angel.erosionflow.net.Net;
import com.angel.erosionflow.registry.EFMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Menú SOLO-DIAGNÓSTICO del controlador: sin slots interactivos. El
 * servidor empaqueta el estado al abrir y lo reempuja cada segundo
 * ({@code broadcastChanges} + {@code PanelSync}) mientras siga abierto;
 * el cliente pinta el último snapshot (ver pantalla).
 */
public class ControllerMenu extends AbstractContainerMenu {
    /** Último snapshot (servidor lo regenera, cliente lo recibe). */
    private CompoundTag data;
    /** Solo servidor (null en cliente): de dónde regenerar el snapshot. */
    private final Level level;
    private final BlockPos controller;
    private final ServerPlayer opener;
    private long lastSync = -100;

    /** Vía MenuType (cliente y servidor pasan por la factory). */
    public ControllerMenu(int id, Inventory inv, FriendlyByteBuf buf) {
        this(id, buf.readNbt(), null, null, null);
    }

    /** Vía directa del servidor al abrir. */
    public ControllerMenu(int id, CompoundTag data, Level level, BlockPos controller,
                          ServerPlayer opener) {
        super(EFMenus.CONTROLLER.get(), id);
        this.data = data;
        this.level = level;
        this.controller = controller;
        this.opener = opener;
    }

    public CompoundTag data() {
        return data;
    }

    /** Snapshot nuevo desde la red (cliente) o regenerado (servidor). */
    public void updateData(CompoundTag tag) {
        this.data = tag;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (level == null || opener == null || opener.hasDisconnected()
                || opener.containerMenu != this) {
            return;
        }
        long now = level.getGameTime();
        if (now - lastSync < Net.PANEL_SYNC_INTERVAL) return;
        lastSync = now;
        if (level.getBlockEntity(controller) instanceof ScaffoldControllerBlockEntity be) {
            updateData(ControllerPanel.buildData(level, be));
            Net.sendPanel(opener, containerId, data);
        }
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
