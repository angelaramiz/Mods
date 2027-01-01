package com.angel.erosionflow.cobre;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * Filo de las herramientas de cobre (y bronce) en H18-F2. Se gasta solo con
 * uso real (cada bloque roto con la herramienta resta filo); el paso del
 * tiempo no lo cambia. Afilar en la piedra de afilar devuelve hasta 40 puntos
 * de filo sin pasar de 100 y sin reparar la durabilidad de la herramienta.
 */
public final class FiloHerramienta {
    private FiloHerramienta() {}

    public static final String TAG = "efFilo";
    public static final int FILO_MAX = 100;
    public static final int DESGASTE_POR_USO = 4;
    public static final int AFILADO = 40;

    public static int normalizar(int filo) {
        return Math.max(0, Math.min(FILO_MAX, filo));
    }

    public static int leer(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag() || !stack.getTag().contains(TAG)) {
            return FILO_MAX;
        }
        return normalizar(stack.getTag().getInt(TAG));
    }

    /** Guarda el filo; al máximo se borra la clave para que las herramientas se apilen. */
    public static void escribir(ItemStack stack, int filo) {
        if (stack == null || stack.isEmpty()) return;
        int f = normalizar(filo);
        if (f >= FILO_MAX) {
            if (stack.hasTag()) {
                stack.getTag().remove(TAG);
                if (stack.getTag().isEmpty()) stack.setTag(null);
            }
            return;
        }
        stack.getOrCreateTag().putInt(TAG, f);
    }

    /** Gasta filo por un uso real; devuelve el filo resultante. */
    public static int usar(int filoActual) {
        return Math.max(0, normalizar(filoActual) - DESGASTE_POR_USO);
    }

    public static int usar(ItemStack stack) {
        int nuevo = usar(leer(stack));
        escribir(stack, nuevo);
        return nuevo;
    }

    public static boolean puedeAfilar(int filoActual) {
        return normalizar(filoActual) < FILO_MAX;
    }

    /** Afilar devuelve hasta 40 puntos de filo, sin pasar del máximo. */
    public static int afilar(int filoActual) {
        return Math.min(FILO_MAX, normalizar(filoActual) + AFILADO);
    }

    /** Multiplicador de velocidad de minado según el filo (desafilada mina más lento). */
    public static float multiplicadorVelocidad(int filo) {
        int f = normalizar(filo);
        if (f >= 75) return 1.0f;
        if (f >= 40) return 0.8f;
        if (f > 0) return 0.6f;
        return 0.5f;
    }

    public static float multiplicadorVelocidad(ItemStack stack) {
        return multiplicadorVelocidad(leer(stack));
    }

    /** Ids propios de herramientas que se desafilan y afilan (cobre y bronce). */
    public static boolean esHerramientaAfilable(String itemId) {
        if (itemId == null) return false;
        String p = itemId;
        int sep = p.indexOf(':');
        if (sep >= 0) p = p.substring(sep + 1);
        for (String metal : new String[]{"copper_", "bronze_"}) {
            if (!p.startsWith(metal)) continue;
            String t = p.substring(metal.length());
            for (AtributosHerramientas.Tipo tipo : AtributosHerramientas.Tipo.values()) {
                if (tipo.sufijo().equals(t)) return true;
            }
        }
        return false;
    }

    public static String porcentaje(int filo) {
        return normalizar(filo) + "%";
    }
}
