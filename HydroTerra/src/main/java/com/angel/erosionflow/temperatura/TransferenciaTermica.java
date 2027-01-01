package com.angel.erosionflow.temperatura;

/**
 * Aproximación simple y limitada de conducción y radiación (H3-F4).
 * Sin simulación física completa: transferencias acotadas por intervalo,
 * coeficientes configurables y límites de distancia/saltos.
 */
public final class TransferenciaTermica {

    private TransferenciaTermica() {}

    public static final int RADIO_RADIACION_DEFECTO = 3;
    public static final int SALTOS_CONDUCCION_DEFECTO = 2;
    public static final int INTERVALO_DEFECTO_TICKS = 10;
    public static final double COEF_CONDUCCION_DEFECTO = 0.002;
    public static final double COEF_RADIACION_DEFECTO = 0.02;
    public static final double TEMP_MAXIMA_DEFECTO = 3000.0;

    public record Parametros(
            int radioRadiacion,
            int saltosConduccion,
            int intervaloTicks,
            double coeficienteConduccion,
            double coeficienteRadiacion,
            double temperaturaMaximaC) {

        public static final Parametros POR_DEFECTO = new Parametros(
                RADIO_RADIACION_DEFECTO, SALTOS_CONDUCCION_DEFECTO,
                INTERVALO_DEFECTO_TICKS, COEF_CONDUCCION_DEFECTO,
                COEF_RADIACION_DEFECTO, TEMP_MAXIMA_DEFECTO);

        public Parametros seguros() {
            int r = Math.max(0, Math.min(8, radioRadiacion));
            int s = Math.max(0, Math.min(8, saltosConduccion));
            int it = Math.max(1, Math.min(200, intervaloTicks));
            double cc = Double.isFinite(coeficienteConduccion) && coeficienteConduccion > 0
                    ? Math.min(0.25, coeficienteConduccion) : COEF_CONDUCCION_DEFECTO;
            double cr = Double.isFinite(coeficienteRadiacion) && coeficienteRadiacion >= 0
                    ? Math.min(0.5, coeficienteRadiacion) : COEF_RADIACION_DEFECTO;
            double tm = Double.isFinite(temperaturaMaximaC) && temperaturaMaximaC > 100
                    ? temperaturaMaximaC : TEMP_MAXIMA_DEFECTO;
            return new Parametros(r, s, it, cc, cr, tm);
        }
    }

    public static Parametros activos() {
        try {
            return new Parametros(
                    com.angel.erosionflow.config.EFConfig.RADIO_RADIACION.get(),
                    com.angel.erosionflow.config.EFConfig.SALTOS_CONDUCCION.get(),
                    com.angel.erosionflow.config.EFConfig.INTERVALO_CALOR_TICKS.get(),
                    com.angel.erosionflow.config.EFConfig.COEF_CONDUCCION.get(),
                    com.angel.erosionflow.config.EFConfig.COEF_RADIACION.get(),
                    com.angel.erosionflow.config.EFConfig.TEMP_MAXIMA_MOTOR_C.get()).seguros();
        } catch (RuntimeException | LinkageError sinConfig) {
            return Parametros.POR_DEFECTO;
        }
    }

    /**
     * Coeficiente de conducción entre dos materiales: crece con √(kA·kB)
     * y está acotado a 0.25 por intervalo. Cobre > hierro > ladrillo refractario.
     */
    public static double coeficienteConduccion(double kA, double kB, double coefBase) {
        double a = Double.isFinite(kA) && kA > 0 ? kA : 0.1;
        double b = Double.isFinite(kB) && kB > 0 ? kB : 0.1;
        double base = Double.isFinite(coefBase) && coefBase > 0 ? coefBase : COEF_CONDUCCION_DEFECTO;
        return Math.min(0.25, base * Math.sqrt(a * b));
    }

    public static double coeficienteConduccion(double kA, double kB) {
        return coeficienteConduccion(kA, kB, COEF_CONDUCCION_DEFECTO);
    }

    /**
     * Cantidad de calor (en °C) transferida del bloque A al B en un paso.
     * Positiva si A estaba más caliente (A cede). Nunca cruza temperaturas
     * y conserva la suma (A-paso, B+paso).
     */
    public static double transferencia(double tA, double tB, double kA, double kB, double factorIntervalo) {
        if (!Double.isFinite(tA) || !Double.isFinite(tB)) return 0.0;
        double diff = tA - tB;
        if (Math.abs(diff) < 0.01) return 0.0;
        double coef = coeficienteConduccion(kA, kB);
        if (Double.isFinite(factorIntervalo) && factorIntervalo > 0) {
            coef = Math.min(0.25, coef * factorIntervalo);
        }
        return diff * coef;
    }

    public static double transferencia(double tA, double tB, double kA, double kB) {
        return transferencia(tA, tB, kA, kB, 1.0);
    }

    /** Aplica una transferencia conservando la suma y sin temperaturas negativas. */
    public static double[] aplicarTransferencia(double tA, double tB, double kA, double kB,
                                                double factorIntervalo) {
        double d = transferencia(tA, tB, kA, kB, factorIntervalo);
        double nA = tA - d;
        double nB = tB + d;
        if (nA < 0) {
            nB -= -nA;
            nA = 0;
        }
        if (nB < 0) {
            nA -= -nB;
            nB = 0;
        }
        return new double[]{nA, nB};
    }

    /** Atenuación de radiación a distancia: 1/d² (1→1, 2→0.25, 3→1/9). */
    public static double atenuacionRadiacion(int distancia, int radioMax) {
        if (distancia <= 0 || distancia > radioMax) return 0.0;
        return 1.0 / (distancia * distancia);
    }

    public static double atenuacionRadiacion(int distancia) {
        return atenuacionRadiacion(distancia, RADIO_RADIACION_DEFECTO);
    }

    /**
     * Transferencia por radiación entre dos bloques activos. Cero si hay
     * muro sólido, si supera el radio máximo o si el receptor ya es más
     * caliente. El muro refractario puede reducir además con un factor.
     */
    public static double transferenciaRadiacion(double fuenteC, double receptorC, int distancia,
                                                boolean bloqueadaPorMuro, int radioMax,
                                                double coefRadiacion, double factorMuro) {
        if (bloqueadaPorMuro || fuenteC <= receptorC) return 0.0;
        double at = atenuacionRadiacion(distancia, radioMax);
        if (at <= 0.0) return 0.0;
        double coef = Double.isFinite(coefRadiacion) && coefRadiacion >= 0
                ? coefRadiacion : COEF_RADIACION_DEFECTO;
        double muro = Double.isFinite(factorMuro) ? Math.max(0.0, Math.min(1.0, factorMuro)) : 1.0;
        double delta = (fuenteC - receptorC) * coef * at * muro;
        return Math.min(delta, (fuenteC - receptorC) * 0.25);
    }

    public static double transferenciaRadiacion(double fuenteC, double receptorC, int distancia,
                                                boolean bloqueadaPorMuro) {
        return transferenciaRadiacion(fuenteC, receptorC, distancia, bloqueadaPorMuro,
                RADIO_RADIACION_DEFECTO, COEF_RADIACION_DEFECTO, 1.0);
    }

    /** Limita una temperatura al rango [ambiente, máximo] sin NaN. */
    public static double limitar(double tempC, double ambiente, double maxC) {
        if (!Double.isFinite(tempC)) return ambiente;
        double max = Double.isFinite(maxC) ? maxC : TEMP_MAXIMA_DEFECTO;
        if (max < ambiente) max = ambiente;
        return Math.max(ambiente, Math.min(max, tempC));
    }
}
