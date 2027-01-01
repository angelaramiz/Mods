package com.angel.erosionflow.items;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Máscara antigás sencilla (H6-F4): se equipa en la ranura de la cabeza
 * (casco) y protege del daño por respirar aire muy contaminado. No protege
 * del calor ni del resto de fuentes de daño.
 */
public class ItemMascara extends ArmorItem {
    public ItemMascara(Properties props) {
        super(ArmorMaterials.LEATHER, ArmorItem.Type.HELMET, props);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.erosionflow.mask").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.erosionflow.mask_hint").withStyle(ChatFormatting.GRAY));
    }
}
