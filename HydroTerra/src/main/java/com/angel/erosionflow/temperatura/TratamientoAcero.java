package com.angel.erosionflow.temperatura;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * Temple y revenido del acero (H3-F8):
 * - calentar a 800–900 °C y enfriar rápido en agua -> TEMPLADO (+daño, más frágil)
 * - recalentar TEMPLADO a 200–400 °C -> REVENIDO (+daño moderado, equilibrado)
 * - recalentar demasiado (>900 °C) elimina el tratamiento.
 */
public final class TratamientoAcero {
    private TratamientoAcero() {}

    public static final String TAG = "efTratamiento";
    public static final double TEMPLE_MIN = 800.0;
    public static final double TEMPLE_MAX = 900.0;
    public static final double REVENIDO_MIN = 200.0;
    public static final double REVENIDO_MAX = 400.0;
    public static final double SOBRECALENTAR = 900.0;

    public enum Tratamiento {
        NINGUNO("ninguno", 0.0, 1.0),
        TEMPLADO("templado", 2.0, 0.8),
        REVENIDO("revenido", 1.0, 1.2);

        private final String id;
        private final double danioExtra;
        private final double durabilidad;

        Tratamiento(String id, double danioExtra, double durabilidad) {
            this.id = id;
            this.danioExtra = danioExtra;
            this.durabilidad = durabilidad;
        }

        public String id() { return id; }
        public double danioExtra() { return danioExtra; }
        public double multiplicadorDurabilidad() { return durabilidad; }
        public String translationKey() { return "tratamiento.erosionflow." + id; }

        public static Tratamiento porId(String s) {
            if (s == null) return NINGUNO;
            for (Tratamiento t : values()) if (t.id.equalsIgnoreCase(s)) return t;
            return NINGUNO;
        }
    }

    public static boolean esAcero(String materialId) {
        return "steel".equals(materialId);
    }

    public static Tratamiento leer(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return Tratamiento.NINGUNO;
        return Tratamiento.porId(stack.getTag().getString(TAG));
    }

    public static void escribir(ItemStack stack, Tratamiento t) {
        if (stack == null || stack.isEmpty()) return;
        if (t == null || t == Tratamiento.NINGUNO) {
            if (stack.hasTag()) {
                stack.getTag().remove(TAG);
                if (stack.getTag().isEmpty()) stack.setTag(null);
            }
            return;
        }
        stack.getOrCreateTag().putString(TAG, t.id());
    }

    /** Temple en agua: solo acero dentro de 800–900 °C; fuera de rango queda sin tratamiento. */
    public static Tratamiento templar(String materialId, double tempC, Tratamiento actual) {
        if (!esAcero(materialId)) return actual;
        if (Double.isFinite(tempC) && tempC >= TEMPLE_MIN && tempC <= TEMPLE_MAX) {
            return Tratamiento.TEMPLADO;
        }
        return Tratamiento.NINGUNO;
    }

    /**
     * Recalentamiento: TEMPLADO en 200–400 °C (subiendo) -> REVENIDO;
     * superar 900 °C calentando elimina cualquier tratamiento.
     */
    public static Tratamiento recalentar(String materialId, double tempAntes, double tempAhora,
                                         Tratamiento actual) {
        if (!esAcero(materialId) || actual == null || actual == Tratamiento.NINGUNO) {
            return actual == null ? Tratamiento.NINGUNO : actual;
        }
        boolean subiendo = tempAhora > tempAntes;
        if (subiendo && tempAhora > SOBRECALENTAR) return Tratamiento.NINGUNO;
        if (actual == Tratamiento.TEMPLADO && subiendo
                && tempAhora >= REVENIDO_MIN && tempAhora <= REVENIDO_MAX) {
            return Tratamiento.REVENIDO;
        }
        return actual;
    }

    public static double danioExtra(Tratamiento t) {
        return t == null ? 0.0 : t.danioExtra();
    }

    public static double multiplicadorDurabilidad(Tratamiento t) {
        return t == null ? 1.0 : t.multiplicadorDurabilidad();
    }
}
