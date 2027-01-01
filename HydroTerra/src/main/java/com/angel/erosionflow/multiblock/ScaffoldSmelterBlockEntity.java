package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.chem.FuelTiers;
import com.angel.erosionflow.recipe.ErosionFlowRecipe;
import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;

/**
 * Módulo de fundición con COMBUSTIBLE y TEMPERATURA: el combustible
 * (sólido por el embudo, líquido por los puertos) fija el tier de calor
 * de la cocción y con él la eficiencia: sin combustible x1, creosota
 * x1.33, carbón vegetal x1.5, carbón/coque x2. Emite los gases de su
 * combustible al terminar cada cocción (creosota→CO2; carbón vegetal→CO2;
 * carbón/coque→CO2 + SO2). Sin combustible también funde (lento), así
 * las estructuras viejas no se quedan mudas.
 */
public class ScaffoldSmelterBlockEntity extends ScaffoldModuleBlockEntity
        implements com.angel.erosionflow.temperatura.MaquinaTermica {
    /** Creosota consumida por cocción (mb). */
    static final int CREOSOTE_PER_JOB = 100;
    /** H6-F1: combustible resuelto para el último trabajo (id y tier). */
    private String ultimoCombustibleId = "";
    private int ultimoCombustibleTier = 0;

    public String ultimoCombustibleId() { return ultimoCombustibleId; }
    public int ultimoCombustibleTier() { return ultimoCombustibleTier; }

    public ScaffoldSmelterBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.SCAFFOLD_SMELTER.get(), pos, state);
    }

    @Override
    public String moduleId() {
        return ScaffoldPattern.SMELTER_ID;
    }

    /** Temperatura máxima y objetivo expuestas en Jade (H3-F2), sin cambiar la máquina. */
    @Override
    public double temperaturaMaximaC() {
        return 1200.0;
    }

    @Override
    public double temperaturaObjetivoC() {
        return 1000.0;
    }

    @Override
    public boolean usesFluidInput() {
        return true;
    }

    @Override
    protected boolean checkStartFluids(Level level, BlockPos pos, ErosionFlowRecipe recipe, int lane) {
        // Resuelve el combustible AHORA y fija el tier de calor de la lane.
        jobHeat[lane] = resolveFuel(level, pos);
        return true;
    }

    @Override
    protected void applyFinishFluids(Level level, BlockPos pos, ErosionFlowRecipe recipe, int lane) {
        // H6-F1: las emisiones salen del motor central mientras la fundidora
        // procesa (RegistroEmisores), sin add directo aquí (no se duplica).
        if (level instanceof net.minecraft.server.level.ServerLevel sl) {
            com.angel.erosionflow.atmos.RegistroEmisores.actualizar(sl, pos);
        }
    }

    /**
     * Combustible disponible: primero creosota líquida de los puertos de
     * entrada (100 mb), si no, un sólido del embudo de entrada (1 ítem).
     * Devuelve el tier de calor alcanzado (0 sin combustible).
     */
    private int resolveFuel(Level level, BlockPos pos) {
        // 1. Líquido: creosota de los puertos de entrada.
        var ports = boundFluidPorts(true);
        if (ScaffoldFluidPortBlockEntity.availableIn(ports, com.angel.erosionflow.registry.EFFluids.CREOSOTE_OIL.get())
                >= CREOSOTE_PER_JOB) {
            FluidStack drained = ScaffoldFluidPortBlockEntity.drainHandlers(ports,
                    new FluidStack(com.angel.erosionflow.registry.EFFluids.CREOSOTE_OIL.get(), CREOSOTE_PER_JOB),
                    FluidAction.EXECUTE);
            if (!drained.isEmpty()) {
                ultimoCombustibleId = "erosionflow:creosote_oil";
                ultimoCombustibleTier = FuelTiers.CREOSOTE;
                return FuelTiers.CREOSOTE;
            }
        }
        // 2. Sólido: del buffer del embudo de entrada.
        if (level.getBlockEntity(pos.above()) instanceof ScaffoldFunnelBlockEntity funnel) {
            ItemStack peek = funnel.peekBuffer();
            if (!peek.isEmpty()) {
                String path = BuiltInRegistries.ITEM.getKey(peek.getItem()).getPath();
                int tier = FuelTiers.tierForFuel(path);
                if (tier != FuelTiers.NONE) {
                    funnel.consumeBuffer(1);
                    ultimoCombustibleId = path;
                    ultimoCombustibleTier = tier;
                    return tier;
                }
            }
        }
        ultimoCombustibleId = "";
        ultimoCombustibleTier = FuelTiers.NONE;
        return FuelTiers.NONE;
    }

    @Override
    protected void onActiveTick(Level level, BlockPos pos) {
        if (level instanceof net.minecraft.server.level.ServerLevel sl
                && sl.getGameTime() % 20 == 0) {
            com.angel.erosionflow.atmos.RegistroEmisores.actualizar(sl, pos);
        }
    }
}
