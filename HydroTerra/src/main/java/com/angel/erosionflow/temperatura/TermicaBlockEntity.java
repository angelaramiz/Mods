package com.angel.erosionflow.temperatura;

/**
 * Implementado por los BlockEntity que guardan su propia temperatura en NBT
 * (H3-F1), p. ej. el tanque básico de fluidos o, más adelante, el crisol.
 */
public interface TermicaBlockEntity {
    DatosTermicos datosTermicos();
}
