package com.angel.erosionflow.temperatura;

/**
 * Curva de temperatura de la lava por profundidad (H3-F2 la adelanta para
 * Jade y H3-F3/F6 la completan con configuración y conversiones).
 *
 * <p>Única función que calcula la curva; ningún otro sitio duplica valores:</p>
 * <pre>
 *   x = limitar((alturaSuperficie − y) / (alturaSuperficie − alturaBedrock), 0, 1)
 *   T(y) = Ts + (Tb − Ts) · x^exponente
 * </pre>
 * Por defecto: 1,200 °C en y ≥ 63, ~1,245 °C en y=0, ~1,538 °C en y=−40 y
 * 2,000 °C en y ≤ −64 (bedrock).
 */
public final class TemperaturaLava {

    private TemperaturaLava() {}

    public record Parametros(
            double tempSuperficieC,
            double tempBedrockC,
            int alturaSuperficie,
            int alturaBedrock,
            double exponente) {

        public Parametros seguros() {
            double ts = Double.isFinite(tempSuperficieC) ? tempSuperficieC : 1200.0;
            double tb = Double.isFinite(tempBedrockC) ? tempBedrockC : 2000.0;
            int as = alturaSuperficie;
            int ab = alturaBedrock;
            double exp = Double.isFinite(exponente) ? exponente : 4.11;
            if (ab >= as) {
                as = 63;
                ab = -64;
            }
            return new Parametros(ts, tb, as, ab, Math.max(0.1, Math.min(20.0, exp)));
        }
    }

    public static final Parametros POR_DEFECTO = new Parametros(1200.0, 2000.0, 63, -64, 4.11);

    public static Parametros parametrosActivos() {
        try {
            return new Parametros(
                    com.angel.erosionflow.config.EFConfig.LAVA_TEMP_SUPERFICIE_C.get(),
                    com.angel.erosionflow.config.EFConfig.LAVA_TEMP_BEDROCK_C.get(),
                    com.angel.erosionflow.config.EFConfig.LAVA_ALTURA_SUPERFICIE.get(),
                    com.angel.erosionflow.config.EFConfig.LAVA_ALTURA_BEDROCK.get(),
                    com.angel.erosionflow.config.EFConfig.LAVA_EXPONENTE.get()).seguros();
        } catch (RuntimeException | LinkageError sinConfigCargada) {
            return POR_DEFECTO;
        }
    }

    public static double temperatura(int y) {
        return temperatura(y, parametrosActivos());
    }

    public static double temperatura(int y, Parametros p) {
        Parametros q = p == null ? POR_DEFECTO : p.seguros();
        double rango = q.alturaSuperficie() - q.alturaBedrock();
        double x = rango <= 0 ? 1.0 : (q.alturaSuperficie() - y) / rango;
        x = Math.max(0.0, Math.min(1.0, x));
        return q.tempSuperficieC() + (q.tempBedrockC() - q.tempSuperficieC()) * Math.pow(x, q.exponente());
    }

    public static double temperatura(double y) {
        return temperatura((int) Math.floor(y));
    }
}
