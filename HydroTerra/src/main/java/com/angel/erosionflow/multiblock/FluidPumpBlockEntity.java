package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.fluid.BucketTank;
import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import org.jetbrains.annotations.NotNull;

/**
 * Bomba de fluidos: cada segundo empuja su buffer al inventario de
 * debajo y recoge 1 fuente (1000 mb) del cubo 3x3x2 que tiene debajo.
 * Buffer interno de 4000 mb con capability por todas las caras (las
 * pipes tiran de él) + cubetas y tooltip Jade vía {@link BucketTank}.
 */
public class FluidPumpBlockEntity extends BlockEntity implements BucketTank, Rustable {
    public static final int TANK_MB = 4000;

    private final FluidTank tank = new FluidTank(TANK_MB) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private LazyOptional<IFluidHandler> handler = LazyOptional.of(() -> tank);

    /** Recrea la capability tras descargas/recargas (Forge no la revive sola). */
    @Override
    public void reviveCaps() {
        super.reviveCaps();
        handler = LazyOptional.of(() -> tank);
    }

    /** Óxido por lluvia ácida sin techo (NBT): a tope recoge a mitad de ritmo. */
    private int rust;

    @Override
    public boolean isRusted() {
        return rust >= RUST_MAX;
    }

    /** Limpieza a mano con lingote (la llama el bloque). */
    public void scrubRust() {
        rust = 0;
        setChanged();
    }

    public FluidPumpBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.FLUID_PUMP.get(), pos, state);
    }

    /** Latido de 20 ticks: empuja abajo y recoge una fuente de debajo. */
    public void pumpTick(Level level, BlockPos pos) {
        boolean changed = false;
        // Óxido con lluvia ácida sin techo (misma puerta que el resto).
        if (level instanceof net.minecraft.server.level.ServerLevel sl
                && level.getGameTime() % 400 == 0
                && com.angel.erosionflow.atmos.AtmosphereTicker.acidRainWears(sl, pos.above())
                && rust < RUST_MAX) {
            rust++;
            changed = true;
        }
        // 1. Empujar el buffer al inventario de debajo.
        BlockEntity below = level.getBlockEntity(pos.below());
        if (below != null) {
            FluidStack sim = tank.drain(Integer.MAX_VALUE, FluidAction.SIMULATE);
            if (!sim.isEmpty()) {
                int[] filled = {0};
                below.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.UP).ifPresent(h -> {
                    filled[0] = h.fill(sim.copy(), FluidAction.EXECUTE);
                });
                if (filled[0] > 0) {
                    tank.drain(filled[0], FluidAction.EXECUTE);
                    changed = true;
                }
            }
        }
        // 2. Recoger una fuente del 3x3x2 de debajo (a mitad de ritmo oxidada).
        if ((!isRusted() || (level.getGameTime() / 20) % 2 == 0) && collectSource(level, pos)) {
            changed = true;
        }
        if (changed) setChanged();
    }

    /** Recoge la primera fuente que quepa entera (1000 mb). */
    private boolean collectSource(Level level, BlockPos pos) {
        for (int dy = 1; dy <= 2; dy++)
            for (int dz = -1; dz <= 1; dz++)
                for (int dx = -1; dx <= 1; dx++) {
                    BlockPos target = pos.offset(dx, -dy, dz);
                    FluidState state = level.getFluidState(target);
                    if (state.isEmpty() || !state.isSource()) continue;
                    FluidStack stack = new FluidStack(state.getType(), 1000);
                    if (tank.fill(stack, FluidAction.SIMULATE) < 1000) continue;
                    tank.fill(stack, FluidAction.EXECUTE);
                    level.setBlock(target, Blocks.AIR.defaultBlockState(), 3);
                    return true;
                }
        return false;
    }

    @Override
    public int fill(FluidStack stack, FluidAction action) {
        return tank.fill(stack, action);
    }

    @Override
    public FluidStack drain(int max, FluidAction action) {
        return tank.drain(max, action);
    }

    @Override
    public FluidStack stored() {
        return tank.getFluid();
    }

    @Override
    public int capacity() {
        return TANK_MB;
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, Direction side) {
        if (cap == ForgeCapabilities.FLUID_HANDLER) return handler.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        handler.invalidate();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tank.writeToNBT(tag);
        tag.putInt("Rust", rust);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        tank.readFromNBT(tag);
        rust = tag.getInt("Rust");
    }
}
