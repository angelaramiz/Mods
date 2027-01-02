package com.angel.erosionflow.items;

import com.angel.erosionflow.temperatura.MetalPepitas;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Cucharón de colada (H3-F11 + H3-F15/F18): transporta metal fundido en una
 * cuenta entera de pepitas (hasta 81 = 1,296 mB), con material, temperatura
 * y estado del acero. El NBT nuevo guarda {@code Pepitas}; una pila antigua
 * con {@code Mb} se migra redondeando a pepita entera con aviso en el log.
 */
public class CucharonColada extends Item {
    public static final String TAG_MATERIAL = "Material";
    public static final String TAG_PEPITAS = "Pepitas";
    /** Clave legada en mB (solo lectura para migración). */
    public static final String TAG_MB = "Mb";
    public static final String TAG_TEMP = "TempC";
    public static final String TAG_ESTADO = "EstadoAcero";
    public static final int PEPITAS_CAPACIDAD = MetalPepitas.PEPITAS_CUCHARON;
    public static final double CAPACIDAD_MB = MetalPepitas.MB_BLOQUE;

    public CucharonColada(Properties props) {
        super(props);
    }

    public static boolean lleno(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof CucharonColada
                && pepitas(stack) > 0 && !material(stack).isEmpty();
    }

    public static String material(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return "";
        return stack.getTag().getString(TAG_MATERIAL);
    }

    /** Cuenta entera de pepitas (0..81); migra {@code Mb} antiguo si hace falta. */
    public static int pepitas(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return 0;
        CompoundTag tag = stack.getTag();
        if (tag.contains(TAG_PEPITAS)) {
            return Math.max(0, Math.min(PEPITAS_CAPACIDAD, tag.getInt(TAG_PEPITAS)));
        }
        if (tag.contains(TAG_MB)) {
            return Math.max(0, Math.min(PEPITAS_CAPACIDAD,
                    MetalPepitas.pepitasDesdeMb(tag.getDouble(TAG_MB), "cucharón")));
        }
        return 0;
    }

    public static double masaMb(ItemStack stack) {
        return MetalPepitas.mb(pepitas(stack));
    }

    public static double temperaturaC(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return 20.0;
        return stack.getTag().getDouble(TAG_TEMP);
    }

    public static String estadoAcero(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return "";
        return stack.getTag().getString(TAG_ESTADO);
    }

    /** Compatibilidad: recibe mB y los convierte a pepitas enteras. */
    public static void setContenido(ItemStack stack, String material, double mb, double tempC, String estado) {
        setContenidoPepitas(stack, material, MetalPepitas.pepitasDesdeMb(mb, "cucharón"), tempC, estado);
    }

    public static void setContenidoPepitas(ItemStack stack, String material, int pepitas,
                                           double tempC, String estado) {
        if (stack == null || stack.isEmpty()) return;
        if (material == null || material.isEmpty() || pepitas <= 0) {
            vaciar(stack);
            return;
        }
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString(TAG_MATERIAL, material);
        tag.putInt(TAG_PEPITAS, Math.min(PEPITAS_CAPACIDAD, pepitas));
        tag.remove(TAG_MB);
        tag.putDouble(TAG_TEMP, Double.isFinite(tempC) ? tempC : 20.0);
        if (estado != null && !estado.isEmpty()) tag.putString(TAG_ESTADO, estado);
        else tag.remove(TAG_ESTADO);
    }

    public static void vaciar(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return;
        CompoundTag tag = stack.getTag();
        tag.remove(TAG_MATERIAL);
        tag.remove(TAG_PEPITAS);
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
