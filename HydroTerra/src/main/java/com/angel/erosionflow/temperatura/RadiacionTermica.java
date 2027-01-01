package com.angel.erosionflow.temperatura;

import java.util.List;

/** Daño por calor radiante y protecciones (H3-F9). */
public final class RadiacionTermica {
    private RadiacionTermica() {}

    public static final int RADIO_BLOQUES = 4;
    public static final double CAP_POR_SEGUNDO = 4.0;
    public static final double UMBRAL_FUENTE_C = 150.0;

    public enum Prenda {
        NINGUNA(0.0, "ninguna"),
        DELANTAL(0.25, "leather_apron"),
        AISLADO(0.50, "insulated_suit"),
        TERMICO(0.80, "thermal_suit");
        private final double reduccion;
        private final String itemId;
        Prenda(double reduccion, String itemId) { this.reduccion = reduccion; this.itemId = itemId; }
        public double reduccion() { return reduccion; }
        public String itemId() { return itemId; }
        public static Prenda porItem(String id) {
            if (id == null) return NINGUNA;
            for (Prenda p : values()) if (p != NINGUNA && p.itemId.equals(id)) return p;
            return NINGUNA;
        }
    }

    public static double factorMuro(Aislamiento.Nivel nivel) {
        if (nivel == null) return 0.0;
        return switch (nivel) {
            case NINGUNO -> 0.0;
            case NIVEL_1 -> 0.25;
            case NIVEL_2 -> 0.10;
            case NIVEL_3 -> 0.0;
        };
    }

    public static double danioBase(double fuenteC, int distancia) {
        if (!Double.isFinite(fuenteC) || fuenteC <= UMBRAL_FUENTE_C) return 0.0;
        if (distancia <= 0 || distancia > RADIO_BLOQUES) return 0.0;
        return ((fuenteC - UMBRAL_FUENTE_C) / 300.0) / (distancia * distancia);
    }

    public static double danioFinal(double fuenteC, int distancia, boolean hayMuro,
                                    Aislamiento.Nivel nivelMuro, Prenda prenda,
                                    boolean creativo, boolean espectador, boolean resistenciaFuego) {
        if (creativo || espectador || resistenciaFuego) return 0.0;
        double base = danioBase(fuenteC, distancia);
        if (base <= 0) return 0.0;
        if (hayMuro) {
            base *= factorMuro(nivelMuro);
        }
        if (prenda == null) prenda = Prenda.NINGUNA;
        base *= (1.0 - prenda.reduccion());
        return Math.min(CAP_POR_SEGUNDO, Math.max(0.0, base));
    }

    public static double danioFinal(double fuenteC, int distancia) {
        return danioFinal(fuenteC, distancia, false, null, Prenda.NINGUNA, false, false, false);
    }

    /** Suma de varias fuentes con tope común por segundo. */
    public static double sumarFuentes(List<Double> danios) {
        if (danios == null) return 0.0;
        double total = 0;
        for (Double d : danios) {
            if (d != null && d > 0) total += d;
            if (total >= CAP_POR_SEGUNDO) return CAP_POR_SEGUNDO;
        }
        return Math.min(CAP_POR_SEGUNDO, total);
    }
}
