package com.angel.erosionflow.cobre;

/** Tiers de marco estructural (H18-F5): madera (dato mínimo para H7-F7/H2) y cobre. */
public enum TierMarco {
    MADERA, COBRE;

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
