package com.angel.erosionflow.materiales;

/**
 * Naturaleza del material en la tabla común (H1-F1).
 *
 * <p>La distinción {@link #MENA} / {@link #METAL_ELABORADO} es la que usará
 * H3 (temperatura): la mena en lava se convierte en escoria, mientras que
 * solo el metal ya elaborado (y sus formas derivadas) se funde.</p>
 */
public enum TipoMaterial {
    /** Mena o mineral bruto: en lava se convierte en escoria, no se funde como metal. */
    MENA("mena"),
    /** Metal ya elaborado (refinado o aleación): puede fundirse. */
    METAL_ELABORADO("metal ya elaborado"),
    /** Material no metálico (piedra, arcilla, refractarios, carbono). */
    NO_METAL("no metal");

    private final String etiqueta;

    TipoMaterial(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }

    public boolean esMena() {
        return this == MENA;
    }

    public boolean esMetalElaborado() {
        return this == METAL_ELABORADO;
    }
}
