package com.angel.erosionflow.items;

import com.angel.erosionflow.temperatura.RadiacionTermica;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Prenda de protección térmica (H3-F9): se equipa/retira con clic derecho sin usar ranuras de armadura. */
public class ItemPrendaTermica extends Item {
    public static final String TAG_PRENDA = "efPrenda";
    private final RadiacionTermica.Prenda prenda;

    public ItemPrendaTermica(Properties props, RadiacionTermica.Prenda prenda) {
        super(props);
        this.prenda = prenda;
    }

    public RadiacionTermica.Prenda prenda() { return prenda; }

    public static RadiacionTermica.Prenda prendaEquipada(Player player) {
        String id = player.getPersistentData().getString(TAG_PRENDA);
        return RadiacionTermica.Prenda.porItem(id);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            String actual = sp.getPersistentData().getString(TAG_PRENDA);
            String id = prenda.itemId();
            if (id.equals(actual)) {
                sp.getPersistentData().remove(TAG_PRENDA);
                sp.displayClientMessage(Component.literal("Prenda retirada: " + stack.getHoverName().getString()), false);
            } else {
                sp.getPersistentData().putString(TAG_PRENDA, id);
                sp.displayClientMessage(Component.literal("Prenda equipada: " + stack.getHoverName().getString()
                        + " (-" + Math.round(prenda.reduccion() * 100) + "% daño radiante)"), false);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Protección radiante: -" + Math.round(prenda.reduccion() * 100) + "%")
                .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("Clic derecho para equipar/retirar").withStyle(ChatFormatting.GRAY));
    }
}
