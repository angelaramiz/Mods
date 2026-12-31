package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.recipe.ErosionFlowRecipe;
import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;

/**
 * Módulo de lavado: lava polvos con agua. Consume el agua de LOS puertos
 * de entrada (repartido) al aceptar el job y, al terminar, mete el agua
 * sucia en LOS puertos de salida (repartido); si entre todos no hay
 * hueco, el proceso PAUSA (conserva job y progreso) hasta que haya.
 */
public class ScaffoldWasherBlockEntity extends ScaffoldModuleBlockEntity {
    public ScaffoldWasherBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.SCAFFOLD_WASHER.get(), pos, state);
    }

    @Override
    public String moduleId() {
        return ScaffoldPattern.WASHER_ID;
    }

    @Override
    protected boolean checkStartFluids(Level level, BlockPos pos, ErosionFlowRecipe recipe, int lane) {
        FluidStack need = recipe.getFluidInput();
        if (need.isEmpty()) return true;
        var ports = boundFluidPorts(true);
        int avail = ScaffoldFluidPortBlockEntity.availableIn(ports, need.getFluid());
        if (avail < need.getAmount()) {
            diagOnce("nofluid:" + recipe.getId().getPath() + ":p" + ports.size()
                            + (avail > 0 ? ":algo" : ":nada"),
                    () -> "[erosionflow] " + recipe.getId() + " en " + pos
                            + " no arranca: puertos de entrada=" + ports.size()
                            + " agua=" + avail + "mb (necesita " + need.getAmount() + "mb)");
            return false;
        }
        FluidStack drained = ScaffoldFluidPortBlockEntity.drainHandlers(ports, need, FluidAction.EXECUTE);
        if (drained.isEmpty() || drained.getAmount() < need.getAmount()) {
            // Rama que antes era silenciosa: había agua visible pero el
            // drenado real dio de menos. Registrar TODO el estado una vez
            // por estado (posiciones, contenido con NBT, necesidad y drenado).
            int half = getSize() == 5 ? 2 : 1;
            StringBuilder sb = new StringBuilder();
            for (BlockPos pp : ScaffoldFluidPortBlockEntity.boundPortPositions(
                    level, getBlockPos(), half, true)) {
                var be = level.getBlockEntity(pp);
                sb.append(pp.toShortString()).append('=');
                if (be instanceof ScaffoldFluidPortBlockEntity port) {
                    var s = port.stored();
                    sb.append(s.isEmpty() ? "vacio" : s.getFluid() + "x" + s.getAmount()
                            + (s.hasTag() ? "+NBT" : ""));
                } else {
                    sb.append(be == null ? "sin-BE" : be.getClass().getSimpleName());
                }
                sb.append(' ');
            }
            final String detail = sb.toString();
            final int availF = avail, drainedF = drained.getAmount();
            final boolean needTag = need.hasTag(), drainedTag = drained.hasTag();
            final String needName = String.valueOf(
                    net.minecraftforge.registries.ForgeRegistries.FLUIDS.getKey(need.getFluid()));
            diagOnce("drenaje:" + recipe.getId().getPath() + ":p" + ports.size()
                            + ":a" + availF + ":d" + drainedF,
                    () -> "[erosionflow] " + recipe.getId() + " en " + pos
                            + " (size " + getSize() + "): entradas=" + ports.size()
                            + " [" + detail + "] necesita " + needName + "x" + need.getAmount()
                            + (needTag ? "+NBT" : "") + " drenado=" + drainedF
                            + (drainedTag ? "+NBT" : ""));
            return false;
        }
        return true;
    }

    @Override
    protected boolean checkFinishFluids(Level level, BlockPos pos, ErosionFlowRecipe recipe, int lane) {
        FluidStack toFill = recipe.getByproductFluid();
        if (toFill.isEmpty()) return true;
        var ports = boundFluidPorts(false);
        return ScaffoldFluidPortBlockEntity.spaceIn(ports, toFill.getFluid()) >= toFill.getAmount();
    }

    @Override
    protected void applyFinishFluids(Level level, BlockPos pos, ErosionFlowRecipe recipe, int lane) {
        FluidStack toFill = recipe.getByproductFluid();
        if (toFill.isEmpty()) return;
        var ports = boundFluidPorts(false);
        ScaffoldFluidPortBlockEntity.fillHandlers(ports, toFill.copy(), FluidAction.EXECUTE);
    }
}
