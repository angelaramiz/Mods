package com.angel.erosionflow.cobre;

import com.angel.erosionflow.edad.Era;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.temperatura.CrisolLogica;
import com.angel.erosionflow.temperatura.ModeloTemperatura;

/**
 * Lógica pura del horno de arcilla (H18-F1). Horno cerrado que conserva el
 * calor: con carbón vegetal y fuelle manual (aire forzado) alcanza hasta
 * 1,085 °C en la Edad del Cobre (tope configurable; en Bronce el mismo horno
 * podrá llegar a 1,150 °C). Sin fuelle el carbón vegetal solo da 900 °C y no
 * funde cobre. El punto de fusión sale siempre de la tabla activa de H1
 * (incluidos los cambios por datapack).
 */
public final class HornoArcillaLogica {
    private HornoArcillaLogica() {}

    public static final double MAX_COBRE_C = 1085.0;
    public static final double MAX_BRONCE_C = 1150.0;
    public static final double TAU_DEFECTO_TICKS = 60.0;
    public static final double FACTOR_AISLAMIENTO = 2.2;
    /** Tolerancia práctica para considerar alcanzado el tope (el horno llega asintóticamente). */
    public static final double TOLERANCIA_FUSION_C = 1.0;
    public static final int COMBUSTIBLE_DEFECTO_TICKS = 1200;
    public static final int FUNDICION_DEFECTO_TICKS = 100;
    public static final double CAPACIDAD_DEFECTO_MB = 2592.0;

    public record Resultado(boolean aceptado, MineralesCobre.Mineral mineral, double mB,
                            boolean requiereCarbono, String motivo) {}

    /** Punto de fusión del cobre según la tabla activa de materiales (H1). */
    public static double fusionCobre() {
        Material cobre = Materiales.tablaActiva().porId("copper").orElse(null);
        return cobre != null ? cobre.fusionMaxC() : 1085.0;
    }

    /** Tope de uso del horno según la era (Cobre = 1,085 °C; desde Bronce = 1,150 °C). */
    public static double maxTemperatura(Era era) {
        if (era != null && era.esAlMenos(Era.BRONCE)) return MAX_BRONCE_C;
        return MAX_COBRE_C;
    }

    public static double avanzarTemperatura(double actual, double fuenteC, Era era, int ticks,
                                            double tauTicks, double velocidad) {
        double max = maxTemperatura(era);
        double fuente = Math.min(fuenteC, max);
        return CrisolLogica.avanzarTemperatura(actual, fuente, max, ticks, tauTicks, velocidad);
    }

    /** Enfriamiento del horno cerrado: τ multiplicado por el factor de aislamiento. */
    public static double enfriar(double actual, int ticks, double tauTicks, double factorAislamiento,
                                 double velocidad) {
        double factor = Double.isFinite(factorAislamiento) && factorAislamiento > 0 ? factorAislamiento : 1.0;
        double tau = Math.max(1.0, tauTicks * factor) / ModeloTemperatura.velocidadSegura(velocidad);
        return ModeloTemperatura.enfriar(actual, ModeloTemperatura.AMBIENTE_C, ticks, tau);
    }

    /** ¿La temperatura práctica alcanza el punto de fusión pedido? */
    public static boolean alcanzaFusion(double tempC, double fusionMaxC) {
        return Double.isFinite(tempC) && tempC >= fusionMaxC - TOLERANCIA_FUSION_C;
    }

    /** Nivel de grietas del revestimiento (0 entero, 1 agrietado, 2 muy agrietado). */
    public static int grietasDe(int desgaste, int maxCiclos) {
        return RevestimientoHorno.grietas(desgaste, maxCiclos);
    }

    /** Conservación de mAmount en el acumulador del horno: cabe si no supera la capacidad. */
    public static boolean cabeEnCapacidad(double actualMb, double nuevoMb, double capacidadMb) {
        if (!Double.isFinite(actualMb) || !Double.isFinite(nuevoMb) || !Double.isFinite(capacidadMb)) return false;
        if (actualMb < 0 || nuevoMb <= 0) return false;
        return actualMb + nuevoMb <= capacidadMb + 1e-6;
    }

    public static int duracionCombustible() {
        return COMBUSTIBLE_DEFECTO_TICKS;
    }

    public static int tiempoFundicion() {
        return FUNDICION_DEFECTO_TICKS;
    }

    public static double capacidadMb() {
        return CAPACIDAD_DEFECTO_MB;
    }

    /**
     * Evalúa si una pieza puede fundirse en el horno en este instante.
     * Solo cobre nativo y malaquita; el resto de minerales se rechaza.
     */
    public static Resultado evaluar(String itemId, double tempC, Era era, boolean hayCarbono) {
        MineralesCobre.Mineral mineral = MineralesCobre.parsear(itemId);
        if (mineral == null) {
            return new Resultado(false, null, 0, false,
                    "El horno de arcilla solo funde cobre nativo y malaquita");
        }
        double fusion = fusionCobre();
        if (!alcanzaFusion(tempC, fusion)) {
            return new Resultado(false, mineral, 0, mineral.tipo().requiereCarbono(),
                    String.format(java.util.Locale.ROOT,
                            "Temperatura insuficiente: %s °C (se necesitan ~%s °C con fuelle)",
                            ModeloTemperatura.formatearCelsius(tempC),
                            ModeloTemperatura.formatearCelsius(fusion)));
        }
        if (mineral.tipo().requiereCarbono() && !hayCarbono) {
            return new Resultado(false, mineral, 0, true,
                    "La malaquita necesita carbón vegetal como reductor (además del combustible)");
        }
        return new Resultado(true, mineral, mineral.mB(), mineral.tipo().requiereCarbono(),
                "Fundiendo " + mineral.tipo().prefijo() + " " + mineral.grado().id());
    }
}
