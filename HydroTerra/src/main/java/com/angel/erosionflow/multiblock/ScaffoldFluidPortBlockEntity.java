package com.angel.erosionflow.multiblock;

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
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import org.jetbrains.annotations.NotNull;

/**
 * Tanque de un puerto de fluido (3000 mb). Capability por todas las
 * caras (el facing solo orienta el visor); la lavadora lo opera por
 * acceso directo tipado. Ticker de 20t solo para el óxido.
 */
public class ScaffoldFluidPortBlockEntity extends BlockEntity
        implements com.angel.erosionflow.fluid.BucketTank, Rustable {
    public static final int TANK_MB = 3000;

    private final FluidTank tank = createTank(this::setChanged);
    /** Vista con caudal a mitad cuando hay óxido (siempre la misma). */
    private final IFluidHandler view = new RustedHandler(tank, this::isRusted);
    /** Óxido por lluvia ácida sin techo (NBT): a tope, mitad de caudal. */
    private int rust;

    /**
     * Tanque del puerto, testeable sin mundo: lo almacenado es siempre
     * canónico (sin NBT) y se autocura al rellenar (un contenido viejo con
     * tag del mismo fluido pierde el tag al tocar fluido limpio, para que
     * el rellenado no se bloquee por desigualdad de tags).
     */
    static FluidTank createTank(Runnable onChange) {
        return new FluidTank(TANK_MB) {
            @Override
            protected void onContentsChanged() {
                onChange.run();
            }

            @Override
            public int fill(FluidStack resource, FluidAction action) {
                resource = withoutTag(resource);
                FluidStack stored = getFluid();
                if (action.execute() && !stored.isEmpty() && stored.hasTag()
                        && !resource.isEmpty() && stored.getFluid() == resource.getFluid()) {
                    fluid = new FluidStack(stored.getFluid(), stored.getAmount());
                    onContentsChanged();
                }
                return super.fill(resource, action);
            }
        };
    }

    /**
     * Nuestros fluidos no usan NBT: copia sin tag (misma cantidad). Usado
     * al llenar el tanque y en {@code fillHandlers} para que lo almacenado
     * sea siempre canónico. Testeable sin mundo.
     */
    static FluidStack withoutTag(FluidStack stack) {
        if (!stack.isEmpty() && stack.hasTag()) {
            return new FluidStack(stack.getFluid(), stack.getAmount());
        }
        return stack;
    }
    private LazyOptional<IFluidHandler> handler = LazyOptional.of(() -> view);

    /** Recrea la capability tras descargas/recargas (Forge no la revive sola). */
    @Override
    public void reviveCaps() {
        super.reviveCaps();
        handler = LazyOptional.of(() -> view);
    }

    public ScaffoldFluidPortBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.SCAFFOLD_FLUID_PORT.get(), pos, state);
    }

    public FluidStack drain(int max, FluidAction action) {
        return view.drain(max, action);
    }

    public int fill(FluidStack stack, FluidAction action) {
        return view.fill(stack, action);
    }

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

    /**
     * Puertos LIGADOS a la máquina (forma correcta, sin escaneos por radio):
     * los que están en una celda de cara de su caja (embebidos) o adosados
     * justo fuera de ella. Cada puerto pertenece a la máquina cuya cara
     * toca: sin fuego cruzado entre multibloques apilados y sin adivinar
     * distancias. Las esquinas (marco) nunca ligan.
     */
    public static java.util.List<BlockPos> boundPortPositions(
            net.minecraft.world.level.Level level, BlockPos module, int half, boolean input) {
        java.util.List<BlockPos> out = new java.util.ArrayList<>();
        net.minecraft.world.level.block.Block wanted = input
                ? com.angel.erosionflow.blocks.EFBlocks.SCAFFOLD_FLUID_INPUT.get()
                : com.angel.erosionflow.blocks.EFBlocks.SCAFFOLD_FLUID_OUTPUT.get();
        for (java.util.List<Integer> o : boundOffsets(half)) {
            BlockPos p = module.offset(o.get(0), o.get(1), o.get(2));
            if (level.getBlockState(p).is(wanted)
                    && level.getBlockEntity(p) instanceof ScaffoldFluidPortBlockEntity) {
                out.add(p);
            }
        }
        return out;
    }

    /**
     * Offsets ligables (puros): por cada cara, sus celdas (sin esquinas)
     * más la adosada hacia fuera. Testeable sin mundo.
     */
    static java.util.Set<java.util.List<Integer>> boundOffsets(int half) {
        java.util.Set<java.util.List<Integer>> out = new java.util.HashSet<>();
        // 6 normales de cara: +Y, -Y, +Z, -Z, +X, -X.
        int[][] normals = {{0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}, {1, 0, 0}, {-1, 0, 0}};
        for (int[] n : normals) {
            // Las caras laterales solo miden 3 de alto (la estructura es 5x3x5).
            int spanV = n[1] != 0 ? half : 1;
            for (int u = -half; u <= half; u++) {
                for (int v = -spanV; v <= spanV; v++) {
                    // Esquina del box (marco): no liga.
                    if (Math.abs(u) == half && Math.abs(v) == spanV) continue;
                    int[] cell = faceCell(n, u, v, half);
                    out.add(java.util.List.of(cell[0], cell[1], cell[2]));
                    out.add(java.util.List.of(cell[0] + n[0], cell[1] + n[1], cell[2] + n[2]));
                }
            }
        }
        return out;
    }

    /** Celda de la cara con normal n en coords (u,v) de la cara. */
    private static int[] faceCell(int[] n, int u, int v, int half) {
        if (n[1] != 0) return new int[]{u, n[1], v};
        if (n[2] != 0) return new int[]{u, v, n[2] * half};
        return new int[]{n[0] * half, v, u};
    }

    /** mb del fluido disponibles en total entre todos los handlers. */
    public static int availableIn(java.util.List<net.minecraftforge.fluids.capability.IFluidHandler> handlers,
                                  net.minecraft.world.level.material.Fluid fluid) {
        int total = 0;
        for (net.minecraftforge.fluids.capability.IFluidHandler h : handlers) {
            FluidStack s = h.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.SIMULATE);
            if (!s.isEmpty() && s.getFluid() == fluid) total += s.getAmount();
        }
        return total;
    }

    /** mb de hueco para el fluido en total entre todos los handlers. */
    public static int spaceIn(java.util.List<net.minecraftforge.fluids.capability.IFluidHandler> handlers,
                              net.minecraft.world.level.material.Fluid fluid) {
        int total = 0;
        for (net.minecraftforge.fluids.capability.IFluidHandler h : handlers) {
            total += h.fill(new FluidStack(fluid, Integer.MAX_VALUE), IFluidHandler.FluidAction.SIMULATE);
        }
        return total;
    }

    /**
     * Drena hasta {@code need.getAmount()} repartido entre los handlers.
     * Contrato: identidad POR FLUIDO (sin NBT), igual que {@code availableIn}.
     * El drenado de Forge con {@code FluidStack} exige igualdad total
     * (fluido+NBT) y devolvía vacío ante agua con NBT aunque hubiera
     * existencias; aquí se comprueba el fluido en simulado y se drena por
     * cantidad para que ambas caras coincidan siempre.
     */
    public static FluidStack drainHandlers(java.util.List<net.minecraftforge.fluids.capability.IFluidHandler> handlers,
                                           FluidStack need, IFluidHandler.FluidAction action) {
        int remaining = need.getAmount();
        for (net.minecraftforge.fluids.capability.IFluidHandler h : handlers) {
            if (remaining <= 0) break;
            FluidStack sim = h.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.SIMULATE);
            if (sim.isEmpty() || sim.getFluid() != need.getFluid()) continue;
            FluidStack got = h.drain(Math.min(remaining, sim.getAmount()), action);
            remaining -= got.getAmount();
        }
        return new FluidStack(need.getFluid(), need.getAmount() - remaining);
    }

    /**
     * Rellena el stack repartido entre los handlers. Devuelve mb aceptados.
     * Sin NBT (nuestros fluidos no lo usan): coherente con el drenado.
     */
    public static int fillHandlers(java.util.List<net.minecraftforge.fluids.capability.IFluidHandler> handlers,
                                   FluidStack stack, IFluidHandler.FluidAction action) {
        int remaining = stack.getAmount();
        net.minecraft.world.level.material.Fluid fluid = stack.getFluid();
        for (net.minecraftforge.fluids.capability.IFluidHandler h : handlers) {
            if (remaining <= 0) break;
            int filled = h.fill(withoutTag(new FluidStack(fluid, remaining)), action);
            remaining -= filled;
        }
        return stack.getAmount() - remaining;
    }

    /** Acceso tipado del tanque (para los helpers de arriba y tests). */
    net.minecraftforge.fluids.capability.IFluidHandler tankHandler() {
        return view;
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, Direction side) {
        // Por TODAS las caras (como el tanque grande): las pipes se conectan
        // vengan de donde vengan. El facing solo orienta la textura del visor.
        if (cap == ForgeCapabilities.FLUID_HANDLER) {
            return handler.cast();
        }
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
