package com.angel.erosionflow.cobre;

/** Grado de una mena o de un mineral de cobre (H18-F1/F4): pobre, normal o rico. */
public enum Grado implements net.minecraft.util.StringRepresentable {
    POBRE("pobre", 72.0),
    NORMAL("normal", 144.0),
    RICO("rico", 216.0);

    private final String id;
    private final double mB;

    Grado(String id, double mB) {
        this.id = id;
        this.mB = mB;
    }

    public String id() {
        return id;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    /** Cobre fundido que rinde una pieza de este grado (conserva fracciones de 72 mB). */
    public double mB() {
        return mB;
    }

    public String translationKey() {
        return "grado.erosionflow." + id;
    }

    public static Grado porId(String s) {
        if (s == null) return NORMAL;
        for (Grado g : values()) if (g.id.equalsIgnoreCase(s) || g.name().equalsIgnoreCase(s)) return g;
        return NORMAL;
    }
}
