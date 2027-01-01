package com.angel.erosionflow.temperatura;

/**
 * Estado visual de temperatura (H3-F2). Cada estado tiene palabra propia
 * (clave de traducción) y color para el tooltip y Jade.
 */
public enum EstadoTermico {
    FRIO("frio", 0x5B8DB8),
    TIBIO("tibio", 0x4E9A5B),
    CALIENTE("caliente", 0xD9A21B),
    AL_ROJO("al_rojo", 0xE0602A),
    FUNDIDO("fundido", 0xF2C21B);

    private final String clave;
    private final int color;

    EstadoTermico(String clave, int color) {
        this.clave = clave;
        this.color = color;
    }

    /** Sufijo de la clave de traducción: {@code estado.erosionflow.<clave>}. */
    public String clave() {
        return clave;
    }

    public String translationKey() {
        return "estado.erosionflow." + clave;
    }

    /** Color ARGB opaco para componentes de texto. */
    public int color() {
        return 0xFF000000 | color;
    }

    /** Índice 0..4 para sincronización/rendimiento. */
    public int indice() {
        return ordinal();
    }

    public static EstadoTermico porIndice(int i) {
        EstadoTermico[] v = values();
        if (i < 0 || i >= v.length) return FRIO;
        return v[i];
    }
}
