package com.angel.erosionflow.edad;

import java.util.Locale;

/**
 * Edades tecnológicas de ErosionFlow (H18-F1), en orden de avance.
 * La Edad del Cobre (Calcolítico) va entre la Edad de Piedra y la Edad del
 * Bronce. La era se guarda por jugador (no por bloque).
 */
public enum Era {
    PIEDRA("piedra"),
    COBRE("cobre"),
    BRONCE("bronce"),
    HIERRO("hierro"),
    PREINDUSTRIAL("preindustrial"),
    INDUSTRIAL("industrial"),
    ACERO("acero"),
    ELECTRICA("electrica"),
    PETROQUIMICA("petroquimica"),
    MODERNA("moderna");

    private final String id;

    Era(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public String translationKey() {
        return "era.erosionflow." + id;
    }

    /** {@code true} si esta era es igual o posterior a {@code otra}. */
    public boolean esAlMenos(Era otra) {
        return otra != null && ordinal() >= otra.ordinal();
    }

    public Era siguiente() {
        Era[] v = values();
        return ordinal() + 1 < v.length ? v[ordinal() + 1] : this;
    }

    public static Era porId(String id) {
        if (id == null) return PIEDRA;
        String norm = id.trim().toLowerCase(Locale.ROOT);
        for (Era e : values()) {
            if (e.id.equals(norm) || e.name().equalsIgnoreCase(norm)) return e;
        }
        return PIEDRA;
    }
}
