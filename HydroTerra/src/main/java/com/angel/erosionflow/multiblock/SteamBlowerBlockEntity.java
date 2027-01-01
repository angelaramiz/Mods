package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.blocks.SteamBlowerBlock;
import com.angel.erosionflow.registry.EFBlockEntities;
import com.angel.erosionflow.registry.EFFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

/**
 * Soplador a vapor mínimo (H12-F2): de tiro ni combustible;
 * consume vapor de la caldera de H3 adyacente o de un tanque/puerto con
 * capability de fluidos. Sustituto mínimo hasta la máquina de vapor de H11.
 */
public class SteamBlowerBlockEntity extends BlockEntity {
    public SteamBlowerBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.STEAM_BLOWER.get(), pos, state);
    }

    /** Busca un soplador a vapor en las 6 caras de la caja de aire. */
    public static SteamBlowerBlockEntity buscar(ServerLevel sl, BlockPos cajaAire) {
        if (sl == null || cajaAire == null) return null;
        for (Direction d : Direction.values()) {
            BlockPos p = cajaAire.relative(d);
            if (sl.getBlockState(p).getBlock() instanceof SteamBlowerBlock
                    && sl.getBlockEntity(p) instanceof SteamBlowerBlockEntity be) {
                return be;
            }
        }
        return null;
    }

    /** ¿Hay al menos {@code mb} de vapor disponibles (sin consumir)? */
    public boolean disponible(ServerLevel sl, int mb) {
        return consumir(sl, Math.max(1, mb), true);
    }

    /** Consume (o simula) {@code mb} de vapor del primer proveedor vecino que alcance. */
    public boolean consumir(ServerLevel sl, int mb, boolean simular) {
        if (sl == null || mb <= 0) return false;
        BlockPos pos = getBlockPos();
        // 1) Caldera de andamio adyacente (H3)
        for (Direction d : Direction.values()) {
            BlockPos np = pos.relative(d);
            if (sl.getBlockEntity(np) instanceof ScaffoldBoilerBlockEntity caldera) {
                if (caldera.vaporDisponible() >= mb) {
                    if (!simular) {
                        caldera.consumirVapor(mb);
                        marcarActivo(sl, true);
                    }
                    return true;
                }
            }
        }
        // 2) Tanque/puerto con capability estándar de fluidos que contenga vapor
        for (Direction d : Direction.values()) {
            BlockPos np = pos.relative(d);
            IFluidHandler h = sl.getBlockEntity(np) == null ? null
                    : sl.getBlockEntity(np).getCapability(ForgeCapabilities.FLUID_HANDLER, d.getOpposite())
                    .resolve().orElse(null);
            if (h == null) continue;
            FluidStack sim = h.drain(new FluidStack(EFFluids.STEAM.get(), mb), IFluidHandler.FluidAction.SIMULATE);
            if (sim.getFluid() == EFFluids.STEAM.get() && sim.getAmount() >= mb) {
                if (!simular) {
                    h.drain(new FluidStack(EFFluids.STEAM.get(), mb), IFluidHandler.FluidAction.EXECUTE);
                    marcarActivo(sl, true);
                }
                return true;
            }
        }
        return false;
    }

    public void marcarActivo(ServerLevel sl, boolean activo) {
        if (sl == null) return;
        BlockState st = sl.getBlockState(getBlockPos());
        if (st.getBlock() instanceof SteamBlowerBlock && st.getValue(SteamBlowerBlock.ACTIVO) != activo) {
            sl.setBlock(getBlockPos(), st.setValue(SteamBlowerBlock.ACTIVO, activo), 3);
        }
    }
}
