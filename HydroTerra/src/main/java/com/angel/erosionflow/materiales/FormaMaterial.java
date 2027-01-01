package com.angel.erosionflow.materiales;

/**
 * Forma concreta en la que un ítem o bloque del juego presenta un material.
 *
 * <p>Un mismo material (por ejemplo hierro) aparece como {@link #MENA} en
 * {@code minecraft:iron_ore}, como {@link #POLVO} en
 * {@code erosionflow:iron_powder} y como {@link #LINGOTE} o {@link #BLOQUE}
 * en sus formas ya elaboradas. Solo las formas elaboradas
 * ({@link #esMetalElaborado()}) son fundibles directamente; la mena
 * ({@link #esMena()}) en lava da escoria (regla de H3).</p>
 */
public enum FormaMaterial {
    MENA("mena"),
    POLVO("polvo"),
    LINGOTE("lingote"),
    BLOQUE("bloque"),
    LAMINA("lámina"),
    /** Metal nativo (p. ej. cobre nativo): no es metal elaborado; la lava lo vuelve escoria. */
    METAL_NATIVO("metal nativo"),
    /** Marco estructural de metal (p. ej. marco de cobre, 4 lingotes equivalentes). */
    MARCO("marco"),
    NO_METAL("no metal");

    private final String etiqueta;

    FormaMaterial(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }

    /** La mena en lava se convierte en escoria (H3). */
    public boolean esMena() {
        return this == MENA;
    }

    /** Metal ya elaborado en forma apta para fusión (lingote, bloque, lámina). */
    public boolean esMetalElaborado() {
        return this == LINGOTE || this == BLOQUE || this == LAMINA;
    }

    public boolean esMetalNativo() {
        return this == METAL_NATIVO;
    }

    public boolean esMarco() {
        return this == MARCO;
    }

    /** Alias explícito para H3: solo estas formas se funden como metal. */
    public boolean fundible() {
        return esMetalElaborado();
    }
}
