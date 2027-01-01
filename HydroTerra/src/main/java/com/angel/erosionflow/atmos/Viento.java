package com.angel.erosionflow.atmos;

import net.minecraft.server.level.ServerLevel;

/**
 * Viento simple por dimensión (H6-F2): dirección y fuerza que cambian
 * gradualmente con el tiempo de juego. Sin viento fijado es determinista a
 * partir de la semilla y el tick (reproducible al recargar); un operador
 * puede fijarlo con {@code /erosionflow viento fijar}.
 */
public final class Viento {
    private Viento() {}

    public record Datos(float anguloRad, float fuerza, boolean fijo) {
        public double dx() { return Math.cos(anguloRad); }
        public double dz() { return Math.sin(anguloRad); }
        public double grados() {
            double g = Math.toDegrees(anguloRad) % 360.0;
            return g < 0 ? g + 360.0 : g;
        }
    }

    /** Transición lenta: giro base de ~0.00003 rad/tick (~4 días por vuelta). */
    static final double GIRO_POR_TICK = 0.00003;
    static final double OSCILACION_ANGULO = 0.75;
    static final double OSCILACION_ANGULO_FREC = 0.00007;
    static final double FUERZA_MEDIA = 0.55;
    static final double FUERZA_AMPLITUD = 0.30;
    static final double OSCILACION_FUERZA_FREC = 0.000045;

    /** Viento reproducible para una semilla y un tick de juego. */
    public static Datos para(long semilla, long gameTick) {
        double fase = (semilla & 0xFFFFL) / 65536.0 * Math.PI * 2.0;
        double fase2 = ((semilla >>> 16) & 0xFFFFL) / 65536.0 * Math.PI * 2.0;
        double angulo = fase + gameTick * GIRO_POR_TICK
                + OSCILACION_ANGULO * Math.sin(gameTick * OSCILACION_ANGULO_FREC + fase2);
        double fuerza = FUERZA_MEDIA
                + FUERZA_AMPLITUD * Math.sin(gameTick * OSCILACION_FUERZA_FREC + fase);
        fuerza = Math.max(0.05, Math.min(1.0, fuerza));
        return new Datos((float) angulo, (float) fuerza, false);
    }

    /** Viento fijado por operador (dirección en grados, fuerza 0..1). */
    public static Datos fijo(float grados, float fuerza) {
        float f = Math.max(0.0f, Math.min(1.0f, fuerza));
        return new Datos((float) Math.toRadians(grados), f, true);
    }

    /** Viento activo en una dimensión (fijo si el operador lo fijó; si no, determinista). */
    public static Datos de(ServerLevel level) {
        AtmosphereStorage st = AtmosphereStorage.existing(level);
        if (st != null && st.vientoFijo()) {
            return new Datos(st.vientoAngulo(), st.vientoFuerza(), true);
        }
        long dimSeed = level.dimension().location().toString().hashCode() & 0xFFFFFFFFL;
        long semilla = level.getSeed() ^ (dimSeed * 0x9E3779B97F4A7C15L);
        return para(semilla, level.getGameTime());
    }

    /** Punto cardinal aproximado para comandos («E», «S», «O», «N»). */
    public static String cardinal(double grados) {
        double g = ((grados % 360.0) + 360.0) % 360.0;
        if (g < 22.5 || g >= 337.5) return "E";
        if (g < 67.5) return "SE";
        if (g < 112.5) return "S";
        if (g < 157.5) return "SO";
        if (g < 202.5) return "O";
        if (g < 247.5) return "NO";
        if (g < 292.5) return "N";
        return "NE";
    }
}
