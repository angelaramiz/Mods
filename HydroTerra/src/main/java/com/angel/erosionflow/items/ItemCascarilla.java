package com.angel.erosionflow.items;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * H3-F20: cascarilla u óxido recuperable al limpiar metal oxidado.
 * Cada unidad representa 1 mB del metal consumido (contabilidad exacta de
 * masa); la cascarilla de hierro se puede volver a fundir como carga de
 * mineral de alta ley.
 */
public class ItemCascarilla extends Item {
    private final String etiqueta;

    public ItemCascarilla(Properties props, String etiqueta) {
        super(props);
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.erosionflow.cascarilla", etiqueta)
                .withStyle(ChatFormatting.GRAY));
    }
}
