package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.fluid.BucketTank;
import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import org.jetbrains.annotations.NotNull;

/**
 * Tanque básico de fluidos (50000 mb). Pasivo (sin ticker): pipes y
 * cubetas meten/sacan por todas las caras; la lavadora lo ve como un
 * puerto más si está en su 5x3x5 (pero sin facing: vale por cualquier
 * lado para el finder solo si... no, el finder pide puertos; el tanque
 * es almacenamiento manual/pipes).
 */
public class BasicFluidTankBlockEntity extends BlockEntity implements BucketTank, Rustable,
        com.angel.erosionflow.temperatura.TermicaBlockEntity {
    /** Muestra térmica del bloque/tanque en NBT (H3-F1). */
    private final com.angel.erosionflow.temperatura.DatosTermicos termica =
            new com.angel.erosionflow.temperatura.DatosTermicos();

    @Override
    public com.angel.erosionflow.temperatura.DatosTermicos datosTermicos() {
        return termica;
    }

    /** Temperatura actual del fluido almacenado (H3-F1), calculada al consultar. */
    public double getTemperaturaFluido(long ahora) {
        net.minecraftforge.fluids.FluidStack stored = tank.getFluid();
        if (stored.isEmpty()) return com.angel.erosionflow.temperatura.ModeloTemperatura.AMBIENTE_C;
        return com.angel.erosionflow.temperatura.Termica.leerTemperaturaFluido(stored, ahora);
    }
    public static final int TANK_MB = 50000;

    private final FluidTank tank = new FluidTank(TANK_MB) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    /** Vista con caudal a mitad cuando hay óxido (siempre la misma). */
    private final IFluidHandler view = new RustedHandler(tank, this::isRusted);
    /** Óxido por lluvia ácida sin techo (NBT): a tope, mitad de caudal. */
    private int rust;
    private LazyOptional<IFluidHandler> handler = LazyOptional.of(() -> view);

    /** Recrea la capability tras descargas/recargas (Forge no la revive sola). */
    @Override
    public void reviveCaps() {
        super.reviveCaps();
        handler = LazyOptional.of(() -> view);
    }

    public BasicFluidTankBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.BASIC_FLUID_TANK.get(), pos, state);
    }

    @Override
    public int fill(FluidStack stack, FluidAction action) {
        return view.fill(stack, action);
    }

    @Override
    public FluidStack drain(int max, FluidAction action) {
        return view.drain(max, action);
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
    public boolean isRusted() {
        return rust >= RUST_MAX;
    }

    /** Limpieza a mano con lingote (la llama el bloque). */
    public void scrubRust() {
        rust = 0;
        setChanged();
    }

    /** Latido de 20 ticks (lo llama el bloque): óxido con lluvia ácida sin techo. */
    public void rustTick(net.minecraft.world.level.Level level, BlockPos pos) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel sl)) return;
        if (sl.getGameTime() % 400 != 0) return;
        if (com.angel.erosionflow.atmos.AtmosphereTicker.acidRainWears(sl, pos.above())
                && rust < RUST_MAX) {
            rust++;
            setChanged();
        }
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
    public void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tank.writeToNBT(tag);
        tag.putInt("Rust", rust);
        termica.escribirNBT(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        tank.readFromNBT(tag);
        rust = tag.getInt("Rust");
        termica.leerNBT(tag);
    }
}
