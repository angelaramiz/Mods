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
     * H3-F17 mejora ronda 1: factor de fluidez propio de cada metal. La
     * viscosidad normalizada se calcula con
     * {@code x = (tempC - fusionC) * factor / RANGO_VISCOSIDAD_C}; por tanto
     * un factor mayor que 1 hace al metal más fluido (alcanza el flujo pleno
     * con menos °C sobre su solidus) y uno menor que 1 más pastoso. A igual
     * ΔT sobre fusión: cobre (1.20) y oro (1.15) son más fluidos que hierro
     * (0.97) y acero (0.90). Los metales no listados usan 1.0.
     */
    public static final java.util.Map<String, Double> FACTORES_VISCOSIDAD = java.util.Map.ofEntries(
            java.util.Map.entry("copper", 1.20),
            java.util.Map.entry("gold", 1.15),
            java.util.Map.entry("silver", 1.12),
            java.util.Map.entry("aluminum", 1.10),
            java.util.Map.entry("bronze", 1.08),
            java.util.Map.entry("brass", 1.08),
            java.util.Map.entry("tin", 1.06),
            java.util.Map.entry("zinc", 1.05),
            java.util.Map.entry("lead", 1.03),
            java.util.Map.entry("iron", 0.97),
            java.util.Map.entry("pig_iron", 0.95),
            java.util.Map.entry("steel", 0.90));

    /** Factor de viscosidad/fluidez del metal (1.0 si no tiene uno propio). */
    public static double factorViscosidad(String materialId) {
        if (materialId == null) return 1.0;
        Double f = FACTORES_VISCOSIDAD.get(materialId);
        return f != null && Double.isFinite(f) && f > 0.0 ? f : 1.0;
    }

    public static double factorViscosidad(Material material) {
        return material == null ? 1.0 : factorViscosidad(material.id());
    }

    /**
     * H3-F17: viscosidad normalizada 0..1 según la temperatura y el factor
     * propio del metal. 0 en/bajo el solidus (el metal ya no fluye) y 1 a
     * partir de 150 °C / factor sobre el solidus, con rampa suave.
     */
    public static double viscosidad(double tempC, Material material) {
        return viscosidad(tempC, material, factorViscosidad(material));
    }

    /** Variante explícita con factor de fluidez (para pruebas y ajustes). */
    public static double viscosidad(double tempC, Material material, double factor) {
        if (material == null || !Double.isFinite(tempC)) return 0.0;
        double f = Double.isFinite(factor) && factor > 0.0 ? factor : 1.0;
        double x = (tempC - material.fusionC()) * f / RANGO_VISCOSIDAD_C;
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
