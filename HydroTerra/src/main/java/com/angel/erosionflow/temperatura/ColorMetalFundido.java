package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.Material;

import java.util.Map;

/**
 * H3-F14 «Brillo del metal fundido»: color puro del metal líquido. Usa la
 * MISMA escala continua de H3-F12 ({@link EscalaBrilloTermico}) a la
 * temperatura actual del bloque fundido, con una mezcla pequeña del tinte
 * base del metal (cobre rosado/verdoso, oro amarillo, etc.) que se desvanece
 * al acercarse a la solidificación para que el bloque sólido resultante
 * arranque exactamente con el mismo color (transición continua).
 */
public final class ColorMetalFundido {

    private ColorMetalFundido() {}

    /** Fracción máxima de tinte base a la temperatura inicial (recarga 150 °C). */
    public static final double MEZCLA_BASE_MAX = 0.28;
    /** El tinte base se mezcla rápido en los primeros 40 °C por encima del solidus
     * (blanco-amarillo visible ya a 1,550 °C) y es 0 exactamente en el solidus. */
    public static final double RECARGA_REFERENCIA = 40.0;

    private static final Map<String, Integer> BASE = Map.ofEntries(
            Map.entry("copper", 0xFFB496),     // rosado cobrizo cálido
            Map.entry("tin", 0xDCE8F0),
            Map.entry("lead", 0xAABACE),
            Map.entry("zinc", 0xC8DCE6),
            Map.entry("silver", 0xECF0F5),
            Map.entry("gold", 0xFFDF62),       // amarillo oro
            Map.entry("iron", 0xFFD070),       // blanco-amarillo cálido
            Map.entry("aluminum", 0xD6E2EA),
            Map.entry("bronze", 0xFFB878),
            Map.entry("brass", 0xFFDC78),
            Map.entry("steel", 0xC4D8EE),      // acero azulado
            Map.entry("pig_iron", 0xFFC89A)
    );

    /** Tinte base RGB 0xRRGGBB de cada metal (para fluidos, cucharón y canales). */
    public static int tinteBase(String materialId) {
        if (materialId == null) return 0xFFFFFF;
        Integer c = BASE.get(materialId);
        return c == null ? 0xD0D0D0 : c;
    }

    /**
     * Fracción de color base: 0 en/bajo el solidus (idéntico al sólido) y
     * sube linealmente hasta {@link #MEZCLA_BASE_MAX} en 150 °C por encima.
     */
    public static double fraccionBase(double tempC, Material material) {
        if (!Double.isFinite(tempC)) return 0.0;
        double solidus = material != null ? material.fusionC() : 500.0;
        double f = (tempC - solidus) / RECARGA_REFERENCIA;
        if (f <= 0) return 0.0;
        if (f >= 1) return MEZCLA_BASE_MAX;
        return MEZCLA_BASE_MAX * f;
    }

    /** Muestra RGBA del metal fundido a la temperatura dada. */
    public static EscalaBrilloTermico.Muestra muestraFundida(double tempC, Material material, String materialId) {
        EscalaBrilloTermico.Muestra inc = EscalaBrilloTermico.muestra(tempC, material);
        if (inc.alfa() <= 0) return inc;
        double f = fraccionBase(tempC, material);
        if (f <= 0) return inc;
        int base = tinteBase(materialId);
        int br = (base >> 16) & 0xFF, bg = (base >> 8) & 0xFF, bb = base & 0xFF;
        double r = inc.r() * (1.0 - f) + br * f;
        double g = inc.g() * (1.0 - f) + bg * f;
        double b = inc.b() * (1.0 - f) + bb * f;
        // El metal líquido debe verse tan o más brillante que el sólido a la misma
        // temperatura: si el tinte base baja la luminancia, se sube el brillo de forma
        // uniforme (saturando antes el canal dominante) para conservar el matiz.
        double lumInc = 0.2126 * inc.r() + 0.7152 * inc.g() + 0.0722 * inc.b();
        double objetivo = Math.min(255.0, lumInc + 0.75);
        for (int it = 0; it < 4; it++) {
            double cur = 0.2126 * r + 0.7152 * g + 0.0722 * b;
            double d = objetivo - cur;
            if (d <= 0.05) break;
            r = Math.min(255.0, r + d * 1.08);
            g = Math.min(255.0, g + d * 1.08);
            b = Math.min(255.0, b + d * 1.08);
        }
        return new EscalaBrilloTermico.Muestra(
                Math.min(255, (int) Math.round(r)),
                Math.min(255, (int) Math.round(g)),
                Math.min(255, (int) Math.round(b)), inc.alfa());
    }

    /** ARGB empaquetado para render (alfa de la escala H3-F12). */
    public static int argb(double tempC, Material material, String materialId) {
        return muestraFundida(tempC, material, materialId).argb();
    }

    /** RGB opaco 0xRRGGBB para tintes de bloque/ítem. */
    public static int rgb(double tempC, Material material, String materialId) {
        return muestraFundida(tempC, material, materialId).rgb();
    }

    /** Color de alma del cucharón: solo RGB; si está vacío devuelve el interior oscuro. */
    public static int rgbCucharon(boolean lleno, String materialId, double tempC) {
        if (!lleno) return 0x2A2622;
        Material mat = com.angel.erosionflow.materiales.Materiales.tablaActiva()
                .porId(materialId).orElse(null);
        return rgb(tempC, mat, materialId);
    }
}
