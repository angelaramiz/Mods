package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.chem.FuelTiers;
import com.angel.erosionflow.registry.EFBlockEntities;
import com.angel.erosionflow.registry.EFItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;

/**
 * Caldera (espejo del boiler GTCEu): quema combustible sólido y calienta
 * agua de sus puertos de entrada para producir VAPOR DE ALTA PRESIÓN.
 *
 * <p>Ciclo de 400 ticks por combustible: 1 ítem sólido (carbón vegetal/
 * carbón/coque) + 250 mb de agua → arde emitiendo CO2 al aire y venteando
 * la columna de vapor por la chimenea. Si está pegada a la CARA TRASERA de
 * una estructura formada (opuesta al controlador, sin atravesar bloques),
 * esa máquina corre más rápida ({@code heatDivisor} de la base): el vapor
 * entrega su calor. La coquera queda exenta (pirolisis sin aire).</p>
 */
public class ScaffoldBoilerBlockEntity extends ScaffoldModuleBlockEntity {
    /** Duración de un ciclo de combustible (ticks). */
    static final int BURN_CYCLE_TICKS = 400;
    /** Agua consumida por ciclo. */
    static final int WATER_PER_CYCLE = 250;
    /** Vapor total por ciclo (1:1 con el agua), soltado poco a poco. */
    static final int STEAM_PER_CYCLE = 250;
    /** Cada cuántos ticks de quemado suelta una microcuota de vapor. */
    static final int STEAM_EVERY_TICKS = 40;
    /** Microcuota por tramo (10 tramos x 25 = 250, flujo continuo). */
    static final int STEAM_PER_STEP = 25;
    /** CO2 emitido por segundo ardiendo. */
    static final int CO2_PER_SECOND = 6;

    private static final String TAG_BURN = "BurnTicks";
    private static final String TAG_STEAM_LEFT = "SteamLeft";
    private static final String TAG_STEAM_TIMER = "SteamTimer";
    private static final String TAG_FUEL_ID = "FuelId";

    /** Ticks restantes del ciclo de combustión actual. */
    private int burnTicks;
    /** Vapor pendiente de soltar en este ciclo. */
    private int steamLeft;
    /** Ticks para la próxima cuota de vapor. */
    private int steamTimer;
    /** H6-F1: combustible realmente consumido en el ciclo actual (para emisiones). */
    private String combustibleId = "";

    public ScaffoldBoilerBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.SCAFFOLD_BOILER.get(), pos, state);
    }

    public boolean isBurning() {
        return isFormed() && burnTicks > 0;
    }

    /** Ticks restantes del ciclo (para pintar el estado en vivo). */
    public int getBurnTicks() {
        return Math.max(0, burnTicks);
    }

    /** H6-F1: id del combustible que arde en el ciclo actual. */
    public String combustibleId() {
        return combustibleId;
    }

    @Override
    public String moduleId() {
        return ScaffoldPattern.BOILER_ID;
    }

    @Override
    public boolean usesFluidInput() {
        return true;
    }

    @Override
    public boolean requiresFluidInput() {
        return true;
    }

    /** H12-F2: vapor disponible para un soplador a vapor adyacente (mB). */
    public int vaporDisponible() {
        return burnTicks > 0 ? Math.max(0, steamLeft) : 0;
    }

    /** H12-F2: un soplador a vapor vecino toma vapor directamente de la caldera. */
    public int consumirVapor(int mb) {
        if (burnTicks <= 0 || mb <= 0) return 0;
        int n = Math.min(mb, steamLeft);
        if (n > 0) {
            steamLeft -= n;
            setChanged();
        }
        return n;
    }

    @Override
    public boolean usesFluidOutput() {
        return true;
    }

    @Override
    protected boolean process(Level level, BlockPos pos) {
        boolean changed = false;
        if (burnTicks > 0 && level instanceof net.minecraft.server.level.ServerLevel sl) {
            burnTicks -= 20;
            // H6-F1: las emisiones de combustión salen del motor central de
            // emisores (RegistroEmisores/Emisiones), no de un add directo.
            // Vapor por la chimenea (1 capa cada ~80 ticks).
            ventSteam(sl, pos);
            // Microcuota de vapor a los puertos (25 mb cada 40 ticks de quemado).
            steamTimer -= 20;
            if (steamTimer <= 0) {
                steamTimer = STEAM_EVERY_TICKS;
                changed |= pushSteam(level, pos);
            }
            changed = true;
        }
        if (burnTicks <= 0 && tryIgnite(level, pos)) {
            changed = true;
        }
        if (burnTicks <= 0 && level instanceof net.minecraft.server.level.ServerLevel sl2) {
            com.angel.erosionflow.atmos.RegistroEmisores.actualizar(sl2, pos);
        }
        return changed;
    }

    /**
     * Suelta la próxima cuota (o lo que quede) en los puertos de salida.
     * Sin hueco se ventea por la chimenea (se pierde, la quemada sigue):
     * el panel muestra el puerto lleno y canta el motivo.
     */
    private boolean pushSteam(Level level, BlockPos pos) {
        int pay = Math.min(steamLeft, STEAM_PER_STEP);
        if (pay <= 0) return false;
        var outPorts = boundFluidPorts(false);
        var steam = new FluidStack(
                com.angel.erosionflow.registry.EFFluids.STEAM.get(), pay);
        int hueco = ScaffoldFluidPortBlockEntity.spaceIn(outPorts, steam.getFluid());
        if (hueco < pay) {
            com.angel.erosionflow.ErosionFlow.LOGGER.warn(
                    "[erosionflow] caldera {} vendea {}mb vapor: puertos={} hueco={}",
                    pos, pay, outPorts.size(), hueco);
            return false;
        }
        int metidos = ScaffoldFluidPortBlockEntity.fillHandlers(outPorts, steam, FluidAction.EXECUTE);
        if (metidos < pay) {
            com.angel.erosionflow.ErosionFlow.LOGGER.warn(
                    "[erosionflow] caldera {} perdió {}mb vapor (aceptó {})",
                    pos, pay - metidos, metidos);
        }
        steamLeft -= metidos;
        setChanged();
        return metidos >= pay;
    }

    /** Intenta encender: 1 combustible sólido del embudo + 250 mb de agua
     * de los puertos de entrada. El vapor (250 mb) sale poco a poco durante
     * el ciclo, así que el encendido no exige hueco de salida. */
    private boolean tryIgnite(Level level, BlockPos pos) {
        if (!wearGate(level, pos)) return false;
        if (!(level.getBlockEntity(pos.above()) instanceof ScaffoldFunnelBlockEntity funnel)) return false;
        ItemStack peek = funnel.peekBuffer();
        if (peek.isEmpty()) return false;
        int tier = FuelTiers.tierForFuel(
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(peek.getItem()).getPath());
        if (tier == FuelTiers.NONE) return false;
        var inPorts = boundFluidPorts(true);
        FluidStack need = new FluidStack(Fluids.WATER, WATER_PER_CYCLE);
        if (ScaffoldFluidPortBlockEntity.availableIn(inPorts, Fluids.WATER) < WATER_PER_CYCLE) return false;
        ScaffoldFluidPortBlockEntity.drainHandlers(inPorts, need, FluidAction.EXECUTE);
        combustibleId = net.minecraft.core.registries.BuiltInRegistries.ITEM
                .getKey(peek.getItem()).getPath();
        funnel.consumeBuffer(1);
        // El agua deja su sal al evaporar (1 por ciclo, abajo o por la boca).
        ItemStack leftover = insertAcross(itemOutputs(level, pos, true),
                new ItemStack(EFItems.SALT.get(), 1));
        if (!leftover.isEmpty()) {
            BlockPos mouth = pos.above().above();
            level.addFreshEntity(new ItemEntity(level, mouth.getX() + 0.5, mouth.getY() + 0.2,
                    mouth.getZ() + 0.5, leftover));
        }
        burnTicks = BURN_CYCLE_TICKS;
        steamLeft = STEAM_PER_CYCLE;
        steamTimer = STEAM_EVERY_TICKS;
        addWear();
        if (level instanceof net.minecraft.server.level.ServerLevel sl) {
            com.angel.erosionflow.atmos.RegistroEmisores.actualizar(sl, pos);
        }
        setChanged();
        return true;
    }

    /** Ventea la columna de vapor encima de la chimenea (pos.above().above()). */
    private void ventSteam(Level level, BlockPos pos) {
        if (level.random.nextInt(4) != 0) return;
        BlockPos above = pos.above().above();
        BlockState existing = level.getBlockState(above);
        net.minecraft.world.level.block.Block steam =
                com.angel.erosionflow.blocks.EFBlocks.STEAM_LAYER.get();
        if (existing.isAir()) {
            level.setBlock(above, steam.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, 1), 3);
        } else if (existing.is(steam) && existing.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS) < 8) {
            level.setBlock(above, existing.cycle(net.minecraft.world.level.block.SnowLayerBlock.LAYERS), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt(TAG_BURN, burnTicks);
        tag.putInt(TAG_STEAM_LEFT, steamLeft);
        tag.putInt(TAG_STEAM_TIMER, steamTimer);
        tag.putString(TAG_FUEL_ID, combustibleId);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        burnTicks = tag.getInt(TAG_BURN);
        steamLeft = tag.getInt(TAG_STEAM_LEFT);
        steamTimer = tag.getInt(TAG_STEAM_TIMER);
        combustibleId = tag.getString(TAG_FUEL_ID);
    }
}
