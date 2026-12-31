package com.angel.erosionflow.fluid;

import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;

/**
 * Tanque operable a mano y por Jade: puertos, tanque básico y bomba lo
 * implementan. La capability la expone cada bloque a su manera; esto es
 * acceso directo + interacción con cubetas.
 */
public interface BucketTank {
    int fill(FluidStack stack, FluidAction action);

    FluidStack drain(int max, FluidAction action);

    FluidStack stored();

    int capacity();
}
