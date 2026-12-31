package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.BootstrapTest;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

/**
 * Regresión del caso del mid: agua CON NBT en el puerto (cubos/tubos con
 * datos) frente a receta que pide agua sin NBT. El contrato es identidad
 * por fluido: lo disponible y lo drenado deben coincidir siempre.
 */
public class FluidNbtTest extends BootstrapTest {

    private static FluidStack aguaConNbt(int mb) {
        FluidStack s = new FluidStack(Fluids.WATER, mb);
        s.getOrCreateTag().putBoolean("dato_ajeno", true);
        return s;
    }

    private static FluidTank tanque(FluidStack contenido) {
        FluidTank t = new FluidTank(3000);
        t.fill(contenido, IFluidHandler.FluidAction.EXECUTE);
        return t;
    }

    @Test
    public void drena_agua_con_nbt_ante_necesidad_sin_nbt() {
        FluidTank puerto = tanque(aguaConNbt(3000));
        List<IFluidHandler> puertos = List.of(puerto);
        assertEquals(3000, ScaffoldFluidPortBlockEntity.availableIn(puertos, Fluids.WATER));
        FluidStack need = new FluidStack(Fluids.WATER, 250);
        FluidStack drenado = ScaffoldFluidPortBlockEntity.drainHandlers(
                puertos, need, IFluidHandler.FluidAction.EXECUTE);
        assertEquals(250, drenado.getAmount());
        assertEquals(2750, puerto.getFluidAmount());
    }

    @Test
    public void drena_repartido_entre_puertos_con_nbt() {
        FluidTank a = tanque(aguaConNbt(200));
        FluidTank b = tanque(aguaConNbt(200));
        List<IFluidHandler> puertos = List.of(a, b);
        FluidStack drenado = ScaffoldFluidPortBlockEntity.drainHandlers(
                puertos, new FluidStack(Fluids.WATER, 250),
                IFluidHandler.FluidAction.EXECUTE);
        assertEquals(250, drenado.getAmount());
        assertEquals(150, a.getFluidAmount() + b.getFluidAmount());
    }

    @Test
    public void otro_fluido_no_cuenta_ni_drena() {
        FluidTank lava = new FluidTank(3000);
        lava.fill(new FluidStack(net.minecraft.world.level.material.Fluids.LAVA, 3000),
                IFluidHandler.FluidAction.EXECUTE);
        List<IFluidHandler> puertos = List.of(lava);
        assertEquals(0, ScaffoldFluidPortBlockEntity.availableIn(puertos, Fluids.WATER));
        FluidStack drenado = ScaffoldFluidPortBlockEntity.drainHandlers(
                puertos, new FluidStack(Fluids.WATER, 250),
                IFluidHandler.FluidAction.EXECUTE);
        assertTrue(drenado.isEmpty());
        assertEquals(3000, lava.getFluidAmount());
    }

    @Test
    public void llenar_descarta_nbt() {
        FluidTank t = new FluidTank(3000);
        int metidos = ScaffoldFluidPortBlockEntity.fillHandlers(
                List.of(t), aguaConNbt(1000), IFluidHandler.FluidAction.EXECUTE);
        assertEquals(1000, metidos);
        assertFalse(t.getFluid().hasTag());
        assertEquals(Fluids.WATER, t.getFluid().getFluid());
    }

        @Test
    public void tanque_se_autocura_al_rellenar() {
        FluidTank t = ScaffoldFluidPortBlockEntity.createTank(() -> {});
        t.fill(new FluidStack(Fluids.WATER, 3000), IFluidHandler.FluidAction.EXECUTE);
        // Contenido heredado con tag (como el agua de Classic Pipes en la .87).
        t.getFluid().getOrCreateTag().putBoolean("dato_ajeno", true);
        assertTrue(t.getFluid().hasTag());
        // Rellenar con agua limpia del mismo fluido fusiona y limpia el tag.
        int metidos = t.fill(new FluidStack(Fluids.WATER, 1000),
                IFluidHandler.FluidAction.EXECUTE);
        assertEquals(0, metidos); // lleno: no cabe, pero el tag ya se curó
        assertFalse(t.getFluid().hasTag());
        assertEquals(3000, t.getFluidAmount());
        // Tras drenar un poco, el rellenado limpio entra con normalidad.
        t.drain(500, IFluidHandler.FluidAction.EXECUTE);
        assertEquals(500, t.fill(new FluidStack(Fluids.WATER, 500),
                IFluidHandler.FluidAction.EXECUTE));
        assertFalse(t.getFluid().hasTag());
    }

    @Test
    public void withoutTag_sin_tag_devuelve_el_mismo() {
        FluidStack limpio = new FluidStack(Fluids.WATER, 100);
        assertSame(limpio, ScaffoldFluidPortBlockEntity.withoutTag(limpio));
        FluidStack conTag = aguaConNbt(100);
        FluidStack normalizado = ScaffoldFluidPortBlockEntity.withoutTag(conTag);
        assertFalse(normalizado.hasTag());
        assertEquals(100, normalizado.getAmount());
    }
}
