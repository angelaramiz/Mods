package com.angel.erosionflow.cobre;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * Estado de calidad del acero producido por el convertidor Bessemer
 * (H12-F2): en su punto, frágil por soplado corto o degradado por soplado
 * excesivo. Se guarda como NBT en el ítem de acero resultante y viaja por
 * canal, molde y cucharón.
 */
public final class EstadoAcero {
    private EstadoAcero() {}

    public static final String TAG = "efAceroEstado";
    public static final String EN_SU_PUNTO = "en_su_punto";
    public static final String FRAGIL = "fragil";
    public static final String DEGRADADO = "degradado";
    public static final String NINGUNO = "";

    public static boolean esEstadoValido(String estado) {
        return EN_SU_PUNTO.equals(estado) || FRAGIL.equals(estado) || DEGRADADO.equals(estado);
    }

    public static void aplicar(ItemStack stack, String estado) {
        if (stack == null || stack.isEmpty() || estado == null || estado.isEmpty()) return;
        stack.getOrCreateTag().putString(TAG, estado);
    }

    public static String leer(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return NINGUNO;
        return stack.getTag().getString(TAG);
    }

    public static boolean esAcero(String materialId) {
        return "steel".equals(materialId);
    }

    public static String claveTraduccion(String estado) {
        if (estado == null || estado.isEmpty()) return "tooltip.erosionflow.acero_sin_estado";
        return switch (estado) {
            case FRAGIL -> "tooltip.erosionflow.acero_fragil";
            case DEGRADADO -> "tooltip.erosionflow.acero_degradado";
            case EN_SU_PUNTO -> "tooltip.erosionflow.acero_en_su_punto";
            default -> "tooltip.erosionflow.acero_sin_estado";
        };
    }
}
