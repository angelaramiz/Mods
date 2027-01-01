package com.angel.erosionflow.atmos;

import com.angel.erosionflow.config.EFConfig;

/**
 * Efectos de contaminación (H6-F4), puros y configurables. El nivel general
 * del chunk es la mayor concentración entre los gases dañinos (todos menos
 * el vapor): limpio por debajo del umbral bajo (400), bajo desde 400 y alto
 * desde 1,800. Todos los interruptores, umbrales e intensidades vienen de
 * {@link Config} (leída de EFConfig en el servidor y sincronizada al cliente).
 */
public final class Efectos {
    private Efectos() {}

    public enum Nivel { LIMPIO, BAJO, ALTO }

    /** Color objetivo del tinte pardo de las hojas. */
    public static final int COLOR_PARDO = 0x9C6B2F;

    public record Config(boolean maestro, boolean neblina, boolean hojas,
                         boolean lluviaAcida, boolean cultivos, boolean bloques,
                         boolean jugador, boolean aireAdicional, boolean mascara,
                         int umbralBajo, int umbralAlto,
                         double intensidadNeblina, double intensidadHojas,
                         double danioJugador, int intervaloJugador,
                         int presupuestoBloques, double probCultivo,
                         double multiplicadorRecuperacion) {
        public static final Config POR_DEFECTO = new Config(
                true, true, true, true, true, true, true, true, true,
                400, 1800, 1.0, 1.0, 1.0, 100, 2, 0.35, 1.0);

        public Config saneada() {
            int bajo = Math.max(1, umbralBajo);
            int alto = Math.max(bajo + 1, umbralAlto);
            return new Config(maestro, neblina, hojas, lluviaAcida, cultivos, bloques,
                    jugador, aireAdicional, mascara, bajo, alto,
                    Math.max(0, intensidadNeblina), Math.max(0, Math.min(1, intensidadHojas)),
                    Math.max(0, danioJugador), Math.max(20, intervaloJugador),
                    Math.max(0, presupuestoBloques), Math.max(0, Math.min(1, probCultivo)),
                    Math.max(0, multiplicadorRecuperacion));
        }
    }

    /** Configuración activa de EFConfig (o valores por defecto si no está cargada). */
    public static Config actual() {
        try {
            Config c = new Config(
                    EFConfig.CONTAMINACION_EFECTOS.get(),
                    EFConfig.EFECTO_NEBLINA.get(),
                    EFConfig.EFECTO_HOJAS.get(),
                    EFConfig.EFECTO_LLUVIA_ACIDA.get(),
                    EFConfig.EFECTO_DANIO_CULTIVOS.get(),
                    EFConfig.EFECTO_DANIO_BLOQUES.get(),
                    EFConfig.EFECTO_DANIO_JUGADOR.get(),
                    EFConfig.EFECTO_AIRE_ADICIONAL.get(),
                    EFConfig.MASCARA_PROTEGE.get(),
                    EFConfig.UMBRAL_CONTAMINACION_BAJO.get(),
                    EFConfig.UMBRAL_CONTAMINACION_ALTO.get(),
                    EFConfig.INTENSIDAD_NEBLINA.get(),
                    EFConfig.INTENSIDAD_HOJAS.get(),
                    EFConfig.DANIO_JUGADOR.get(),
                    EFConfig.INTERVALO_DANIO_JUGADOR_TICKS.get(),
                    EFConfig.PRESUPUESTO_BLOQUES_LLUVIA.get(),
                    EFConfig.PROBABILIDAD_CULTIVO.get(),
                    EFConfig.MULTIPLICADOR_RECUPERACION.get());
            return c.saneada();
        } catch (RuntimeException | LinkageError sinConfig) {
            return Config.POR_DEFECTO;
        }
    }

    /** Nivel general: máximo gas dañino (todos menos vapor). Acepta arreglos cortos. */
    public static int nivelDanino(int[] levels) {
        if (levels == null) return 0;
        int max = 0;
        for (AtmosGas gas : AtmosGas.values()) {
            if (gas == AtmosGas.STEAM) continue;
            if (gas.index < levels.length) max = Math.max(max, levels[gas.index]);
        }
        return max;
    }

    public static Nivel nivel(int[] levels, Config cfg) {
        if (cfg == null) cfg = Config.POR_DEFECTO;
        int v = nivelDanino(levels);
        if (v >= cfg.umbralAlto()) return Nivel.ALTO;
        if (v >= cfg.umbralBajo()) return Nivel.BAJO;
        return Nivel.LIMPIO;
    }

    /** Gas dañino dominante (sin vapor), para el color de la niebla. */
    public static AtmosGas dominanteDanino(int[] levels) {
        AtmosGas best = AtmosGas.CO2;
        int max = -1;
        if (levels == null) return best;
        for (AtmosGas gas : AtmosGas.values()) {
            if (gas == AtmosGas.STEAM) continue;
            int v = gas.index < levels.length ? levels[gas.index] : 0;
            if (v > max) { max = v; best = gas; }
        }
        return best;
    }

    public static boolean hayNeblina(int[] levels, Config cfg) {
        if (cfg == null) cfg = Config.POR_DEFECTO;
        return cfg.maestro() && cfg.neblina() && cfg.intensidadNeblina() > 0
                && nivel(levels, cfg) != Nivel.LIMPIO;
    }

    /** Factor 0..1+ de niebla: visible desde contaminación baja y máximo en alta. */
    public static float factorNeblina(int[] levels, Config cfg) {
        if (!hayNeblina(levels, cfg)) return 0f;
        int v = nivelDanino(levels);
        double f;
        if (v >= cfg.umbralAlto()) {
            double extra = Math.min(1.0, (v - cfg.umbralAlto())
                    / (double) Math.max(1, cfg.umbralAlto()));
            f = 0.60 + 0.40 * extra;
        } else {
            double p = Math.min(1.0, (v - cfg.umbralBajo())
                    / (double) Math.max(1, cfg.umbralAlto() - cfg.umbralBajo()));
            f = 0.25 + 0.35 * p;
        }
        return (float) Math.max(0.0, Math.min(2.0, f * cfg.intensidadNeblina()));
    }

    public static boolean hayHojasPardas(int[] levels, Config cfg) {
        if (cfg == null) cfg = Config.POR_DEFECTO;
        return cfg.maestro() && cfg.hojas() && cfg.intensidadHojas() > 0
                && nivel(levels, cfg) != Nivel.LIMPIO;
    }

    /** Tinte pardo de hojas: devuelve el color original si el aire está limpio. */
    public static int colorHoja(int colorOriginal, int[] levels, Config cfg) {
        if (!hayHojasPardas(levels, cfg)) return colorOriginal;
        int v = nivelDanino(levels);
        double p = Math.min(1.0, (v - cfg.umbralBajo())
                / (double) Math.max(1, cfg.umbralAlto() - cfg.umbralBajo()));
        double t = (0.25 + 0.65 * Math.max(0.0, p)) * cfg.intensidadHojas();
        t = Math.max(0.0, Math.min(0.90, t));
        int r = (colorOriginal >> 16) & 0xFF;
        int g = (colorOriginal >> 8) & 0xFF;
        int b = colorOriginal & 0xFF;
        int tr = (COLOR_PARDO >> 16) & 0xFF;
        int tg = (COLOR_PARDO >> 8) & 0xFF;
        int tb = COLOR_PARDO & 0xFF;
        int nr = (int) Math.round(r + (tr - r) * t);
        int ng = (int) Math.round(g + (tg - g) * t);
        int nb = (int) Math.round(b + (tb - b) * t);
        return (nr << 16) | (ng << 8) | nb;
    }

    /** Lluvia ácida: solo con contaminación alta, lluvia real y efecto activo. */
    public static boolean hayLluviaAcida(int[] levels, boolean raining, Config cfg) {
        if (cfg == null) cfg = Config.POR_DEFECTO;
        return cfg.maestro() && cfg.lluviaAcida() && raining
                && nivel(levels, cfg) == Nivel.ALTO;
    }

    /** Intentos de daño por chunk y paso (presupuesto máximo configurable). */
    public static int intentosLluvia(int[] levels, boolean raining, Config cfg) {
        if (!hayLluviaAcida(levels, raining, cfg)) return 0;
        return Math.max(0, cfg.presupuestoBloques());
    }

    public static boolean debeDanarCultivos(int[] levels, boolean raining, Config cfg) {
        return cfg != null && cfg.cultivos() && cfg.probCultivo() > 0
                && hayLluviaAcida(levels, raining, cfg);
    }

    public static boolean debeDanarBloques(int[] levels, boolean raining, Config cfg) {
        return cfg != null && cfg.bloques() && cfg.presupuestoBloques() > 0
                && hayLluviaAcida(levels, raining, cfg);
    }

    /** Daño al respirar: solo supervivencia/aventura, aire alto y sin máscara. */
    public static boolean debeDanarJugador(int[] levels, boolean creativoOEspectador,
                                           boolean tieneMascara, Config cfg) {
        if (cfg == null) cfg = Config.POR_DEFECTO;
        if (!cfg.maestro() || !cfg.jugador() || creativoOEspectador) return false;
        if (cfg.danioJugador() <= 0) return false;
        if (tieneMascara && cfg.mascara()) return false;
        return nivel(levels, cfg) == Nivel.ALTO;
    }

    public static double multiplicadorRecuperacion(Config cfg) {
        return cfg == null ? 1.0 : cfg.multiplicadorRecuperacion();
    }
}
