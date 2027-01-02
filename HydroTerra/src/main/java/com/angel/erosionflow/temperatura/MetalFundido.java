package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.Material;

/**
 * Enfriamiento y solidificación simples de metal fundido (H3-F7):
 * temperatura inicial = fusionMax + recarga, enfriamiento analítico con τ
 * configurable y multiplicador global; solidifica al bajar de fusionC.
 */
public final class MetalFundido {
    private MetalFundido() {}

    public record Parametros(double recargaC, double tauTicks) {
        public static final Parametros POR_DEFECTO = new Parametros(150.0, 600.0);

        public Parametros seguros() {
            double r = Double.isFinite(recargaC) && recargaC > 0 ? Math.min(2000.0, recargaC) : 150.0;
            double t = Double.isFinite(tauTicks) && tauTicks > 0 ? Math.max(10.0, tauTicks) : 600.0;
            return new Parametros(r, t);
        }
    }

    public static Parametros activos() {
        try {
            return new Parametros(
                    com.angel.erosionflow.config.EFConfig.FUNDIDO_RECARGA_C.get(),
                    com.angel.erosionflow.config.EFConfig.FUNDIDO_TAU_TICKS.get()).seguros();
        } catch (RuntimeException | LinkageError sinConfig) {
            return Parametros.POR_DEFECTO;
        }
    }

    public static double temperaturaInicial(Material material, Parametros p) {
        Parametros q = (p == null ? Parametros.POR_DEFECTO : p).seguros();
        if (material == null) return ModeloTemperatura.AMBIENTE_C;
        return material.fusionMaxC() + q.recargaC();
    }

    public static double temperaturaInicial(Material material) {
        return temperaturaInicial(material, activos());
    }

    /** Avanza el enfriamiento analítico; acotado al ambiente. */
    public static double enfriar(double tempC, Material material, int ticks, double velocidad, Parametros p) {
        Parametros q = (p == null ? Parametros.POR_DEFECTO : p).seguros();
        double tau = q.tauTicks() / ModeloTemperatura.velocidadSegura(velocidad);
        return ModeloTemperatura.enfriar(tempC, ModeloTemperatura.AMBIENTE_C, ticks, tau);
    }

    public static double enfriar(double tempC, Material material, int ticks, double velocidad) {
        return enfriar(tempC, material, ticks, velocidad, activos());
    }

    /** ¿Ya solidificó? Al bajar del punto de fusión mínimo (solidus). */
    public static boolean solidificado(double tempC, Material material) {
        return material != null && tempC < material.fusionC();
    }

    /** Tiempo (ticks) desde la temperatura inicial hasta solidificar. */
    public static double tiempoSolidificacionTicks(Material material, double velocidad, Parametros p) {
        Parametros q = (p == null ? Parametros.POR_DEFECTO : p).seguros();
        if (material == null) return 0;
        double t0 = temperaturaInicial(material, q);
        double obj = material.fusionC();
        double tau = q.tauTicks() / ModeloTemperatura.velocidadSegura(velocidad);
        return ModeloTemperatura.tiempoHasta(t0, obj, ModeloTemperatura.AMBIENTE_C, tau);
    }

    /** Rango de temperatura sobre el solidus en el que la viscosidad frena el flujo. */
    public static final double RANGO_VISCOSIDAD_C = 150.0;

    /**
     * H3-F17: viscosidad normalizada 0..1 según la temperatura. 0 en/bajo el
     * solidus (el metal ya no fluye) y 1 a recarga completa (150 °C sobre el
     * solidus), con rampa suave.
     */
    public static double viscosidad(double tempC, Material material) {
        if (material == null || !Double.isFinite(tempC)) return 0.0;
        double x = (tempC - material.fusionC()) / RANGO_VISCOSIDAD_C;
        if (x <= 0.0) return 0.0;
        if (x >= 1.0) return 1.0;
        return x * x * (3.0 - 2.0 * x);
    }

    /**
     * Pepitas máximas que pueden bajar por gravedad en un paso según la
     * viscosidad (1..81). 0 si el metal ya está en el solidus.
     */
    public static int caudalGravitatorio(double tempC, Material material) {
        double v = viscosidad(tempC, material);
        if (v <= 0.0) return 0;
        return Math.max(1, (int) Math.round(MetalPepitas.PEPITAS_BLOQUE * v));
    }

    public static String idBloqueAlSolidificar(String materialId) {
        return FormasMetal.idBloque(materialId);
    }
}
