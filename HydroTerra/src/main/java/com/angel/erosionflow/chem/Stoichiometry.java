package com.angel.erosionflow.chem;

import java.util.Map;

/**
 * Estequiometría pura (sin Minecraft): masas molares y probabilidad de
 * subproducto. Sirve para derivar la {@code chance} de un subproducto a
 * partir de las moles reales de la reacción, en vez de números a mano.
 *
 * <p>Convención GTCEu: {@code chance} es un entero sobre {@code maxChance}
 * (ChanceLogic). Aquí el subproducto por mol de producto principal se
 * traduce a esa escala y se acota a [0, maxChance].</p>
 */
public final class Stoichiometry {
    private Stoichiometry() {}

    /** Escala de chance estilo ChanceLogic GTCEu. */
    public static final int MAX_CHANCE = 10000;

    /** Masas atómicas (g/mol) de los elementos que usan las recetas del mod. */
    static final Map<String, Double> ATOMIC_MASS = Map.ofEntries(
            Map.entry("H", 1.008), Map.entry("C", 12.011), Map.entry("N", 14.007),
            Map.entry("O", 15.999), Map.entry("F", 18.998), Map.entry("Na", 22.990),
            Map.entry("Mg", 24.305), Map.entry("Al", 26.982), Map.entry("Si", 28.085),
            Map.entry("S", 32.06), Map.entry("Cl", 35.45), Map.entry("Ca", 40.078),
            Map.entry("Fe", 55.845), Map.entry("Cu", 63.546));

    /** Masa molar (g/mol) de una fórmula {@code {elemento: cantidad}}. */
    public static double molarMass(Map<String, Integer> atoms) {
        if (atoms.isEmpty()) throw new IllegalArgumentException("fórmula vacía");
        double total = 0;
        for (Map.Entry<String, Integer> e : atoms.entrySet()) {
            Double mass = ATOMIC_MASS.get(e.getKey());
            if (mass == null) throw new IllegalArgumentException("elemento desconocido: " + e.getKey());
            if (e.getValue() <= 0) throw new IllegalArgumentException("cantidad no positiva: " + e.getKey());
            total += mass * e.getValue();
        }
        return total;
    }

    /**
     * Chance del subproducto: moles de subproducto por mol de producto
     * principal, escalado a {@code maxChance} y acotado a [0, maxChance].
     */
    public static int chanceForByproduct(double molesMain, double molesByproduct, int maxChance) {
        if (molesMain <= 0) throw new IllegalArgumentException("molesMain debe ser > 0");
        if (molesByproduct < 0) throw new IllegalArgumentException("molesByproduct no puede ser negativo");
        if (maxChance <= 0) throw new IllegalArgumentException("maxChance debe ser > 0");
        double ratio = molesByproduct / molesMain;
        long scaled = Math.round(ratio * maxChance);
        return (int) Math.min(maxChance, Math.max(0, scaled));
    }

    /**
     * Tirada pura de subproducto: {@code rollValue} es un entero uniforme en
     * [0, maxChance); acierta si cae por debajo de {@code chance}. Sin Random
     * para poder testearlo sin Minecraft (el caller saca el roll de
     * {@code level.random}).
     */
    public static boolean roll(int chance, int maxChance, int rollValue) {
        if (chance < 0 || chance > maxChance) throw new IllegalArgumentException("chance fuera de rango");
        if (rollValue < 0 || rollValue >= maxChance) throw new IllegalArgumentException("roll fuera de rango");
        return rollValue < chance;
    }
}
