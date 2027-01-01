package com.angel.erosionflow.items;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Martillo, tenazas o guantes (H3-F8). */
public class ItemTermico extends Item {
    public enum Tipo { MARTILLO, TENAZAS, GUANTES }
    private final Tipo tipo;

    public ItemTermico(Properties props, Tipo tipo) {
        super(props);
        this.tipo = tipo;
    }

    public Tipo tipo() { return tipo; }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        String clave = switch (tipo) {
            case MARTILLO -> "tooltip.erosionflow.martillo";
            case TENAZAS -> "tooltip.erosionflow.tenazas";
            case GUANTES -> "tooltip.erosionflow.guantes";
        };
        tooltip.add(Component.translatable(clave));
    }
}
