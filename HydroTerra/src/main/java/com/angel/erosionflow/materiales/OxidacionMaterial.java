package com.angel.erosionflow.materiales;

import java.util.Locale;

/**
 * H3-F20: parámetros de oxidación en caliente de un material.
 *
 * <p>Se cargan del bloque opcional {@code oxidacion} del JSON de cada
 * material con tres claves: {@code umbralC} (temperatura mínima en °C para
 * que empiece a formarse óxido), {@code velocidad} (coeficiente de la ley
 * parabólica en fracción²/s, ya escalado por la temperatura) y {@code color}
 * (color de la costra de óxido, {@code #RRGGBB}). Un material sin bloque
 * {@code oxidacion} usa {@link #NINGUNA} y nunca se oxida.</p>
 */
public record OxidacionMaterial(double umbralC, double velocidad, int color) {

    /** Sin oxidación (no metales, refractarios, etc.). */
    public static final OxidacionMaterial NINGUNA = new OxidacionMaterial(0.0, 0.0, 0x000000);

    public OxidacionMaterial {
        color &= 0xFFFFFF;
    }

    /** {@code true} si el material tiene una tabla de oxidación declarada. */
    public boolean configurada() {
        return umbralC > 0.0 || velocidad > 0.0 || color != 0;
    }

    /** {@code true} si puede oxidarse (velocidad estrictamente positiva). */
    public boolean puedeOxidar() {
        return Double.isFinite(velocidad) && velocidad > 0.0
                && Double.isFinite(umbralC) && umbralC > 0.0;
    }

    /** Factor de velocidad relativo a la temperatura: 0 bajo el umbral. */
    public double factorTemperatura(double tempC) {
        if (!puedeOxidar() || !Double.isFinite(tempC) || tempC <= umbralC) return 0.0;
        return (tempC - umbralC) / 300.0;
    }

    /** Color legible {@code #RRGGBB}. */
    public String colorHex() {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }
}
