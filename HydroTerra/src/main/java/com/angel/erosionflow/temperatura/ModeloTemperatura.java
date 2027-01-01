package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.AsociacionMaterial;
import com.angel.erosionflow.materiales.FormaMaterial;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.materiales.TablaMateriales;

/**
 * Modelo térmico de ErosionFlow (H3-F1).
 *
 * <p>Cálculo puro (sin clases de Minecraft) para poder probarlo en JUnit.
 * Usa fórmulas analíticas simples de enfriamiento/calentamiento:</p>
 *
 * <pre>
 *   T(t) = Tdestino + (T0 - Tdestino) · e^(-t / τ)
 * </pre>
 *
 * <p>No hay tick por ítem ni simulación física: la temperatura se calcula al
 * consultarla a partir de la última muestra guardada y del tiempo transcurrido.
 * La constante τ crece con la masa (mB de Forge: 144 lingote/lámina, 1,296
 * bloque) y con la capacidad calorífica del material, y se divide por el
 * multiplicador global de tiempo (2 = procesos al doble de velocidad).</p>
 *
 * <p>Calibración: con el multiplicador 1, un lingote de hierro (cp 0.449) que
 * parte de 1,500 °C tarda 90 s de juego (1,800 ticks) en bajar a 50 °C
 * (temperatura segura), y un bloque del mismo metal (9× masa) tarda ~9 veces
 * más en términos de τ.</p>
 */
public final class ModeloTemperatura {

    private ModeloTemperatura() {}

    /** Temperatura ambiente por defecto (°C). */
    public static final double AMBIENTE_C = 20.0;
    /** Temperatura segura al tacto (°C). */
    public static final double SEGURO_C = 50.0;
    /** Umbral de "al rojo" genérico (°C). */
    public static final double UMBRAL_ROJO_C = 525.0;
    /** Umbral de "tibio" (°C). */
    public static final double UMBRAL_TIBIO_C = 150.0;

    public static final double MASA_LINGOTE_MB = 144.0;
    public static final double MASA_LAMINA_MB = 144.0;
    public static final double MASA_BLOQUE_MB = 1296.0;
    /** Marco de cobre: 4 lingotes equivalentes (H18-F5), conservado al fundirse. */
    public static final double MASA_MARCO_MB = 576.0;
    public static final double MASA_POR_DEFECTO_MB = 144.0;

    /** cp de referencia del hierro (J/(g·K)) usado para calibrar τ. */
    public static final double CP_REFERENCIA = 0.449;

    /**
     * τ de referencia para un lingote de hierro a 1,500 °C que alcanza 50 °C en
     * 1,800 ticks: τ = 1800 / ln((1500-20)/(50-20)).
     */
    public static final double TAU_LINGOTE_HIERRO_TICKS =
            1800.0 / Math.log((1500.0 - AMBIENTE_C) / (SEGURO_C - AMBIENTE_C));

    /** El agua multiplica la velocidad de enfriamiento (τ agua = τ · 0.03). */
    public static final double FACTOR_TAU_AGUA = 0.03;

    /** Límites del multiplicador global de tiempo (2 = doble velocidad). */
    public static final double VELOCIDAD_MIN = 0.01;
    public static final double VELOCIDAD_MAX = 1000.0;

    /** Normaliza el multiplicador global: siempre finito y &gt; 0. */
    public static double velocidadSegura(double velocidad) {
        if (!Double.isFinite(velocidad) || velocidad <= 0.0) return 1.0;
        return Math.max(VELOCIDAD_MIN, Math.min(VELOCIDAD_MAX, velocidad));
    }

    /** Masa equivalente en mB de Forge según la forma del material. */
    public static double masaMb(FormaMaterial forma) {
        if (forma == null) return MASA_POR_DEFECTO_MB;
        return switch (forma) {
            case BLOQUE -> MASA_BLOQUE_MB;
            case LINGOTE -> MASA_LINGOTE_MB;
            case LAMINA -> MASA_LAMINA_MB;
            case MARCO -> MASA_MARCO_MB;
            default -> MASA_POR_DEFECTO_MB;
        };
    }

    /** Masa de un objeto del juego según su asociación de material (o por defecto). */
    public static double masaMbDe(String objetoId) {
        return Materiales.asociacionDe(objetoId)
                .map(AsociacionMaterial::forma)
                .map(ModeloTemperatura::masaMb)
                .orElse(MASA_POR_DEFECTO_MB);
    }

    /** Capacidad calorífica del material, o un valor genérico si no tiene material. */
    public static double capacidad(Material material) {
        return material != null && material.capacidadCalorifica() > 0
                ? material.capacidadCalorifica() : CP_REFERENCIA;
    }

    /**
     * Constante de tiempo τ en ticks para una masa, un material y el
     * multiplicador global de velocidad.
     */
    public static double tauTicks(Material material, double masaMb, double velocidad) {
        double v = velocidadSegura(velocidad);
        double masa = Math.max(1.0, masaMb);
        double cp = capacidad(material);
        double tau = TAU_LINGOTE_HIERRO_TICKS * (masa / MASA_LINGOTE_MB) * (cp / CP_REFERENCIA) / v;
        return Math.max(0.05, tau);
    }

    /** τ para un objeto del juego identificado por su id de recurso. */
    public static double tauTicksObjeto(String objetoId, TablaMateriales tabla, double velocidad) {
        Material material = materialDeObjeto(objetoId, tabla);
        return tauTicks(material, masaMbDe(objetoId), velocidad);
    }

    /** Busca el material asociado a un id de ítem/bloque en la tabla activa. */
    public static Material materialDeObjeto(String objetoId, TablaMateriales tabla) {
        if (objetoId == null) return null;
        return Materiales.asociacionDe(objetoId)
                .map(AsociacionMaterial::materialId)
                .flatMap(id -> tabla != null ? tabla.porId(id) : Materiales.porId(id))
                .orElse(null);
    }

    /**
     * Enfriamiento analítico hacia el ambiente:
     * {@code Tamb + (T0 - Tamb) · e^(-t/τ)}.
     * Nunca baja de la temperatura ambiente ni sube de T0.
     */
    public static double enfriar(double t0, double ambiente, double ticks, double tau) {
        if (!Double.isFinite(t0)) return ambiente;
        if (!Double.isFinite(ambiente)) ambiente = AMBIENTE_C;
        if (t0 <= ambiente) return t0; // ya está a ambiente (no se enfría por debajo)
        if (ticks <= 0 || tau <= 0) return t0;
        double t = ambiente + (t0 - ambiente) * Math.exp(-ticks / tau);
        return Math.max(ambiente, Math.min(t0, t));
    }

    /** Enfriamiento analítico inspeccionable desde NBT: mismo cálculo con ambiente por defecto. */
    public static double enfriar(double t0, double ticks, double tau) {
        return enfriar(t0, AMBIENTE_C, ticks, tau);
    }

    /**
     * Calentamiento analítico hacia la temperatura de la fuente:
     * {@code Ts + (T0 - Ts) · e^(-t/τ)}, sin superar nunca Ts.
     * Si la fuente no es más caliente que el objeto, no lo calienta.
     */
    public static double calentar(double t0, double fuenteC, double ticks, double tau) {
        if (!Double.isFinite(t0)) return AMBIENTE_C;
        if (!Double.isFinite(fuenteC)) return t0;
        if (fuenteC <= t0 || ticks <= 0 || tau <= 0) return t0;
        double t = fuenteC + (t0 - fuenteC) * Math.exp(-ticks / tau);
        return Math.max(t0, Math.min(fuenteC, t));
    }

    /** Temperatura tras t ticks en agua (enfriamiento rápido). */
    public static double enfriarEnAgua(double t0, double ambiente, double ticks, double tau) {
        return enfriar(t0, ambiente, ticks, tau * FACTOR_TAU_AGUA);
    }

    /** Tiempo (ticks) para pasar de T0 a objetivo con destino dado y τ. */
    public static double tiempoHasta(double t0, double objetivo, double destino, double tau) {
        if (tau <= 0 || !Double.isFinite(t0) || !Double.isFinite(destino) || !Double.isFinite(objetivo)) {
            return Double.POSITIVE_INFINITY;
        }
        if (t0 == destino) return 0.0;
        if (objetivo < Math.min(t0, destino) || objetivo > Math.max(t0, destino)) {
            return Double.POSITIVE_INFINITY;
        }
        double ratio = (objetivo - destino) / (t0 - destino);
        if (ratio <= 0) return Double.POSITIVE_INFINITY;
        return -tau * Math.log(ratio);
    }

    /** Tiempo para que un objeto a T0 llegue a la temperatura segura (50 °C). */
    public static double tiempoHastaSeguro(Material material, double masaMb, double t0, double velocidad) {
        double tau = tauTicks(material, masaMb, velocidad);
        return tiempoHasta(t0, SEGURO_C, AMBIENTE_C, tau);
    }

    /** {@code true} si la temperatura ya es ambiente (se puede borrar el NBT). */
    public static boolean esAmbiente(double tempC, double ambiente) {
        return !(tempC > ambiente + 0.5);
    }

    public static boolean esAmbiente(double tempC) {
        return esAmbiente(tempC, AMBIENTE_C);
    }

    /** Umbral de rojo coherente con el punto de fusión (metales bajos como estaño/plomo). */
    public static double umbralRojo(Material material) {
        if (material == null) return UMBRAL_ROJO_C;
        double fusion = material.fusionC();
        if (fusion <= 0 || fusion >= UMBRAL_ROJO_C / 0.75) return UMBRAL_ROJO_C;
        // Metales que funden antes de ~700 °C: el rojo llega antes (75 % de la fusión).
        return Math.max(UMBRAL_TIBIO_C + 1.0, fusion * 0.75);
    }

    /** Estado visible (palabra y color) de una temperatura según su material. */
    public static EstadoTermico estado(double tempC, Material material) {
        if (tempC <= SEGURO_C) return EstadoTermico.FRIO;
        if (tempC <= UMBRAL_TIBIO_C) return EstadoTermico.TIBIO;
        if (material != null && tempC >= material.fusionMaxC()) return EstadoTermico.FUNDIDO;
        if (tempC < umbralRojo(material)) return EstadoTermico.CALIENTE;
        return EstadoTermico.AL_ROJO;
    }

    public static EstadoTermico estado(double tempC) {
        return estado(tempC, null);
    }

    /** Temperatura objetivo de una fuente: nunca deja que un objeto la supere. */
    public static double limitarAFuente(double tempC, double fuenteC) {
        if (!Double.isFinite(tempC)) return AMBIENTE_C;
        if (!Double.isFinite(fuenteC)) return tempC;
        return Math.min(tempC, fuenteC);
    }

    /** Formatea una temperatura como entero legible con separador de miles («1,120»). */
    public static String formatearCelsius(double tempC) {
        long v = Math.round(tempC);
        return String.format(java.util.Locale.ROOT, "%,d", v);
    }
}
