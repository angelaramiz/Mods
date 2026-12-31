package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.BootstrapTest;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.junit.Test;

import static org.junit.Assert.*;

/** El óxido parte el caudal a la mitad (simulado y real, coherentes). */
public class RustedHandlerTest extends BootstrapTest {

    private static FluidTank lleno() {
        FluidTank t = new FluidTank(3000);
        t.fill(new FluidStack(Fluids.WATER, 3000), IFluidHandler.FluidAction.EXECUTE);
        return t;
    }

    @Test
    public void limpio_delegaTalCual() {
        RustedHandler h = new RustedHandler(lleno(), () -> false);
        assertEquals(3000, h.drain(3000, IFluidHandler.FluidAction.SIMULATE).getAmount());
        assertEquals(1000, h.drain(new FluidStack(Fluids.WATER, 1000),
                IFluidHandler.FluidAction.EXECUTE).getAmount());
        assertEquals(500, h.fill(new FluidStack(Fluids.WATER, 500),
                IFluidHandler.FluidAction.EXECUTE));
    }

    @Test
    public void oxidado_mitad() {
        FluidTank t = lleno();
        RustedHandler h = new RustedHandler(t, () -> true);
        assertEquals(1500, h.drain(3000, IFluidHandler.FluidAction.SIMULATE).getAmount());
        assertEquals(500, h.drain(new FluidStack(Fluids.WATER, 1000),
                IFluidHandler.FluidAction.EXECUTE).getAmount());
        assertEquals(2500, t.getFluidAmount());
        FluidTank vacio = new FluidTank(3000);
        RustedHandler hw = new RustedHandler(vacio, () -> true);
        assertEquals(500, hw.fill(new FluidStack(Fluids.WATER, 1000),
                IFluidHandler.FluidAction.EXECUTE));
        assertEquals(500, vacio.getFluidAmount());
    }

    @Test
    public void otroFluido_noToca() {
        FluidTank lava = new FluidTank(3000);
        lava.fill(new FluidStack(net.minecraft.world.level.material.Fluids.LAVA, 3000),
                IFluidHandler.FluidAction.EXECUTE);
        RustedHandler h = new RustedHandler(lava, () -> true);
        assertEquals(1500, h.drain(3000, IFluidHandler.FluidAction.SIMULATE).getAmount());
        assertEquals(3000, lava.getFluidAmount());
    }
}
