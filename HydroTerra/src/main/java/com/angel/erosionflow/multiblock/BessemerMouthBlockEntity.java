package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.bessemer.Arrabio;
import com.angel.erosionflow.registry.EFBlockEntities;
import com.angel.erosionflow.registry.EFFluids;
import com.angel.erosionflow.temperatura.Termica;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Boca superior del Bessemer (H12-F2): expone la capability estándar de
 * fluidos de Forge ({@code IFluidHandler}) para cargar arrabio líquido por
 * arriba (cucharón, tubería de cualquier mod o tanque). Solo acepta
 * {@code erosionflow:molten_pig_iron} ya líquido y caliente (≥ 1,150 °C).
 */
public class BessemerMouthBlockEntity extends BlockEntity implements IFluidHandler {
    private BlockPos controlador;
    private final LazyOptional<IFluidHandler> handler = LazyOptional.of(() -> this);

    public BessemerMouthBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.BESSEMER_MOUTH.get(), pos, state);
    }

    public BlockPos controlador() {
        return controlador;
    }

    public void setControlador(BlockPos pos) {
        this.controlador = pos == null ? null : pos.immutable();
    }

    public BessemerControllerBlockEntity resolver() {
        Level level = getLevel();
        if (level == null) return null;
        if (controlador != null && level.getBlockEntity(controlador) instanceof BessemerControllerBlockEntity c) {
            return c;
        }
        // Respaldo acotado: busca el controlador cuya boca coincide con esta posición.
        BlockPos p = getBlockPos();
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-5, -4, -5), p.offset(5, 2, 5))) {
            if (level.getBlockEntity(q) instanceof BessemerControllerBlockEntity c) {
                if (com.angel.erosionflow.bessemer.BessemerEstructura.posBoca(
                        q.immutable(), c.fachada()).equals(p)) {
                    controlador = q.immutable();
                    return c;
                }
            }
        }
        return null;
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.FLUID_HANDLER) return handler.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        handler.invalidate();
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public @NotNull FluidStack getFluidInTank(int tank) {
        BessemerControllerBlockEntity c = resolver();
        if (c == null || c.cargaMb() <= 1e-9) return FluidStack.EMPTY;
        FluidStack fs = new FluidStack(EFFluids.PIG_IRON.get(), (int) Math.round(c.cargaMb()));
        if (getLevel() instanceof ServerLevel sl) {
            Termica.escribirTemperaturaFluido(fs, c.temperaturaC(), sl.getGameTime());
        }
        return fs;
    }

    @Override
    public int getTankCapacity(int tank) {
        return (int) Math.round(com.angel.erosionflow.bessemer.BessemerLogica.capacidadCargaMb());
    }

    @Override
    public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
        return stack != null && !stack.isEmpty() && stack.getFluid() == EFFluids.PIG_IRON.get();
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource == null || resource.isEmpty()) return 0;
        if (resource.getFluid() != EFFluids.PIG_IRON.get()) return 0;
        BessemerControllerBlockEntity c = resolver();
        if (c == null) return 0;
        Level level = getLevel();
        long ahora = level == null ? 0 : level.getGameTime();
        double temp = Termica.tieneTemperatura(resource)
                ? Termica.leerTemperaturaFluido(resource, ahora) : Arrabio.TEMP_ENTREGA_C;
        return (int) Math.round(c.recibirArrabio(resource.getAmount(), temp, action == FluidAction.SIMULATE));
    }

    @Override
    public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
        return FluidStack.EMPTY;
    }

    @Override
    public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
        return FluidStack.EMPTY;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (controlador != null) tag.putLong("Controlador", controlador.asLong());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        controlador = tag.contains("Controlador") ? BlockPos.of(tag.getLong("Controlador")) : null;
    }
}
