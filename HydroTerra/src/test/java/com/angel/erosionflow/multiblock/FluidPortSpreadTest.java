package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.BootstrapTest;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

/** Reparto de fluidos entre VARIOS puertos (entrada drena, salida rellena). */
public class FluidPortSpreadTest extends BootstrapTest {

    private static FluidTank tank(int capacity, FluidStack content) {
        FluidTank t = new FluidTank(capacity);
        if (content != null && !content.isEmpty()) t.fill(content, IFluidHandler.FluidAction.EXECUTE);
        return t;
    }

    private static FluidStack water(int mb) {
        return new FluidStack(Fluids.WATER, mb);
    }

    @Test
    public void disponible_sumaEntrePuertos() {
        var handlers = List.<IFluidHandler>of(
                tank(3000, water(150)), tank(3000, water(200)));
        assertEquals(350, ScaffoldFluidPortBlockEntity.availableIn(handlers, Fluids.WATER));
    }

    @Test
    public void hueco_sumaEntrePuertos() {
        var handlers = List.<IFluidHandler>of(
                tank(3000, water(2800)), tank(3000, water(100)));
        assertEquals(3100, ScaffoldFluidPortBlockEntity.spaceIn(handlers, Fluids.WATER));
    }

    @Test
    public void drena_repartidoEntreDosPuertos() {
        FluidTank a = tank(3000, water(150));
        FluidTank b = tank(3000, water(150));
        FluidStack got = ScaffoldFluidPortBlockEntity.drainHandlers(
                List.<IFluidHandler>of(a, b), water(250), IFluidHandler.FluidAction.EXECUTE);
        assertEquals(250, got.getAmount());
        assertEquals(0, a.getFluidAmount());
        assertEquals(50, b.getFluidAmount());
    }

    @Test
    public void rellena_repartidoEntreDosPuertos() {
        FluidTank a = tank(3000, water(2800));
        FluidTank b = tank(3000, null);
        int filled = ScaffoldFluidPortBlockEntity.fillHandlers(
                List.<IFluidHandler>of(a, b), water(500), IFluidHandler.FluidAction.EXECUTE);
        assertEquals(500, filled);
        assertEquals(3000, a.getFluidAmount());
        assertEquals(300, b.getFluidAmount());
    }

    @Test
    public void simulate_noConsume() {
        FluidTank a = tank(3000, water(150));
        ScaffoldFluidPortBlockEntity.drainHandlers(
                List.<IFluidHandler>of(a), water(100), IFluidHandler.FluidAction.SIMULATE);
        assertEquals(150, a.getFluidAmount());
    }

    @Test
    public void sinHuecoTotal_devuelveMenosDeLoPedido() {
        FluidTank a = tank(3000, water(2900));
        int filled = ScaffoldFluidPortBlockEntity.fillHandlers(
                List.<IFluidHandler>of(a), water(500), IFluidHandler.FluidAction.EXECUTE);
        assertEquals(100, filled);
    }
}
