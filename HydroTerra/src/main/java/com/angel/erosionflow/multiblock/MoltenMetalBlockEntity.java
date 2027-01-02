package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.blocks.MoltenMetalBlock;
import com.angel.erosionflow.temperatura.MetalPepitas;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * H3-F15: datos de una celda activa de metal fundido. Guarda la cuenta en
 * pepitas enteras (0..81), el material (debido al bloque) y la temperatura.
 *
 * <p>Solo existe mientras la celda está activa; al vaciarse o solidificar se
 * elimina el bloque/BlockEntity y no queda NBT de metal en celdas frías o
 * sólidas. Nada de esto tickea por sí solo: el motor disperso
 * {@code FundidosActivos} solo visita las celdas activas.</p>
 */
public class MoltenMetalBlockEntity extends BlockEntity {
    public static final String TAG_PEPITAS = "Pepitas";
    public static final String TAG_TEMP = "TempC";
    public static final String TAG_TICK = "UltimoTick";

    private String materialId = "";
    private int pepitas = 0;
    private double tempC = ModeloTemperatura.AMBIENTE_C;
    private long ultimoTick = 0L;

    public MoltenMetalBlockEntity(BlockPos pos, BlockState state) {
        super(com.angel.erosionflow.registry.EFBlockEntities.MOLTEN_METAL.get(), pos, state);
        if (state.getBlock() instanceof MoltenMetalBlock m) materialId = m.materialId();
    }

    public String materialId() {
        if ((materialId == null || materialId.isEmpty()) && getBlockState().getBlock() instanceof MoltenMetalBlock m) {
            materialId = m.materialId();
        }
        return materialId == null ? "" : materialId;
    }

    public int pepitas() { return pepitas; }
    public double tempC() { return tempC; }
    public long ultimoTick() { return ultimoTick; }
    public boolean tieneDatosActivos() { return pepitas > 0 && !materialId().isEmpty(); }

    /** Fija la celda activa; si {@code pepitas<=0} limpia todos los datos. */
    public void fijar(int pepitasNuevas, double tempNueva, long ahora) {
        if (pepitasNuevas <= 0) {
            limpiar();
            return;
        }
        this.pepitas = Math.min(MetalPepitas.PEPITAS_BLOQUE, pepitasNuevas);
        this.tempC = Double.isFinite(tempNueva) ? tempNueva : ModeloTemperatura.AMBIENTE_C;
        this.ultimoTick = ahora;
        setChanged();
    }

    public void fijarTemperatura(double tempNueva, long ahora) {
        if (!Double.isFinite(tempNueva)) return;
        this.tempC = tempNueva;
        this.ultimoTick = ahora;
        setChanged();
    }

    public void limpiar() {
        pepitas = 0;
        tempC = ModeloTemperatura.AMBIENTE_C;
        ultimoTick = 0L;
        setChanged();
    }

    @Override
    public void setLevel(net.minecraft.world.level.Level level) {
        super.setLevel(level);
        if (level instanceof net.minecraft.server.level.ServerLevel sl && tieneDatosActivos()) {
            com.angel.erosionflow.temperatura.FundidosActivos.registrarCargada(
                    sl, getBlockPos(), this);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!tieneDatosActivos()) {
            tag.remove(TAG_PEPITAS);
            tag.remove(TAG_TEMP);
            tag.remove(TAG_TICK);
            return;
        }
        tag.putInt(TAG_PEPITAS, pepitas);
        tag.putDouble(TAG_TEMP, tempC);
        tag.putLong(TAG_TICK, ultimoTick);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (getBlockState().getBlock() instanceof MoltenMetalBlock m) materialId = m.materialId();
        pepitas = Math.max(0, Math.min(MetalPepitas.PEPITAS_BLOQUE, tag.getInt(TAG_PEPITAS)));
        tempC = tag.contains(TAG_TEMP) ? tag.getDouble(TAG_TEMP) : ModeloTemperatura.AMBIENTE_C;
        if (!Double.isFinite(tempC)) tempC = ModeloTemperatura.AMBIENTE_C;
        ultimoTick = tag.getLong(TAG_TICK);
        if (pepitas <= 0) {
            pepitas = 0;
            tempC = ModeloTemperatura.AMBIENTE_C;
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        saveAdditional(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
