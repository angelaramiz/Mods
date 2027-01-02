package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.Material;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * H3-F12 «Brillo térmico continuo»: escala pura de color, alfa y nombres de
 * temperatura. Sin dependencias de Minecraft para poder probarla en JUnit.
 *
 * <p>La tabla de diseño (400–1538 °C) es la del despacho de H3-F12. Hierro y
 * acero usan la temperatura real directamente. Los demás metales elaborados
 * escalan su rango [inicio, fusión] al tramo [500, 1538] °C de la tabla según
 * su propio {@code fusionMaxC}. Los líquidos, la lava y los materiales no
 * metálicos usan la temperatura real absoluta.</p>
 *
 * <p>No modifica {@link EstadoTermico}: ese enum sigue siendo el estado
 * mecánico (daño, protección y fusión).</p>
 */
public final class EscalaBrilloTermico {

    private EscalaBrilloTermico() {}

    /** Un punto exacto de la tabla de diseño. */
    public record Punto(double tempC, int r, int g, int b, int alfa) {}

    /** Muestra de color calculada para una temperatura equivalente. */
    public record Muestra(int r, int g, int b, int alfa) {
        public int rgb() {
            return (r << 16) | (g << 8) | b;
        }

        public int argb() {
            return (alfa << 24) | rgb();
        }
    }

    /** Tramos de nombre/color de texto de C6. */
    public enum Tramo {
        FRIO("frio"),
        TIBIO("tibio"),
        CALIENTE("caliente"),
        ROJO_INCIPIENTE("rojo_incipiente"),
        ROJO_OSCURO("rojo_oscuro"),
        ROJO_CEREZA("rojo_cereza"),
        ROJO_CEREZA_VIVO("rojo_cereza_vivo"),
        NARANJA("naranja"),
        AMARILLO("amarillo"),
        BLANCO_CALIDO("blanco_calido"),
        BLANCO("blanco");

        private final String clave;

        Tramo(String clave) {
            this.clave = clave;
        }

        public String clave() {
            return clave;
        }

        public String translationKey() {
            return "estado.erosionflow." + clave;
        }
    }

    /** Temperaturas de la tabla, en °C. */
    private static final double[] T = {
            400, 500, 525, 550, 600, 650, 700, 750, 800, 850, 900,
            950, 1000, 1050, 1100, 1200, 1300, 1350, 1450, 1500, 1538
    };
    private static final int[] R = {
            122, 122, 122, 156, 184, 204, 220, 231, 240, 247, 252,
            255, 255, 255, 255, 255, 255, 255, 255, 255, 255
    };
    private static final int[] G = {
            16, 16, 16, 24, 33, 43, 55, 69, 83, 99, 114,
            129, 145, 161, 179, 202, 227, 235, 245, 249, 252
    };
    private static final int[] B = {
            8, 8, 8, 13, 18, 20, 23, 25, 28, 32, 36,
            40, 48, 55, 66, 92, 156, 178, 215, 233, 244
    };
    private static final int[] A = {
            0, 0, 15, 31, 46, 64, 82, 99, 115, 130, 143,
            156, 168, 179, 189, 201, 212, 217, 224, 230, 232
    };

    public static final double T_INICIO_TABLA = 400.0;
    public static final double T_ALFA_CERO = 500.0;
    public static final double T_VISIBLE = 525.0;
    public static final double T_MAX_TABLA = 1538.0;
    public static final double T_FIN_ESCALA = 1538.0;
    public static final double INICIO_ALTO = 500.0;
    public static final double INICIO_MINIMO = 151.0;
    public static final double ALFA_MAXIMO = 232.0;

    private static final List<Punto> PUNTOS;
    static {
        List<Punto> l = new ArrayList<>(T.length);
        for (int i = 0; i < T.length; i++) l.add(new Punto(T[i], R[i], G[i], B[i], A[i]));
        PUNTOS = Collections.unmodifiableList(l);
    }

    /** Copia inmutable de la tabla de diseño (para pruebas y documentación). */
    public static List<Punto> tabla() {
        return PUNTOS;
    }

    // ------------------------------------------------------------------
    // Escalado por metal
    // ------------------------------------------------------------------

    /** ¿El material usa la tabla real tal cual (no escalada)? */
    public static boolean usaTablaReal(Material m) {
        if (m == null || !m.esMetalElaborado()) return true;
        String id = m.id();
        return "iron".equals(id) || "steel".equals(id);
    }

    /** Metal elaborado distinto de hierro/acero con rango escalado a su fusión. */
    public static boolean esEscalado(Material m) {
        if (m == null || !m.esMetalElaborado() || usaTablaReal(m)) return false;
        return Double.isFinite(m.fusionMaxC()) && m.fusionMaxC() > 0.0;
    }

    /** Inicio de la escala para un metal; 500 °C si funde por encima de 700 °C. */
    public static double inicioEscala(double fusionMaxC) {
        if (!Double.isFinite(fusionMaxC) || fusionMaxC <= 0.0) return INICIO_ALTO;
        if (fusionMaxC > 700.0) return INICIO_ALTO;
        return Math.max(INICIO_MINIMO, 0.75 * fusionMaxC);
    }

    /**
     * Temperatura equivalente en la tabla para el color/brillo. Para metales
     * no escalados devuelve la temperatura real. Para T ≤ S devuelve T (sin
     * brillo, y conserva frío/tibio/caliente reales); para T ≥ M limita a
     * 1538 °C.
     */
    public static double temperaturaEquivalente(double tempC, Material m) {
        if (!Double.isFinite(tempC)) return ModeloTemperatura.AMBIENTE_C;
        if (!esEscalado(m)) return tempC;
        double M = m.fusionMaxC();
        double S = inicioEscala(M);
        if (tempC <= S) return tempC;
        if (tempC >= M || M <= S) return T_FIN_ESCALA;
        return INICIO_ALTO + (tempC - S) / (M - S) * (T_FIN_ESCALA - INICIO_ALTO);
    }

    /** Umbral visible (equivalente a 525 °C de la tabla) para un material. */
    public static double umbralVisible(double fusionMaxC, boolean escalado) {
        if (!escalado) return T_VISIBLE;
        double M = Double.isFinite(fusionMaxC) && fusionMaxC > 0.0 ? fusionMaxC : T_FIN_ESCALA;
        double S = inicioEscala(M);
        if (M <= S) return S;
        return S + (25.0 / 1038.0) * (M - S);
    }

    // ------------------------------------------------------------------
    // Color y alfa
    // ------------------------------------------------------------------

    /** Muestra para una temperatura equivalente ya en la escala de la tabla. */
    public static Muestra muestraEnTabla(double teq) {
        if (!Double.isFinite(teq) || teq <= T[0]) {
            return new Muestra(R[0], G[0], B[0], A[0]);
        }
        if (teq >= T_MAX_TABLA) {
            int n = T.length - 1;
            return new Muestra(R[n], G[n], B[n], A[n]);
        }
        int i = 0;
        while (i < T.length - 2 && teq >= T[i + 1]) i++;
        double t0 = T[i], t1 = T[i + 1];
        double f = (teq - t0) / (t1 - t0);
        return new Muestra(
                (int) Math.round(R[i] + (R[i + 1] - R[i]) * f),
                (int) Math.round(G[i] + (G[i + 1] - G[i]) * f),
                (int) Math.round(B[i] + (B[i + 1] - B[i]) * f),
                (int) Math.round(A[i] + (A[i + 1] - A[i]) * f));
    }

    /** Muestra RGB+alfa para la temperatura real y el material dados. */
    public static Muestra muestra(double tempC, Material m) {
        return muestraEnTabla(temperaturaEquivalente(tempC, m));
    }

    /** Entero ARGB empaquetado para el render (sin asignar objetos). */
    public static int argb(double tempC, Material m) {
        double teq = temperaturaEquivalente(tempC, m);
        if (!Double.isFinite(teq) || teq <= T_ALFA_CERO) return 0;
        if (teq >= T_MAX_TABLA) {
            int n = T.length - 1;
            return (A[n] << 24) | (R[n] << 16) | (G[n] << 8) | B[n];
        }
        int i = 0;
        while (i < T.length - 2 && teq >= T[i + 1]) i++;
        double t0 = T[i], t1 = T[i + 1];
        double f = (teq - t0) / (t1 - t0);
        int r = (int) Math.round(R[i] + (R[i + 1] - R[i]) * f);
        int g = (int) Math.round(G[i] + (G[i + 1] - G[i]) * f);
        int b = (int) Math.round(B[i] + (B[i + 1] - B[i]) * f);
        int a = (int) Math.round(A[i] + (A[i + 1] - A[i]) * f);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** RGB (0xRRGGBB) para ítems; 0 si no brilla (frío). */
    public static int tinteItemRgb(double tempC, Material m) {
        int argb = argb(tempC, m);
        if (((argb >>> 24) & 0xFF) == 0) return 0;
        return argb & 0xFFFFFF;
    }

    /** Nivel de luz opcional 0..maxNivel; crece con el brillo (alfa). */
    public static int nivelLuz(double tempC, Material m, int maxNivel) {
        if (maxNivel <= 0) return 0;
        int tope = Math.min(15, maxNivel);
        int argb = argb(tempC, m);
        int a = (argb >>> 24) & 0xFF;
        if (a <= 0) return 0;
        double f = Math.min(1.0, a / ALFA_MAXIMO);
        return Math.max(1, (int) Math.round(tope * f));
    }

    // ------------------------------------------------------------------
    // v0.2.2: escala térmica del metal (líquido, parcial y sólido)
    // ------------------------------------------------------------------

    /**
     * Tope visual de la tabla para metal incandescente. La tabla H3-F12
     * original termina en blanco (255,252,244) a 1538 °C; para metal eso se
     * veía como un tile blanco y un brillo inicial "blanco con manchas".
     * El metal usa la MISMA tabla pero comprimida en su tramo alto: a la
     * temperatura de fusión le corresponde el naranja-amarillo de 1200 °C de
     * la tabla (255,202,92) y el exceso de recarga (hasta +150 °C) lleva de
     * forma continua al amarillo anaranjado de 1245 °C (255,213,121). Nunca
     * se llega al blanco.
     */
    public static final double T_METAL_INICIO_COMPRESION = 800.0;
    public static final double T_METAL_FUSION = 1200.0;
    public static final double T_METAL_EXTRA_MAX = 45.0;
    public static final double RECARGA_REFERENCIA_C = 150.0;
    /** Alfa de la tabla en 1200 °C (se renormaliza a {@link #ALFA_METAL_MAXIMO} en fusión). */
    private static final double ALFA_TABLA_FUSION = 201.0;
    /**
     * Alfa máximo de la capa emisiva de metal (240/255 ≈ 94 %): en el solidus
     * el sólido queda casi tan cubierto como el líquido opaco, sin salto de
     * luminancia ni de día ni de noche.
     */
    public static final int ALFA_METAL_MAXIMO = 240;

    /**
     * Temperatura visual (en la tabla H3-F12) para metal. Reutiliza
     * {@link #temperaturaEquivalente(double, Material)} y comprime de forma
     * lineal y continua el tramo [800, 1538] a [800, 1200]; por encima de la
     * temperatura máxima de fusión suma hasta +45 °C equivalentes según la
     * recarga (150 °C de referencia). Monótona y continua en todo el rango:
     * el mismo valor alimenta el líquido, el metal parcial y el sólido.
     */
    public static double temperaturaVisualMetal(double tempC, Material m) {
        if (!Double.isFinite(tempC)) return ModeloTemperatura.AMBIENTE_C;
        double teq = temperaturaEquivalente(tempC, m);
        double visual;
        if (teq <= T_METAL_INICIO_COMPRESION) {
            visual = teq;
        } else {
            double f = Math.min(1.0, (teq - T_METAL_INICIO_COMPRESION)
                    / (T_FIN_ESCALA - T_METAL_INICIO_COMPRESION));
            visual = T_METAL_INICIO_COMPRESION
                    + f * (T_METAL_FUSION - T_METAL_INICIO_COMPRESION);
        }
        if (m != null && m.esMetalElaborado()) {
            double exceso = tempC - m.fusionMaxC();
            if (exceso > 0.0) {
                visual += Math.min(1.0, exceso / RECARGA_REFERENCIA_C) * T_METAL_EXTRA_MAX;
            }
        }
        return Math.min(T_METAL_FUSION + T_METAL_EXTRA_MAX, visual);
    }

    /**
     * Muestra RGB+alfa de metal (misma tabla que H3-F12, evaluada en la
     * temperatura visual de {@link #temperaturaVisualMetal}). El alfa se
     * renormaliza para llegar a {@link #ALFA_MAXIMO} ya en la temperatura de
     * fusión, de modo que el sólido recién formado conserva la cobertura del
     * líquido y luego la va perdiendo de forma continua al enfriarse.
     */
    public static Muestra muestraMetal(double tempC, Material m) {
        Muestra base = muestraEnTabla(temperaturaVisualMetal(tempC, m));
        int alfa = base.alfa() <= 0 ? 0 : (int) Math.round(Math.min(ALFA_METAL_MAXIMO,
                base.alfa() * (ALFA_METAL_MAXIMO / ALFA_TABLA_FUSION)));
        return new Muestra(base.r(), base.g(), base.b(), alfa);
    }

    /** ARGB empaquetado de {@link #muestraMetal} (alfa 0 = sin emisión). */
    public static int argbMetal(double tempC, Material m) {
        Muestra s = muestraMetal(tempC, m);
        return (s.alfa() << 24) | (s.r() << 16) | (s.g() << 8) | s.b();
    }

    // ------------------------------------------------------------------
    // Nombres (tramos)
    // ------------------------------------------------------------------

    /** Tramo de nombre para una temperatura equivalente ya en la escala de la tabla (absoluta). */
    public static Tramo tramoEnTabla(double t) {
        if (!Double.isFinite(t)) t = ModeloTemperatura.AMBIENTE_C;
        if (t <= ModeloTemperatura.SEGURO_C) return Tramo.FRIO;
        if (t <= ModeloTemperatura.UMBRAL_TIBIO_C) return Tramo.TIBIO;
        if (t < 525.0) return Tramo.CALIENTE;
        if (t < 550.0) return Tramo.ROJO_INCIPIENTE;
        if (t < 700.0) return Tramo.ROJO_OSCURO;
        if (t < 800.0) return Tramo.ROJO_CEREZA;
        if (t < 950.0) return Tramo.ROJO_CEREZA_VIVO;
        if (t < 1100.0) return Tramo.NARANJA;
        if (t < 1300.0) return Tramo.AMARILLO;
        if (t < 1450.0) return Tramo.BLANCO_CALIDO;
        return Tramo.BLANCO;
    }

    /** Tramo para temperatura real absoluta (lava, fluidos, líquidos, no metales). */
    public static Tramo tramoAbsoluto(double tempC) {
        return tramoEnTabla(Double.isFinite(tempC) ? tempC : ModeloTemperatura.AMBIENTE_C);
    }

    /**
     * Tramo para un metal sólido: hierro/acero usan la tabla real; los demás
     * metales escalan con el mismo Teq del render; no metales/líquidos usan
     * temperatura absoluta.
     */
    public static Tramo tramo(double tempC, Material m) {
        if (!Double.isFinite(tempC)) return Tramo.FRIO;
        if (esEscalado(m)) {
            return tramoEnTabla(temperaturaEquivalente(tempC, m));
        }
        return tramoEnTabla(tempC);
    }

    /** Color RGB de texto aclarado lo necesario para leerse sobre fondo oscuro. */
    public static int colorTexto(Tramo tramo) {
        if (tramo == null) return 0xE0E0E0;
        return switch (tramo) {
            case FRIO -> 0x5B8DB8;
            case TIBIO -> 0x4E9A5B;
            case CALIENTE -> 0xD9A21B;
            case ROJO_INCIPIENTE -> aclarar(122, 16, 8);
            case ROJO_OSCURO -> aclarar(156, 24, 13);
            case ROJO_CEREZA -> aclarar(220, 55, 23);
            case ROJO_CEREZA_VIVO -> aclarar(240, 83, 28);
            case NARANJA -> aclarar(255, 129, 40);
            case AMARILLO -> aclarar(255, 179, 66);
            case BLANCO_CALIDO -> aclarar(255, 227, 156);
            case BLANCO -> aclarar(255, 245, 215);
        };
    }

    /** ARGB opaco del texto. */
    public static int colorTextoArgb(Tramo tramo) {
        return 0xFF000000 | colorTexto(tramo);
    }

    /** Aclara mezclando con blanco hasta una luminancia mínima legible (~0.55). */
    static int aclarar(int r, int g, int b) {
        double lum = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0;
        double min = 0.55;
        if (lum >= min) return (r << 16) | (g << 8) | b;
        double f = (min - lum) / (1.0 - lum);
        int rr = (int) Math.round(r + (255 - r) * f);
        int gg = (int) Math.round(g + (255 - g) * f);
        int bb = (int) Math.round(b + (255 - b) * f);
        return (Math.min(255, rr) << 16) | (Math.min(255, gg) << 8) | Math.min(255, bb);
    }
}
