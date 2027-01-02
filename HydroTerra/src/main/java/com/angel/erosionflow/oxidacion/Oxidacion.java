package com.angel.erosionflow.oxidacion;

import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.OxidacionMaterial;

/**
 * H3-F20 «Oxidación en caliente (cascarilla)»: modelo puro, sin clases de
 * Minecraft, para poder probarlo en JUnit.
 *
 * <p><b>Ley de crecimiento.</b> El espesor normalizado de óxido
 * {@code x = oxidacion/100} sigue una ley parabólica aproximada
 * {@code x² = k(T)·t}. Por tanto se acumula {@code s = x²} con
 * {@code ds/dt = velocidad · f(T)}, donde {@code velocidad} es el
 * coeficiente del material (JSON) y {@code f(T) = max(0, (T-umbral)/300)}
 * crece con la temperatura. Bajo el umbral o sin aire húmedo/oxígeno no hay
 * avance. Al llegar a 100 % se satura.</p>
 *
 * <p><b>Contabilidad de masa.</b> La pérdida de metal es proporcional al %
 * de oxidación, con un máximo configurable (3 % por defecto a 100 %). La
 * pérdida se redondea a milibuckets enteros (1 mB = 1 ítem de cascarilla)
 * para conservar la masa exacta al limpiar: la masa que falta del bloque
 * queda registrada como déficit y cada ítem de cascarilla vale 1 mB de metal
 * consumido. Si hay varios ciclos de oxidar-limpiar, la base de pérdida se
 * conserva y el siguiente ciclo parte de la masa restante.</p>
 */
public final class Oxidacion {

    private Oxidacion() {}

    /** Pérdida máxima por defecto a 100 % de oxidación (3 % del metal). */
    public static final double PERDIDA_MAXIMA_DEFECTO = 0.03;
    /** Incremento de temperatura que duplica la referencia de velocidad. */
    public static final double ESCALA_TEMPERATURA_C = 300.0;
    /** Masa en mB de un ítem de cascarilla (1 mB = unidad contable exacta). */
    public static final double MB_POR_CASCARILLA = 1.0;

    /** Factor de velocidad por temperatura (0 en/bajo el umbral). */
    public static double factorTemperatura(Material material, double tempC) {
        if (material == null) return 0.0;
        OxidacionMaterial ox = material.oxidacion();
        if (ox == null || !ox.puedeOxidar()) return 0.0;
        if (!Double.isFinite(tempC) || tempC <= ox.umbralC()) return 0.0;
        return (tempC - ox.umbralC()) / ESCALA_TEMPERATURA_C;
    }

    /** ¿El material puede oxidarse a esta temperatura? */
    public static boolean oxidaA(Material material, double tempC) {
        return factorTemperatura(material, tempC) > 0.0;
    }

    /** Umbral de oxidación del material (NaN si no aplica). */
    public static double umbralC(Material material) {
        if (material == null || material.oxidacion() == null) return Double.NaN;
        return material.oxidacion().umbralC();
    }

    /**
     * Avanza la oxidación (0..100 %) durante {@code dtSeg} segundos a
     * {@code tempC}. No avanza si no hay aire o si está bajo agua.
     * La temperatura solo escala la velocidad; nunca hay oxidación bajo el
     * umbral del material (oro con velocidad 0 nunca oxida).
     */
    public static double avanzar(double oxidacionActualPct, Material material, double tempC,
                                 double dtSeg, boolean expuestoAire, boolean bajoAgua) {
        double actual = limitarPorcentaje(oxidacionActualPct);
        if (!expuestoAire || bajoAgua) return actual;
        if (material == null || material.oxidacion() == null) return actual;
        OxidacionMaterial cfg = material.oxidacion();
        if (!cfg.puedeOxidar()) return actual;
        double factor = factorTemperatura(material, tempC);
        if (!(factor > 0.0) || !Double.isFinite(dtSeg) || dtSeg <= 0.0) return actual;
        if (actual >= 100.0) return 100.0;
        double x = actual / 100.0;
        double s = x * x + cfg.velocidad() * factor * dtSeg;
        if (!Double.isFinite(s) || s <= 0.0) return actual;
        if (s >= 1.0) return 100.0;
        return Math.min(100.0, Math.sqrt(s) * 100.0);
    }

    /** Variante simple: expuesto al aire y no sumergido. */
    public static double avanzarAlAire(double oxidacionActualPct, Material material,
                                       double tempC, double dtSeg) {
        return avanzar(oxidacionActualPct, material, tempC, dtSeg, true, false);
    }

    /** Normaliza un porcentaje al intervalo [0, 100]. */
    public static double limitarPorcentaje(double pct) {
        if (!Double.isFinite(pct)) return 0.0;
        return Math.max(0.0, Math.min(100.0, pct));
    }

    /**
     * Pérdida acumulada total (mB, entera) tras oxidar hasta {@code oxPct}
     * partiendo de {@code perdidaBaseMb} ya consumida en ciclos anteriores.
     * {@code masaTotalMb} es la masa nominal del objeto (bloque = 1,296 mB,
     * lingote/lámina = 144 mB, pepita = 16 mB).
     */
    public static int perdidaTotalMb(double masaTotalMb, int perdidaBaseMb,
                                     double oxPct, double perdidaMaximaFraccion) {
        if (!Double.isFinite(masaTotalMb) || masaTotalMb <= 0.0) return Math.max(0, perdidaBaseMb);
        double fmax = fraccionSegura(perdidaMaximaFraccion);
        int total = (int) Math.floor(masaTotalMb + 1e-9);
        int base = Math.max(0, Math.min(total, perdidaBaseMb));
        double restante = Math.max(0.0, masaTotalMb - base);
        long extra = Math.round(restante * fmax * (limitarPorcentaje(oxPct) / 100.0));
        long objetivo = (long) base + Math.max(0L, extra);
        return (int) Math.min(total, Math.max(base, objetivo));
    }

    /** Pérdida que debe soltarse al limpiar en el ciclo actual (mB/ítems). */
    public static int perdidaCicloMb(double masaTotalMb, int perdidaBaseMb,
                                     double oxPct, double perdidaMaximaFraccion) {
        return Math.max(0, perdidaTotalMb(masaTotalMb, perdidaBaseMb, oxPct,
                perdidaMaximaFraccion) - Math.max(0, perdidaBaseMb));
    }

    /** Pérdida máxima aproximada a 100 % para una masa dada. */
    public static int perdidaMaximaMb(double masaTotalMb, double perdidaMaximaFraccion) {
        return perdidaTotalMb(masaTotalMb, 0, 100.0, perdidaMaximaFraccion);
    }

    /** Masa restante tras consumir la pérdida (nunca negativa). */
    public static double masaRestanteMb(double masaTotalMb, int perdidaMb) {
        if (!Double.isFinite(masaTotalMb)) return 0.0;
        return Math.max(0.0, masaTotalMb - Math.max(0, perdidaMb));
    }

    /** Fracción de pérdida saneada a [0, 0.5]. */
    public static double fraccionSegura(double fraccion) {
        if (!Double.isFinite(fraccion) || fraccion <= 0.0) return PERDIDA_MAXIMA_DEFECTO;
        return Math.min(0.5, fraccion);
    }

    /**
     * Id del ítem de cascarilla/óxido recuperable según el metal.
     * Hierro y acero → cascarilla de hierro; cobre, bronce y latón → óxido de
     * cobre; estaño, plomo, zinc, aluminio y plata → cascarilla metálica.
     * Oro: vacío (nunca se oxida).
     */
    public static String cascarillaItemId(String materialId) {
        if (materialId == null) return "";
        return switch (materialId) {
            case "iron", "steel" -> "erosionflow:cascarilla_hierro";
            case "copper", "bronze", "brass" -> "erosionflow:oxido_cobre";
            case "tin", "lead", "zinc", "aluminum", "silver" -> "erosionflow:cascarilla_metal";
            default -> "";
        };
    }

    /** Nombre de la cascarilla para textos y pruebas. */
    public static String nombreCascarilla(String materialId) {
        return switch (materialId == null ? "" : materialId) {
            case "iron", "steel" -> "cascarilla de hierro";
            case "copper", "bronze", "brass" -> "óxido de cobre";
            case "tin", "lead", "zinc", "aluminum", "silver" -> "cascarilla metálica";
            default -> "";
        };
    }
}
