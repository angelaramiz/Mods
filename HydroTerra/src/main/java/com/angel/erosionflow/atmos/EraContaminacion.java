package com.angel.erosionflow.atmos;

/**
 * Era de cada pieza de contaminación (H6-F3). Las chimeneas llegan antes
 * (Edad del Hierro, H9) y los filtros después (preindustrial/industrial,
 * H10/H11). Se deja preparado el dato de era para el bloqueo por eras futuro;
 * mientras tanto las recetas exigen los materiales de su era (ladrillo
 * cocido, acero).
 */
public enum EraContaminacion {
    CHIMENEA_LADRILLO(9, "H9", "Edad del Hierro", 1.00f),
    CHIMENEA_ARCILLA(10, "H10", "Preindustrial", 1.15f),
    CHIMENEA_SILICE(11, "H11", "Primera Revolución Industrial", 1.25f),
    CHIMENEA_MAGNESITA(12, "H12", "Segunda Revolución Industrial", 1.35f),
    FILTRO_CENIZA(10, "H10", "Preindustrial", 1.0f),
    FILTRO_AZUFRE(11, "H11", "Primera Revolución Industrial", 1.0f);

    public final int orden;
    public final String codigo;
    public final String nombre;
    /** Multiplicador de dispersión de la variante de chimenea. */
    public final float factorDispersion;

    EraContaminacion(int orden, String codigo, String nombre, float factorDispersion) {
        this.orden = orden;
        this.codigo = codigo;
        this.nombre = nombre;
        this.factorDispersion = factorDispersion;
    }
}
