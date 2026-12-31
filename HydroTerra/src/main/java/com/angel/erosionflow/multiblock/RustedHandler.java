package com.angel.erosionflow.multiblock;

import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;

/**
 * Vista con caudal a mitad para ferretería oxidada: lo disponible y lo
 * que entra/sale se cuentan a la mitad (la otra mitad "se queda pegada").
 * En limpio delega tal cual. Testeable sin mundo.
 */
final class RustedHandler implements IFluidHandler {
    private final FluidTank tank;
    private final java.util.function.BooleanSupplier rusted;

    RustedHandler(FluidTank tank, java.util.function.BooleanSupplier rusted) {
        this.tank = tank;
        this.rusted = rusted;
    }

    private int rate(int amount) {
        return rusted.getAsBoolean() ? amount / 2 : amount;
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        return this.tank.getFluidInTank(tank);
    }

    @Override
    public int getTankCapacity(int tank) {
        return this.tank.getTankCapacity(tank);
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return this.tank.isFluidValid(tank, stack);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty()) return 0;
        // Sin tag (contrato NBT del mod: identidad por fluido).
        return tank.fill(new FluidStack(resource.getFluid(), rate(resource.getAmount())), action);
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource.isEmpty()) return FluidStack.EMPTY;
        return tank.drain(new FluidStack(resource.getFluid(), rate(resource.getAmount())), action);
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        return tank.drain(rate(maxDrain), action);
    }
}
