package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.chem.FuelTiers;

/**
 * Fuentes de calor con su temperatura máxima realista (H3-F3). Todos los
 * máximos son configurables; la lava delega en {@link TemperaturaLava} para
 * no duplicar la curva por profundidad. El aire forzado sube el máximo de
 * carbón/coque pero nunca el de la fogata; el aislamiento no sube el máximo
 * de la fuente (solo reduce pérdidas, ver {@link Aislamiento}).
 */
public final class FuentesCalor {

    private FuentesCalor() {}

    public enum TipoFuente {
        FOGATA, CARBON_VEGETAL, CARBON_MINERAL, COQUE, LAVA
    }

    public record Limites(
            double fogataC,
            double carbonVegetalC,
            double carbonVegetalFuelleC,
            double carbonMineralC,
            double carbonMineralFuelleC,
            double coqueC,
            double coqueAireForzadoC) {

        public static final Limites POR_DEFECTO =
                new Limites(600, 900, 1150, 1200, 1350, 1400, 1650);

        public Limites seguros() {
            return new Limites(
                    positivo(fogataC, 600),
                    positivo(carbonVegetalC, 900),
                    Math.max(positivo(carbonVegetalFuelleC, 1150), positivo(carbonVegetalC, 900)),
                    positivo(carbonMineralC, 1200),
                    Math.max(positivo(carbonMineralFuelleC, 1350), positivo(carbonMineralC, 1200)),
                    positivo(coqueC, 1400),
                    Math.max(positivo(coqueAireForzadoC, 1650), positivo(coqueC, 1400)));
        }

        private static double positivo(double v, double def) {
            return Double.isFinite(v) && v > 0 ? v : def;
        }
    }

    /** Límites activos leídos de la configuración (o por defecto si no está cargada). */
    public static Limites activos() {
        try {
            com.angel.erosionflow.config.EFConfig c = null;
            return new Limites(
                    com.angel.erosionflow.config.EFConfig.FUENTE_FOGATA_C.get(),
                    com.angel.erosionflow.config.EFConfig.FUENTE_CARBON_VEGETAL_C.get(),
                    com.angel.erosionflow.config.EFConfig.FUENTE_CARBON_VEGETAL_FUELLE_C.get(),
                    com.angel.erosionflow.config.EFConfig.FUENTE_CARBON_MINERAL_C.get(),
                    com.angel.erosionflow.config.EFConfig.FUENTE_CARBON_MINERAL_FUELLE_C.get(),
                    com.angel.erosionflow.config.EFConfig.FUENTE_COQUE_C.get(),
                    com.angel.erosionflow.config.EFConfig.FUENTE_COQUE_AIRE_FORZADO_C.get()).seguros();
        } catch (RuntimeException | LinkageError sinConfigCargada) {
            return Limites.POR_DEFECTO;
        }
    }

    public static double maxima(TipoFuente tipo, boolean forzado, double tempLavaC) {
        Limites l = activos();
        if (tipo == null) return ModeloTemperatura.AMBIENTE_C;
        return switch (tipo) {
            case FOGATA -> l.fogataC();
            case CARBON_VEGETAL -> forzado ? l.carbonVegetalFuelleC() : l.carbonVegetalC();
            case CARBON_MINERAL -> forzado ? l.carbonMineralFuelleC() : l.carbonMineralC();
            case COQUE -> forzado ? l.coqueAireForzadoC() : l.coqueC();
            case LAVA -> Double.isFinite(tempLavaC) ? tempLavaC : ModeloTemperatura.AMBIENTE_C;
        };
    }

    public static double maxima(TipoFuente tipo, boolean forzado) {
        return maxima(tipo, forzado, ModeloTemperatura.AMBIENTE_C);
    }

    public static double maxFogata() {
        return maxima(TipoFuente.FOGATA, false);
    }

    public static double maxCarbonVegetal(boolean fuelle) {
        return maxima(TipoFuente.CARBON_VEGETAL, fuelle);
    }

    public static double maxCarbonMineral(boolean fuelle) {
        return maxima(TipoFuente.CARBON_MINERAL, fuelle);
    }

    public static double maxCoque(boolean aireForzado) {
        return maxima(TipoFuente.COQUE, aireForzado);
    }

    public static double maxLava(int y) {
        return TemperaturaLava.temperatura(y);
    }

    /** Tipo de fuente para un combustible por path de id; null si no es combustible. */
    public static TipoFuente tipoDeCombustible(String path) {
        if (path == null || path.isEmpty()) return null;
        if (path.endsWith(":charcoal")) path = "charcoal";
        else if (path.endsWith(":coal")) path = "coal";
        else if (path.endsWith(":coke")) path = "coke";
        else if (path.endsWith(":medium_coke_pile")) path = "medium_coke_pile";
        int tier = FuelTiers.tierForFuel(path);
        if (tier == FuelTiers.NONE) return null;
        return switch (path) {
            case "charcoal" -> TipoFuente.CARBON_VEGETAL;
            case "coal" -> TipoFuente.CARBON_MINERAL;
            case "coke", "medium_coke_pile" -> TipoFuente.COQUE;
            default -> null;
        };
    }

    public static double maxParaCombustible(String path, boolean forzado) {
        TipoFuente t = tipoDeCombustible(path);
        if (t == null) return ModeloTemperatura.AMBIENTE_C;
        return maxima(t, forzado);
    }

    /** Sin combustible no hay calentamiento: devuelve la temperatura ambiente. */
    public static double fuenteApagada() {
        return ModeloTemperatura.AMBIENTE_C;
    }
}
