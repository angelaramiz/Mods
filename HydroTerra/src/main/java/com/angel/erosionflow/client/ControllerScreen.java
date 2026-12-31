package com.angel.erosionflow.client;

import com.angel.erosionflow.gui.ControllerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Panel de diagnóstico del controlador (solo lectura): estado, motivo de
 * fallo y TODO lo que el módulo ve — puertos de fluido con contenido,
 * buffer del embudo y salida de abajo. Se auto-refresca cada segundo
 * (el servidor reempuja el snapshot mientras está abierto).
 */
public class ControllerScreen extends AbstractContainerScreen<ControllerMenu> {
    private static final int PANEL_W = 195;
    private static final int PANEL_H = 186;

    public ControllerScreen(ControllerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = PANEL_W;
        this.imageHeight = PANEL_H;
        this.titleLabelY = 6;
        this.inventoryLabelY = PANEL_H - 94; // sin inventario visible: sin etiqueta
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
        var data = menu.data();
        int x = 8, y = 8;
        gfx.drawString(font, title, x, y, 0xFFC8C8D0, false);
        y += 14;

        boolean formed = data.getBoolean("Formed");
        String modulePath = data.contains("Module")
                ? data.getString("Module").substring(data.getString("Module").indexOf(':') + 1)
                : null;
        if (formed) {
            String status = Component.translatable("gui.erosionflow.formed",
                    data.getInt("Tier"), data.getInt("Size")).getString();
            gfx.drawString(font, status, x, y, 0xFF7CFC7C, false);
            y += 11;
            if (modulePath != null) {
                gfx.drawString(font, Component.translatable(
                        "jade.erosionflow.module." + modulePath).getString(), x, y, 0xFFB0B0C0, false);
                y += 11;
            }
            if (data.contains("Job")) {
                int total = Math.max(1, data.getInt("JobTotal"));
                int pct = Math.min(100, Math.max(0, data.getInt("Progress") * 100 / total));
                String what = data.contains("JobInput")
                        ? net.minecraft.world.item.ItemStack.of(data.getCompound("JobInput")).getHoverName().getString()
                        : data.getString("Job");
                gfx.drawString(font, Component.translatable(
                        "gui.erosionflow.job", what, pct).getString(), x, y, 0xFF7CFC7C, false);
                y += 11;
            } else if (data.contains("BurnTicks")) {
                gfx.drawString(font, Component.translatable(
                        "gui.erosionflow.burning", data.getInt("BurnTicks") / 20).getString(),
                        x, y, 0xFF7CFC7C, false);
                y += 11;
            }
            if (data.getBoolean("Maintenance")) {
                gfx.drawString(font, Component.translatable(
                        "gui.erosionflow.maintenance").getString(), x, y, 0xFFFC6C6C, false);
                y += 11;
            }
        } else {
            gfx.drawString(font, Component.translatable("gui.erosionflow.fail").getString(),
                    x, y, 0xFFFC6C6C, false);
            y += 11;
            if (data.contains("Reason")) {
                for (var line : font.split(Component.translatable(
                        "jade.erosionflow.notformed_reason", data.getString("Reason")), PANEL_W - 16)) {
                    gfx.drawString(font, line, x, y, 0xFFFC9C6C, false);
                    y += 10;
                }
            }
            gfx.drawString(font, Component.translatable("gui.erosionflow.needs").getString(),
                    x, y, 0xFF8C8CA0, false);
            y += 11;
        }
        y += 2;

        // Buffer del embudo de entrada.
        gfx.drawString(font, Component.translatable("gui.erosionflow.buffer").getString(),
                x, y, 0xFFC8C8D0, false);
        boolean hasBuffer = data.contains("Buffer");
        slot(gfx, x + 100, y - 4);
        if (hasBuffer) {
            var stack = ItemStack.of(data.getCompound("Buffer"));
            gfx.renderItem(stack, x + 101, y - 3);
            gfx.renderItemDecorations(font, stack, x + 101, y - 3, "");
        }
        if (!hasBuffer) {
            gfx.drawString(font, Component.translatable("gui.erosionflow.empty").getString(),
                    x + 124, y, 0xFF8C8C90, false);
        }
        y += 17;

        // Salida de abajo (la caldera quema sin dejar nada: sin sección).
        if (!data.getBoolean("HideOut")) {
            gfx.drawString(font, Component.translatable("gui.erosionflow.outputs").getString(),
                    x, y, 0xFFC8C8D0, false);
            if (data.contains("OutItems")) {
                var list = data.getList("OutItems", net.minecraft.nbt.Tag.TAG_COMPOUND);
                for (int i = 0; i < list.size(); i++) {
                    var stack = ItemStack.of(list.getCompound(i));
                    slot(gfx, x + 100 + i * 18, y - 4);
                    gfx.renderItem(stack, x + 101 + i * 18, y - 3);
                    gfx.renderItemDecorations(font, stack, x + 101 + i * 18, y - 3, "");
                }
            } else {
                gfx.drawString(font, Component.translatable("gui.erosionflow.empty").getString(),
                        x + 124, y, 0xFF8C8C90, false);
            }
            y += 20;
        }

        // Puertos de fluido que el módulo ve.
        y = drawPorts(gfx, x, y, "FluidIn", Component.translatable("gui.erosionflow.ports_in").getString(),
                data.getBoolean("FluidInReq"));
        y = drawPorts(gfx, x, y, "FluidOut", Component.translatable("gui.erosionflow.ports_out").getString(),
                true);
    }

    /** Snapshot nuevo desde la red: la pantalla pinta cada frame, sin más. */
    public void refresh(net.minecraft.nbt.CompoundTag data) {
        menu.updateData(data);
    }

    private int drawPorts(GuiGraphics gfx, int x, int y, String key, String label, boolean required) {
        // Sin clave no hay sección (el módulo no usa ese lado); con lista
        // vacía el aviso rojo sale solo si el fluido es obligatorio.
        if (!menu.data().contains(key)) return y;
        var list = menu.data().getList(key, net.minecraft.nbt.Tag.TAG_COMPOUND);
        if (list.isEmpty() && !required) return y;
        gfx.drawString(font, label, x, y, 0xFFC8C8D0, false);
        y += 10;
        if (list.isEmpty()) {
            gfx.drawString(font, Component.translatable("gui.erosionflow.no_ports").getString(),
                    x + 6, y, 0xFFFC6C6C, false);
            return y + 11;
        }
        for (int i = 0; i < list.size(); i++) {
            var p = list.getCompound(i);
            String fluid = p.contains("Fluid")
                    ? fluidName(p.getString("Fluid"))
                    : Component.translatable("gui.erosionflow.empty").getString();
            String line = (i + 1) + ". " + fluid
                    + (p.contains("Amount") ? " " + p.getInt("Amount") + "/3000 mb" : "");
            gfx.drawString(font, line, x + 6, y, 0xFFA8B8C8, false);
            y += 10;
        }
        return y + 2;
    }

    private static String fluidName(String id) {
        // "minecraft:water" → clave fluid.<ns>.<path> traducible por el juego;
        // para el panel basta el path en limpio.
        return id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
    }

    /** Hueco dibujado a mano (rectángulo hundido). */
    private void slot(GuiGraphics gfx, int x, int y) {
        gfx.fill(x, y, x + 18, y + 18, 0xFF232328);
        gfx.renderOutline(x, y, 18, 18, 0xFF4A4A55);
    }
}
