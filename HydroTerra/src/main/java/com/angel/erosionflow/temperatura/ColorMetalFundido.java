package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.Material;

import java.util.Map;

/**
 * H3-F14 «Brillo del metal fundido»: color del metal líquido tal como se ve
 * en pantalla al multiplicarse por la textura casi blanca molten_*_still/flow.
 *
 * <p>H3-F14 fix ronda 4: el brillo y el tinte se calculan con una única
 * pasada de render (la antigua ganancia aditiva se integró en el tinte, así
 * que el resultado final en pantalla se conserva con la mitad de relleno).
 * El matiz de cada metal se obtiene desplazando el color térmico en la
 * dirección de croma de su tinte base SIN cambiar la luminancia: así hierro,
 * cobre y oro conservan un tinte cálido perceptible y el cobre (rosado) se
 * distingue del oro (amarillo) de día y de noche.</p>
 *
 * <p>El metal sólido recién formado usa la MISMA dirección de croma y la misma
 * luminancia de la tabla H3-F12 (conserva las cifras aprobadas sólido 1537 vs
 * fundido 1600), de modo que al solidificar no hay salto de tono a gris: el
 * líquido llega al solidus con ese tono y el sólido arranca exactamente con él
 * y luego se enfría gradualmente.</p>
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
     * Ganancia aditiva máxima histórica (alfa 0-255). Desde la ronda 4 el
     * renderer usa una sola pasada y el brillo ya va incluido en el tinte
     * ({@link #argb}); la API se conserva para compatibilidad y pruebas.
     */
    public static final int ALFA_ADITIVO_MAX = 14;
    /** El azul de la pasada aditiva se atenúa para conservar el matiz amarillo-blanco. */
    public static final double ATENUACION_AZUL_ADITIVO = 0.35;
    /**
     * Amplitud (0-255) del desplazamiento de croma ortogonal a la luminancia
     * que distingue cada metal sin alterar el brillo. 8 unidades bastan para
     * separar claramente cobre (rosado) de oro (amarillo) y deja el hierro
     * amarillo-blanco.
     */
    public static final double AMPLITUD_CROMA = 8.0;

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

    /** Alfa 0..{@link #ALFA_ADITIVO_MAX} de la antigua pasada aditiva (compatibilidad). */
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
     * Fracción de color base histórica: 0 en/bajo el solidus y sube linealmente
     * hasta {@link #MEZCLA_BASE_MAX} a +40 °C. Se conserva la API (pruebas y
     * documentación); el color actual usa {@link #desplazamientoCroma}.
     */
    public static double fraccionBase(double tempC, Material material) {
        if (!Double.isFinite(tempC)) return 0.0;
        double solidus = material != null ? material.fusionC() : 500.0;
        double f = (tempC - solidus) / RECARGA_REFERENCIA;
        if (f <= 0) return 0.0;
        if (f >= 1) return MEZCLA_BASE_MAX;
        return MEZCLA_BASE_MAX * f;
    }

    /**
     * Vector de croma (r,g,b) ortogonal a la luminancia, derivado del tinte
     * base del metal y escalado a {@link #AMPLITUD_CROMA}. Se desvanece con la
     * emisión (alfa/232) para no teñir metales fríos.
     */
    /** Buffer de trabajo por hilo: 4 salidas + 3 de croma + 1 temporal. */
    private static final ThreadLocal<double[]> TRABAJO = ThreadLocal.withInitial(() -> new double[8]);

    private static void calcular(double tempC, Material material, String materialId,
                                 boolean liquido, double[] out) {
        EscalaBrilloTermico.Muestra base = EscalaBrilloTermico.muestraMetal(tempC, material);
        int alfa = base.alfa();
        if (alfa <= 0 || !Double.isFinite(tempC)) {
            // Sin emisión visible: conservar el RGB de la tabla para coherencia
            // con muestraSolida/Fundida (el bloque parcial usa su color frío de metal).
            out[0] = base.r();
            out[1] = base.g();
            out[2] = base.b();
            out[3] = 0;
            return;
        }
        double ir = base.r();
        double ig = base.g();
        double ib = base.b();
        double lumInc = luminancia(ir, ig, ib);
        // Croma ortogonal a la luminancia derivado del tinte base del metal.
        int baseCol = tinteBase(materialId);
        double br = (baseCol >> 16) & 0xFF;
        double bg = (baseCol >> 8) & 0xFF;
        double bb = baseCol & 0xFF;
        double lb = luminancia(br, bg, bb);
        double dr = br - lb, dg = bg - lb, db = bb - lb;
        double maxPos = Math.max(dr, Math.max(dg, db));
        double cr = 0.0, cg = 0.0, cb = 0.0;
        if (maxPos > 1e-6) {
            double esc = (AMPLITUD_CROMA * Math.min(1.0, Math.max(0, alfa) / 232.0)) / maxPos;
            cr = dr * esc;
            cg = dg * esc;
            cb = db * esc;
        }
        double r, g, b, objetivo;
        if (!liquido) {
            // Sólido: misma luminancia de la tabla H3-F12 + croma del metal.
            r = Math.min(255.0, ir + cr);
            g = Math.min(255.0, ig + cg);
            b = Math.min(255.0, ib + cb);
            objetivo = lumInc;
        } else {
            // Líquido: se parte del color de la MISMA tabla y se lleva su
            // luminancia al objetivo (continua con el sólido en el solidus y
            // creciente hasta el brillo pleno) conservando el matiz; antes se
            // construía desde gris (objetivo) y se desaturaba a blanco.
            // BASE_SOLIDUS_NEUTRAL queda como referencia documental de la
            // mezcla día/noche de la escala sólida; el color de la tabla ya
            // cae entre ambos brillos, así que no hace falta mezclar.
            double lumPleno = Math.min(255.0, lumInc + BRILLO_EXTRA_MAX);
            double rampa = rampaBrilloLiquido(tempC, material);
            objetivo = lumInc + (lumPleno - lumInc) * rampa;
            double refuerzo = 1.0 + 0.35 * rampa;
            r = Math.min(255.0, Math.max(0.0, ir + cr * refuerzo));
            g = Math.min(255.0, Math.max(0.0, ig + cg * refuerzo));
            b = Math.min(255.0, Math.max(0.0, ib + cb * refuerzo));
        }
        // Ajuste de luminancia sin asignar objetos.
        double actual = luminancia(r, g, b);
        if (actual > objetivo && actual > 0.0) {
            double k = objetivo / actual;
            r *= k;
            g *= k;
            b *= k;
        } else if (actual < objetivo) {
            double deficit = objetivo - actual;
            for (int it = 0; it < 8 && deficit > 0.01; it++) {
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
        out[0] = Math.max(0.0, Math.min(255.0, r));
        out[1] = Math.max(0.0, Math.min(255.0, g));
        out[2] = Math.max(0.0, Math.min(255.0, b));
        out[3] = alfa;
    }

    /**
     * Muestra RGBA del metal fundido a la temperatura dada.
     */
    public static EscalaBrilloTermico.Muestra muestraFundida(double tempC, Material material, String materialId) {
        double[] c = TRABAJO.get();
        calcular(tempC, material, materialId, true, c);
        return new EscalaBrilloTermico.Muestra(canal(c[0]), canal(c[1]), canal(c[2]), (int) c[3]);
    }

    /** Muestra RGBA para la capa térmica de un bloque sólido/parcial (misma luminancia H3-F12). */
    public static EscalaBrilloTermico.Muestra muestraSolida(double tempC, Material material, String materialId) {
        double[] c = TRABAJO.get();
        calcular(tempC, material, materialId, false, c);
        return new EscalaBrilloTermico.Muestra(canal(c[0]), canal(c[1]), canal(c[2]), (int) c[3]);
    }

    /**
     * ARGB empaquetado para render líquido (alfa de la escala H3-F12). sin asignaciones en el camino de render (no crea objetos {@code Muestra}
     * por celda, usa buffer por hilo). Una sola pasada: el brillo pleno ya
     * está integrado en el tinte.
     */
    public static int argb(double tempC, Material material, String materialId) {
        double[] c = TRABAJO.get();
        calcular(tempC, material, materialId, true, c);
        return (canal(c[3]) << 24) | (canal(c[0]) << 16) | (canal(c[1]) << 8) | canal(c[2]);
    }

    /** ARGB empaquetado para la capa térmica de sólidos y bloques parciales. */
    public static int argbSolido(double tempC, Material material, String materialId) {
        double[] c = TRABAJO.get();
        calcular(tempC, material, materialId, false, c);
        return (canal(c[3]) << 24) | (canal(c[0]) << 16) | (canal(c[1]) << 8) | canal(c[2]);
    }

    /** RGB opaco 0xRRGGBB para tintes de bloque/ítem (líquido). */
    public static int rgb(double tempC, Material material, String materialId) {
        return muestraFundida(tempC, material, materialId).rgb();
    }

    /** RGB opaco 0xRRGGBB de la capa térmica sólida (con el croma del metal). */
    public static int rgbSolido(double tempC, Material material, String materialId) {
        return muestraSolida(tempC, material, materialId).rgb();
    }

    /** Color de alma del cucharón: solo RGB; si está vacío devuelve el interior oscuro. */
    public static int rgbCucharon(boolean lleno, String materialId, double tempC) {
        if (!lleno) return 0x2A2622;
        Material mat = com.angel.erosionflow.materiales.Materiales.tablaActiva()
                .porId(materialId).orElse(null);
        return rgb(tempC, mat, materialId);
    }
}
