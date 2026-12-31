package com.angel.erosionflow.multiblock;

/**
 * Estado visible de limpieza de aire (bomba de aire standalone): qué gas
 * se está succionando y cuánto queda en el chunk. Transitorio, sin NBT.
 */
public interface ScrubStatus {
    /** Gas en limpieza ahora mismo; null si el aire está limpio. */
    com.angel.erosionflow.atmos.AtmosGas getScrubGas();

    /** Nivel restante del gas en el chunk; 0 si ninguno. */
    int getScrubLevel();
}
