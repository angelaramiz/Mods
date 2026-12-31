package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.atmos.AtmosGas;
import com.angel.erosionflow.atmos.AtmosphereStorage;
import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Bomba de aire standalone (como la bomba de agua: solo el bloque, sin
 * multibloque). Scrubber: mientras exista el bloque, cada segundo succiona
 * 2 del gas dominante (el vapor no: es el ciclo natural del agua) de SU
 * chunk. Sin GUI, sin combustible, sin entradas ni salidas: el aire más
 * limpio es el producto. El estado visible va por {@link ScrubStatus}.
 */
public class AirPumpBlockEntity extends BlockEntity implements ScrubStatus {
    /** mb de gas extraídos por segundo del gas dominante. */
    static final int PUMP_PER_SECOND = 2;
    /** Succiones entre mantenimientos (~10 min limpiando). */
    static final int SCRUBS_PER_WEAR = 600;

    /** Estado visible (transitorio): qué gas se limpia y cuánto queda. */
    private AtmosGas scrubGas;
    private int scrubLevel;
    /** Desgaste persistente + contador hacia el próximo punto. */
    private int wear;
    private int scrubCount;

    public AirPumpBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.SCAFFOLD_AIR_PUMP.get(), pos, state);
    }

    @Override
    public AtmosGas getScrubGas() {
        return scrubGas;
    }

    @Override
    public int getScrubLevel() {
        return scrubLevel;
    }

    public boolean isWornOut() {
        return wear >= com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity.WEAR_MAX;
    }

    /** Reparación a mano (sin embudo): 1 lingote de hierro/cobre. */
    public boolean repair(net.minecraft.world.item.ItemStack held) {
        if (!isWornOut() || held.isEmpty()) return false;
        if (!held.is(net.minecraft.world.item.Items.IRON_INGOT)
                && !held.is(net.minecraft.world.item.Items.COPPER_INGOT)) return false;
        wear = 0;
        setChanged();
        return true;
    }

    /** Latido de 20 ticks: succiona el dominante de su chunk. */
    public void scrubTick(Level level, BlockPos pos) {
        if (isWornOut()) {
            scrubGas = null;
            scrubLevel = 0;
            return;
        }
        if (!(level instanceof ServerLevel sl)) return;
        // Intemperie + lluvia ácida: sin techo se desgasta.
        if (sl.getGameTime() % 400 == 0
                && com.angel.erosionflow.atmos.AtmosphereTicker.acidRainWears(sl, pos.above())
                && wear < ScaffoldModuleBlockEntity.WEAR_MAX) {
            wear++;
            setChanged();
        }
        var storage = AtmosphereStorage.existing(sl);
        if (storage == null) {
            scrubGas = null;
            scrubLevel = 0;
            return;
        }
        ChunkPos chunk = new ChunkPos(pos);
        int[] levels = storage.copyOf(chunk);
        AtmosGas best = null;
        int max = 0;
        for (AtmosGas gas : AtmosGas.values()) {
            if (gas == AtmosGas.STEAM) continue;
            if (levels[gas.index] > max) {
                max = levels[gas.index];
                best = gas;
            }
        }
        if (best == null) {
            scrubGas = null;
            scrubLevel = 0;
            return;
        }
        storage.shift(chunk, best, -PUMP_PER_SECOND);
        scrubGas = best;
        scrubLevel = storage.copyOf(chunk)[best.index];
        if (++scrubCount >= SCRUBS_PER_WEAR) {
            scrubCount = 0;
            wear++;
            setChanged();
        }
    }

    @Override
    protected void saveAdditional(net.minecraft.nbt.CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Wear", wear);
        tag.putInt("ScrubCount", scrubCount);
    }

    @Override
    public void load(net.minecraft.nbt.CompoundTag tag) {
        super.load(tag);
        wear = tag.getInt("Wear");
        scrubCount = tag.getInt("ScrubCount");
    }
}
