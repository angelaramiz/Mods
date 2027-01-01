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

    public static String idBloqueAlSolidificar(String materialId) {
        return FormasMetal.idBloque(materialId);
    }
}
