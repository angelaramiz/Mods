package com.angel.erosionflow.items;

import com.angel.erosionflow.registry.EFItems;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Gota de metal fundido (H3-F6/F7): conserva material y milibares cuando un
 * lingote o lámina se funde en lava y no cabe como bloque de fluido. Se
 * vierte en el crisol en H3-F7 sin perder ni duplicar metal.
 */
public class ItemGotaFundida extends Item {
    public static final String TAG_MATERIAL = "MaterialId";
    public static final String TAG_MASA = "MasaMb";

    public ItemGotaFundida(Properties props) {
        super(props);
    }

    public static ItemStack crear(String materialId, double masaMb) {
        ItemStack s = new ItemStack(EFItems.MOLTEN_DROP.get());
        CompoundTag tag = s.getOrCreateTag();
        tag.putString(TAG_MATERIAL, materialId == null ? "" : materialId);
        tag.putDouble(TAG_MASA, Math.max(1.0, masaMb));
        return s;
    }

    public static String material(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof ItemGotaFundida)) return "";
        return stack.hasTag() ? stack.getTag().getString(TAG_MATERIAL) : "";
    }

    public static double masaMb(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof ItemGotaFundida)) return 0;
        return stack.hasTag() ? stack.getTag().getDouble(TAG_MASA) : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip,
                                TooltipFlag flag) {
        String mat = material(stack);
        if (!mat.isEmpty()) {
            tooltip.add(Component.literal(mat + " · "
                    + com.angel.erosionflow.temperatura.ModeloTemperatura.formatearCelsius(masaMb(stack))
                    + " mB").withStyle(ChatFormatting.GOLD));
        }
    }
}
