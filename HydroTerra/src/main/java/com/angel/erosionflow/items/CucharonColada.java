package com.angel.erosionflow.items;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Cucharón de colada mínimo de ErosionFlow (H3-F11/H12-F2): transporta metal
 * fundido con su material, cantidad (mB), temperatura y estado del acero.
 * Sirve para cargar canales, moldes y la boca del convertidor Bessemer, y
 * para recoger metal de un canal. Sustituto mínimo hasta que exista el
 * cucharón definitivo de la cadena de H12/H9.
 */
public class CucharonColada extends Item {
    public static final String TAG_MATERIAL = "Material";
    public static final String TAG_MB = "Mb";
    public static final String TAG_TEMP = "TempC";
    public static final String TAG_ESTADO = "EstadoAcero";
    public static final double CAPACIDAD_MB = 1000.0;

    public CucharonColada(Properties props) {
        super(props);
    }

    public static boolean lleno(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof CucharonColada
                && masaMb(stack) > 1e-9 && !material(stack).isEmpty();
    }

    public static String material(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return "";
        return stack.getTag().getString(TAG_MATERIAL);
    }

    public static double masaMb(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return 0;
        return Math.max(0, stack.getTag().getDouble(TAG_MB));
    }

    public static double temperaturaC(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return 20.0;
        return stack.getTag().getDouble(TAG_TEMP);
    }

    public static String estadoAcero(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return "";
        return stack.getTag().getString(TAG_ESTADO);
    }

    public static void setContenido(ItemStack stack, String material, double mb, double tempC, String estado) {
        if (stack == null || stack.isEmpty()) return;
        if (material == null || material.isEmpty() || mb <= 1e-9) {
            vaciar(stack);
            return;
        }
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString(TAG_MATERIAL, material);
        tag.putDouble(TAG_MB, mb);
        tag.putDouble(TAG_TEMP, Double.isFinite(tempC) ? tempC : 20.0);
        if (estado != null && !estado.isEmpty()) tag.putString(TAG_ESTADO, estado);
        else tag.remove(TAG_ESTADO);
    }

    public static void vaciar(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return;
        CompoundTag tag = stack.getTag();
        tag.remove(TAG_MATERIAL);
        tag.remove(TAG_MB);
        tag.remove(TAG_TEMP);
        tag.remove(TAG_ESTADO);
        if (tag.isEmpty()) stack.setTag(null);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        if (!lleno(stack)) {
            tooltip.add(Component.translatable("tooltip.erosionflow.cucharon_vacio")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        String mat = material(stack);
        tooltip.add(Component.translatable("tooltip.erosionflow.cucharon",
                        Component.translatable("fluid.erosionflow.molten_" + mat),
                        Math.round(masaMb(stack)),
                        com.angel.erosionflow.temperatura.ModeloTemperatura.formatearCelsius(temperaturaC(stack)))
                .withStyle(ChatFormatting.GOLD));
        var matMetal = com.angel.erosionflow.materiales.Materiales.tablaActiva().porId(mat).orElse(null);
        tooltip.add(com.angel.erosionflow.temperatura.FormatoTemperatura.lineaFundida(
                temperaturaC(stack), matMetal));
        String estado = estadoAcero(stack);
        if (!estado.isEmpty()) {
            tooltip.add(Component.translatable(com.angel.erosionflow.cobre.EstadoAcero.claveTraduccion(estado))
                    .withStyle(ChatFormatting.YELLOW));
        }
    }
}
