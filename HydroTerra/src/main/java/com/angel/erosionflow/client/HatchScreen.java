package com.angel.erosionflow.client;

import com.angel.erosionflow.gui.HatchMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Pantalla del hatch de ítems (4 slots + inventario, panel oscuro propio). */
public class HatchScreen extends AbstractContainerScreen<HatchMenu> {
    private static final int PANEL_W = 176;
    private static final int PANEL_H = 168;

    public HatchScreen(HatchMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = PANEL_W;
        this.imageHeight = PANEL_H;
        this.titleLabelY = 6;
        this.inventoryLabelY = 72;
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partial) {
        renderBackground(gfx);
        super.render(gfx, mouseX, mouseY, partial);
        renderTooltip(gfx, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics gfx, float partial, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        gfx.fill(x, y, x + PANEL_W, y + PANEL_H, 0xF0101018);
        gfx.renderOutline(x, y, PANEL_W, PANEL_H, 0xFF3A3A44);
    }

    @Override
    protected void renderLabels(GuiGraphics gfx, int mouseX, int mouseY) {
        gfx.drawString(font, title, 8, titleLabelY, 0xFFC8C8D0, false);
        gfx.drawString(font, Component.translatable("container.inventory"),
                8, inventoryLabelY, 0xFF6C6C7C, false);
    }
}
