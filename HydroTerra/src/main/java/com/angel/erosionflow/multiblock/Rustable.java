package com.angel.erosionflow.multiblock;

/**
 * Ferretería oxidable (puertos, tanque, bomba de agua): la lluvia ácida
 * sin techo la oxida y a tope rinde a mitad de caudal hasta limpiarla
 * a mano con 1 lingote de hierro/cobre.
 */
public interface Rustable {
    /** Puntos de óxido entre mantenimientos. */
    int RUST_MAX = 64;

    boolean isRusted();
}
