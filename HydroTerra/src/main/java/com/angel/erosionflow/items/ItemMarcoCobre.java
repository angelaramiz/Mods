package com.angel.erosionflow.items;

import com.angel.erosionflow.cobre.MarcoCobreLogica;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.Locale;

/** Ítem del marco de cobre (H18-F5): muestra sus límites y datos de cobre. */
public class ItemMarcoCobre extends BlockItem {
    public ItemMarcoCobre(Block block, Properties props) {
        super(block, props);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.erosionflow.marco_limites",
                        MarcoCobreLogica.alturaMaxima(), MarcoCobreLogica.cargaMaxima(),
                        String.format(Locale.ROOT, "%.0f", MarcoCobreLogica.limiteTemperatura()))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.erosionflow.marco_funde",
                        String.format(Locale.ROOT, "%.0f", MarcoCobreLogica.fusionCobre()),
                        String.format(Locale.ROOT, "%.0f", MarcoCobreLogica.masaMb()))
                .withStyle(ChatFormatting.GOLD));
    }
}
