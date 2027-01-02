package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.Material;

import java.util.Map;

/**
 * H3-F14 «Brillo del metal fundido»: color del metal líquido tal como se ve
 * en pantalla al multiplicarse por la textura casi blanca molten_*_still/flow.
 *
 * <p>Usa la MISMA escala continua de H3-F12 ({@link EscalaBrilloTermico}) a la
 * temperatura actual del bloque fundido, con una mezcla pequeña del tinte base
 * del metal (cobre rosado, oro amarillo, etc.). El sólido H3-F12 se dibuja con
 * una capa emisiva de alfa 232/255 sobre su textura base, de modo que su
 * luminancia en pantalla es ~0.955 de la escala pura. Por eso el tinte líquido
 * parte en el solidus de ese mismo valor efectivo (0.955 × escala) y sube de
 * forma suave hasta superar la escala pura unos 1.4 puntos de luminancia a
 * pleno brillo (≈50 °C sobre el solidus). Así:
 * <ul>
 *   <li>al solidificar no hay salto brusco de brillo (mismo nivel en pantalla),</li>
 *   <li>el fundido a ~1,600 °C es amarillo-blanco y claramente más brillante
 *       que el sólido a 1,537 °C de día y de noche.</li>
 * </ul>
 */
public final class ColorMetalFundido {

    private ColorMetalFundido() {}

    /** Fracción máxima de tinte base a la temperatura inicial (recarga 150 °C). */
    public static final double MEZCLA_BASE_MAX = 0.28;
    /** El tinte base se mezcla rápido en los primeros 40 °C por encima del solidus. */
    public static final double RECARGA_REFERENCIA = 40.0;
    /** Luminancia media de la base metálica bajo la capa térmica H3-F12 (día/noche). */
    public static final double BASE_SOLIDUS_NEUTRAL = 118.0;
    /** Rango sobre el solidus (°C) en el que el líquido alcanza su brillo pleno. */
    public static final double RANGO_BRILLO_LIQUIDO = 50.0;
    /** Luminancia extra sobre la escala sólida a pleno brillo (0-255). */
    public static final double BRILLO_EXTRA_MAX = 1.4;
    /**
     * Ganancia aditiva máxima (alfa 0-255) aplicada por {@code RenderMetalFundido}
     * en una segunda pasada aditiva para sobrepasar el blanco del sólido cuando
     * la base está muy iluminada (día). Es 0 en el solidus (continuidad).
     */
    public static final int ALFA_ADITIVO_MAX = 14;
    /** El azul de la pasada aditiva se atenúa para conservar el matiz amarillo-blanco. */
    public static final double ATENUACION_AZUL_ADITIVO = 0.35;

    private static double luminancia(double r, double g, double b) {
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static int canal(double v) {
        return (int) Math.max(0, Math.min(255, Math.round(v)));
    }

    /** Rampa suave 0..1 del brillo líquido sobre el solidus (0 en/bajo el solidus). */
    public static double rampaBrilloLiquido(double tempC, Material material) {
        if (!Double.isFinite(tempC)) return 0.0;
        double fusion = material != null ? material.fusionC() : 500.0;
        double x = (tempC - fusion) / RANGO_BRILLO_LIQUIDO;
        if (x <= 0.0) return 0.0;
        if (x >= 1.0) return 1.0;
        return x * x * (3.0 - 2.0 * x);
    }

    /** Alfa 0..{@link #ALFA_ADITIVO_MAX} de la pasada aditiva del render de bloques. */
    public static int alfaAditivo(double tempC, Material material) {
        return (int) Math.round(ALFA_ADITIVO_MAX * rampaBrilloLiquido(tempC, material));
    }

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
        if (inc.alfa() <= 0 || !Double.isFinite(tempC)) return inc;
        double fusion = material != null ? material.fusionC() : 500.0;
        double delta = tempC - fusion;
        double f = fraccionBase(tempC, material);
        int base = tinteBase(materialId);
        double br = (base >> 16) & 0xFF, bg = (base >> 8) & 0xFF, bb = base & 0xFF;
        double r = inc.r() * (1.0 - f) + br * f;
        double g = inc.g() * (1.0 - f) + bg * f;
        double b = inc.b() * (1.0 - f) + bb * f;

        // Luminancia objetivo en pantalla: en el solidus (delta<=0) coincide con
        // el sólido efectivo (capa H3-F12 de alfa/255 sobre la base metálica);
        // sube suavemente en 50 °C hasta escala + 1.4, siempre acotada a 255.
        double lumInc = luminancia(inc.r(), inc.g(), inc.b());
        double alfaSolido = inc.alfa() / 255.0;
        double lumSolidus = alfaSolido * lumInc + (1.0 - alfaSolido) * BASE_SOLIDUS_NEUTRAL;
        double lumPleno = Math.min(255.0, lumInc + BRILLO_EXTRA_MAX);
        double rampa = rampaBrilloLiquido(tempC, material);
        double objetivo = lumSolidus + (lumPleno - lumSolidus) * rampa;

        double actual = luminancia(r, g, b);
        if (actual > objetivo && actual > 0.0) {
            // Bajar brillo sin cambiar el matiz (zona cercana al solidus).
            double k = objetivo / actual;
            r *= k;
            g *= k;
            b *= k;
        } else if (actual < objetivo) {
            // Subir brillo: sumar de forma uniforme a los canales con margen y,
            // cuando R/G saturan, completar por el canal restante. Conserva el
            // matiz cálido (amarillo-blanco) sin pasar de 255 por canal.
            double deficit = objetivo - actual;
            for (int it = 0; it < 6 && deficit > 0.01; it++) {
                double peso = 0.0;
                if (r < 255.0) peso += 0.2126;
                if (g < 255.0) peso += 0.7152;
                if (b < 255.0) peso += 0.0722;
                if (peso <= 0.0) break;
                double add = deficit / peso;
                if (r < 255.0) r += Math.min(add, 255.0 - r);
                if (g < 255.0) g += Math.min(add, 255.0 - g);
                if (b < 255.0) b += Math.min(add, 255.0 - b);
                deficit = objetivo - luminancia(r, g, b);
            }
        }
        return new EscalaBrilloTermico.Muestra(canal(r), canal(g), canal(b), inc.alfa());
    }

    /**
     * ARGB empaquetado para render (alfa de la escala H3-F12). Ronda 1 del
     * fix: versión sin asignaciones (no crea objetos {@code Muestra}) para el
     * camino de render por frame.
     */
    public static int argb(double tempC, Material material, String materialId) {
        int inc = EscalaBrilloTermico.argb(tempC, material);
        int alfa = (inc >>> 24) & 0xFF;
        if (alfa <= 0 || !Double.isFinite(tempC)) return inc;
        double f = fraccionBase(tempC, material);
        int base = tinteBase(materialId);
        double br = (base >> 16) & 0xFF, bg = (base >> 8) & 0xFF, bb = base & 0xFF;
        double r = ((inc >> 16) & 0xFF) * (1.0 - f) + br * f;
        double g = ((inc >> 8) & 0xFF) * (1.0 - f) + bg * f;
        double b = (inc & 0xFF) * (1.0 - f) + bb * f;

        double lumInc = luminancia((inc >> 16) & 0xFF, (inc >> 8) & 0xFF, inc & 0xFF);
        double alfaSolido = alfa / 255.0;
        double lumSolidus = alfaSolido * lumInc + (1.0 - alfaSolido) * BASE_SOLIDUS_NEUTRAL;
        double lumPleno = Math.min(255.0, lumInc + BRILLO_EXTRA_MAX);
        double rampa = rampaBrilloLiquido(tempC, material);
        double objetivo = lumSolidus + (lumPleno - lumSolidus) * rampa;

        double actual = luminancia(r, g, b);
        if (actual > objetivo && actual > 0.0) {
            double k = objetivo / actual;
            r *= k;
            g *= k;
            b *= k;
        } else if (actual < objetivo) {
            double deficit = objetivo - actual;
            for (int it = 0; it < 6 && deficit > 0.01; it++) {
                double peso = 0.0;
                if (r < 255.0) peso += 0.2126;
                if (g < 255.0) peso += 0.7152;
                if (b < 255.0) peso += 0.0722;
                if (peso <= 0.0) break;
                double add = deficit / peso;
                if (r < 255.0) r += Math.min(add, 255.0 - r);
                if (g < 255.0) g += Math.min(add, 255.0 - g);
                if (b < 255.0) b += Math.min(add, 255.0 - b);
                deficit = objetivo - luminancia(r, g, b);
            }
        }
        return (alfa << 24) | (canal(r) << 16) | (canal(g) << 8) | canal(b);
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
