package com.angel.erosionflow.cobre;

import net.minecraftforge.fluids.FluidStack;

/**
 * Fuente de metal fundido que un molde abierto puede vaciar manualmente
 * (H18-F1/F2): la implementan el crisol de H3 y el horno de arcilla.
 */
public interface FuenteFundido {
    /** Extrae hasta {@code maxMb} de fundido del material pedido, conservando mB. */
    FluidStack extraerFundido(String material, double maxMb, long ahora);

    /** Material del fundido actual (vacío si no hay). */
    default String materialFundido() {
        return "";
    }

    default boolean tieneFundido() {
        return false;
    }
}
