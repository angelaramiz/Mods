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
    public static final String TAG_OXIDACION = "Oxidacion";
    public static final String TAG_PERDIDA_MB = "PerdidaMb";
    public static final String TAG_PERDIDA_BASE_MB = "PerdidaBaseMb";
    /** H3-F15/F20 fix ronda 1: material guardado en NBT (compatibilidad hacia atrás). */
    public static final String TAG_MATERIAL = "Material";

    private final String materialInicial;
    private String materialId = "";
    private int pepitas = 0;
    private double tempC = ModeloTemperatura.AMBIENTE_C;
    private long ultimoTick = 0L;
    private double oxidacion = 0.0;
    private int perdidaMb = 0;
    private int perdidaBaseMb = 0;

    public MoltenMetalBlockEntity(BlockPos pos, BlockState state) {
        super(com.angel.erosionflow.registry.EFBlockEntities.MOLTEN_METAL.get(), pos, state);
        // El constructor recibe el BlockState de la sección/NBT; se guarda
        // como respaldo para saves viejos sin tag Material. Nunca se consulta
        // el nivel desde aquí (setLevel/load corren durante la carga del chunk).
        String mat = state != null && state.getBlock() instanceof MoltenMetalBlock m
                ? m.materialId() : "";
        this.materialInicial = mat;
        this.materialId = mat;
    }

    public String materialId() {
        if ((materialId == null || materialId.isEmpty()) && !materialInicial.isEmpty()) {
            materialId = materialInicial;
        }
        return materialId == null ? "" : materialId;
    }

    /**
     * H3-F15/F20 fix ronda 1: lee el material del NBT nuevo («Material») con
     * compatibilidad hacia atrás; en saves viejos usa el BlockState recibido
     * por el constructor. Helper puro para probar ambos caminos.
     */
    public static String materialDesdeNbt(CompoundTag tag, String materialInicial) {
        String guardado = tag == null ? "" : tag.getString(TAG_MATERIAL);
        if (guardado != null && !guardado.isEmpty()) return guardado;
        return materialInicial == null ? "" : materialInicial;
    }

    public int pepitas() { return pepitas; }
    public double tempC() { return tempC; }
    public long ultimoTick() { return ultimoTick; }
    public double oxidacion() { return oxidacion; }
    public int perdidaMb() { return perdidaMb; }
    public int perdidaBaseMb() { return perdidaBaseMb; }
    public boolean tieneDatosActivos() { return pepitas > 0 && !materialId().isEmpty(); }

    /** H3-F20: estado de oxidación heredado/mantenido por la celda activa. */
    public void fijarOxidacion(double oxidacionNueva, int perdidaNueva, int baseNueva) {
        this.oxidacion = Math.max(0.0, Math.min(100.0,
                Double.isFinite(oxidacionNueva) ? oxidacionNueva : 0.0));
        this.perdidaMb = Math.max(0, perdidaNueva);
        this.perdidaBaseMb = Math.max(0, Math.min(this.perdidaMb, baseNueva));
        setChanged();
    }

    public void actualizarOxidacion(double oxidacionNueva, int perdidaNueva, int baseNueva) {
        boolean cambio = Math.abs(oxidacionNueva - oxidacion) > 1e-9
                || perdidaNueva != perdidaMb || baseNueva != perdidaBaseMb;
        if (cambio) {
            fijarOxidacion(oxidacionNueva, perdidaNueva, baseNueva);
        }
    }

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
        oxidacion = 0.0;
        perdidaMb = 0;
        perdidaBaseMb = 0;
        setChanged();
    }

    @Override
    public void setLevel(net.minecraft.world.level.Level level) {
        super.setLevel(level);
        // H3-F15/F20 fix ronda 1: registrarCargada ya no consulta el nivel;
        // es seguro llamarlo aquí aunque el chunk aún se esté deserializando.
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
            tag.remove(TAG_OXIDACION);
            tag.remove(TAG_PERDIDA_MB);
            tag.remove(TAG_PERDIDA_BASE_MB);
            tag.remove(TAG_MATERIAL);
            return;
        }
        tag.putString(TAG_MATERIAL, materialId());
        tag.putInt(TAG_PEPITAS, pepitas);
        tag.putDouble(TAG_TEMP, tempC);
        tag.putLong(TAG_TICK, ultimoTick);
        if (oxidacion > 0.0) tag.putDouble(TAG_OXIDACION, oxidacion);
        else tag.remove(TAG_OXIDACION);
        if (perdidaMb > 0) tag.putInt(TAG_PERDIDA_MB, perdidaMb);
        else tag.remove(TAG_PERDIDA_MB);
        if (perdidaBaseMb > 0) tag.putInt(TAG_PERDIDA_BASE_MB, perdidaBaseMb);
        else tag.remove(TAG_PERDIDA_BASE_MB);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        // Sin consultar el nivel/BlockEntity: NBT nuevo o BlockState del constructor.
        materialId = materialDesdeNbt(tag, materialInicial);
        pepitas = Math.max(0, Math.min(MetalPepitas.PEPITAS_BLOQUE, tag.getInt(TAG_PEPITAS)));
        tempC = tag.contains(TAG_TEMP) ? tag.getDouble(TAG_TEMP) : ModeloTemperatura.AMBIENTE_C;
        if (!Double.isFinite(tempC)) tempC = ModeloTemperatura.AMBIENTE_C;
        ultimoTick = tag.getLong(TAG_TICK);
        oxidacion = tag.contains(TAG_OXIDACION) ? tag.getDouble(TAG_OXIDACION) : 0.0;
        if (!Double.isFinite(oxidacion)) oxidacion = 0.0;
        oxidacion = Math.max(0.0, Math.min(100.0, oxidacion));
        perdidaMb = Math.max(0, tag.getInt(TAG_PERDIDA_MB));
        perdidaBaseMb = Math.max(0, Math.min(perdidaMb, tag.getInt(TAG_PERDIDA_BASE_MB)));
        if (pepitas <= 0) {
            pepitas = 0;
            tempC = ModeloTemperatura.AMBIENTE_C;
            oxidacion = 0.0;
            perdidaMb = 0;
            perdidaBaseMb = 0;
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
