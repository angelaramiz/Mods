package com.angel.erosionflow.temperatura;

/**
 * Aislamiento con los tres niveles de ladrillo refractario (H3-F3).
 *
 * <p>La temperatura máxima de uso es distinta del punto de fusión del
 * material: nivel 1 arcilla refractaria 1,500 °C; nivel 2 sílice 1,700 °C;
 * nivel 3 magnesita/dolomita 2,000 °C. Cada nivel reduce más la pérdida de
 * calor (factor multiplicador sobre la pérdida; 1.0 = sin aislamiento).
 * Por encima de su temperatura de uso el revestimiento pierde eficacia y
 * avisa; el evento {@link EventoCicloCalor} queda para el mantenimiento de
 * H19. El aislamiento nunca sube el máximo de la fuente.</p>
 */
public final class Aislamiento {

    private Aislamiento() {}

    public enum Nivel {
        NINGUNO(0, ""),
        NIVEL_1(1, "erosionflow:fire_clay_bricks"),
        NIVEL_2(2, "erosionflow:silica_bricks"),
        NIVEL_3(3, "erosionflow:magnesia_bricks");

        private final int indice;
        private final String bloqueId;

        Nivel(int indice, String bloqueId) {
            this.indice = indice;
            this.bloqueId = bloqueId;
        }

        public int indice() {
            return indice;
        }

        public String bloqueId() {
            return bloqueId;
        }

        public static Nivel porBloque(String id) {
            if (id == null) return NINGUNO;
            for (Nivel n : values()) {
                if (!n.bloqueId.isEmpty() && n.bloqueId.equals(id)) return n;
            }
            return NINGUNO;
        }

        public static Nivel porIndice(int i) {
            for (Nivel n : values()) if (n.indice == i) return n;
            return NINGUNO;
        }
    }

    public record Parametros(
            double usoTemperaturaNivel1C,
            double usoTemperaturaNivel2C,
            double usoTemperaturaNivel3C,
            double perdidaSinAislamiento,
            double perdidaNivel1,
            double perdidaNivel2,
            double perdidaNivel3) {

        public static final Parametros POR_DEFECTO =
                new Parametros(1500, 1700, 2000, 1.0, 0.65, 0.45, 0.25);

        public Parametros seguros() {
            double u1 = positivo(usoTemperaturaNivel1C, 1500);
            double u2 = Math.max(u1, positivo(usoTemperaturaNivel2C, 1700));
            double u3 = Math.max(u2, positivo(usoTemperaturaNivel3C, 2000));
            double p0 = factor(perdidaSinAislamiento, 1.0);
            double p1 = Math.min(p0, factor(perdidaNivel1, 0.65));
            double p2 = Math.min(p1, factor(perdidaNivel2, 0.45));
            double p3 = Math.min(p2, factor(perdidaNivel3, 0.25));
            return new Parametros(u1, u2, u3, p0, p1, p2, p3);
        }

        private static double positivo(double v, double def) {
            return Double.isFinite(v) && v > 0 ? v : def;
        }

        private static double factor(double v, double def) {
            if (!Double.isFinite(v) || v <= 0) return def;
            return Math.max(0.01, Math.min(1.0, v));
        }
    }

    public record Evaluacion(double factorPerdida, boolean sobrecalentado, boolean eficaz, double excesoRelativo) {}

    public static Parametros activos() {
        try {
            return new Parametros(
                    com.angel.erosionflow.config.EFConfig.AISLAMIENTO_NIVEL1_USO_C.get(),
                    com.angel.erosionflow.config.EFConfig.AISLAMIENTO_NIVEL2_USO_C.get(),
                    com.angel.erosionflow.config.EFConfig.AISLAMIENTO_NIVEL3_USO_C.get(),
                    com.angel.erosionflow.config.EFConfig.AISLAMIENTO_PERDIDA_SIN.get(),
                    com.angel.erosionflow.config.EFConfig.AISLAMIENTO_PERDIDA_NIVEL1.get(),
                    com.angel.erosionflow.config.EFConfig.AISLAMIENTO_PERDIDA_NIVEL2.get(),
                    com.angel.erosionflow.config.EFConfig.AISLAMIENTO_PERDIDA_NIVEL3.get()).seguros();
        } catch (RuntimeException | LinkageError sinConfigCargada) {
            return Parametros.POR_DEFECTO;
        }
    }

    public static double temperaturaMaximaUso(Nivel nivel, Parametros p) {
        Parametros q = (p == null ? Parametros.POR_DEFECTO : p).seguros();
        if (nivel == null) return 0;
        return switch (nivel) {
            case NINGUNO -> 0.0;
            case NIVEL_1 -> q.usoTemperaturaNivel1C();
            case NIVEL_2 -> q.usoTemperaturaNivel2C();
            case NIVEL_3 -> q.usoTemperaturaNivel3C();
        };
    }

    public static double perdidaBase(Nivel nivel, Parametros p) {
        Parametros q = (p == null ? Parametros.POR_DEFECTO : p).seguros();
        if (nivel == null) return 1.0;
        return switch (nivel) {
            case NINGUNO -> q.perdidaSinAislamiento();
            case NIVEL_1 -> q.perdidaNivel1();
            case NIVEL_2 -> q.perdidaNivel2();
            case NIVEL_3 -> q.perdidaNivel3();
        };
    }

    /** Factor de pérdida efectivo a una temperatura; por encima del uso empeora. */
    public static double factorPerdida(Nivel nivel, double tempC, Parametros p) {
        Parametros q = (p == null ? Parametros.POR_DEFECTO : p).seguros();
        if (nivel == null || nivel == Nivel.NINGUNO) return 1.0;
        double base = perdidaBase(nivel, q);
        double max = temperaturaMaximaUso(nivel, q);
        if (tempC <= max) return base;
        double exceso = Math.min(1.0, (tempC - max) / max);
        return Math.min(1.0, base + 0.5 * exceso);
    }

    public static Evaluacion evaluar(Nivel nivel, double tempC, Parametros p) {
        Parametros q = (p == null ? Parametros.POR_DEFECTO : p).seguros();
        double max = temperaturaMaximaUso(nivel, q);
        boolean sobre = nivel != null && nivel != Nivel.NINGUNO && tempC > max;
        double exceso = sobre ? Math.min(1.0, (tempC - max) / max) : 0.0;
        double factor = factorPerdida(nivel, tempC, q);
        return new Evaluacion(factor, sobre, nivel != null && nivel != Nivel.NINGUNO, exceso);
    }

    /** τ efectivo con aislamiento: menor pérdida ⇒ mayor τ (se enfría más lento). */
    public static double tauEfectivo(double tauBase, Nivel nivel, double tempC, Parametros p) {
        double factor = Math.max(0.05, factorPerdida(nivel, tempC, p));
        return tauBase / factor;
    }

    /** Nivel de aislamiento que aporta un bloque de ErosionFlow. */
    public static Nivel nivelDeBloque(String bloqueId) {
        return Nivel.porBloque(bloqueId);
    }

    /** Cuánto reduce la pérdida respecto a sin aislamiento (0..1), para documentar/capturas. */
    public static double retencion(Nivel nivel, Parametros p) {
        return 1.0 - perdidaBase(nivel, p);
    }
}
