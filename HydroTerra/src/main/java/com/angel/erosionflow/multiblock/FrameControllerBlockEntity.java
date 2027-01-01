package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.blocks.FrameControllerBlock;
import com.angel.erosionflow.cobre.ControladoresMarco;
import com.angel.erosionflow.cobre.ValidadorEstructura;
import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * BlockEntity del controlador mínimo de marcos (H18-F5). Guarda el último
 * resultado de validación (para Jade y el chat); la validación solo se
 * ejecuta al cambiar la estructura o al cruzar un marco el umbral térmico.
 */
public class FrameControllerBlockEntity extends BlockEntity {
    private boolean validado = false;
    private boolean valida = false;
    private String motivo = "sin_marcos";
    private String tier = "cobre";
    private int altura = 0;
    private int carga = 0;
    private double tempMaxC = 20.0;
    private int alturaMax = 10;
    private int cargaMax = 64;
    private double tempMaxLimC = 300.0;
    private boolean tieneFallo = false;
    private int falloX = 0, falloY = 0, falloZ = 0;
    private String falloBloqueKey = "";

    public FrameControllerBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.FRAME_CONTROLLER.get(), pos, state);
    }

    public boolean validado() { return validado; }
    public boolean valida() { return valida; }
    public String motivo() { return motivo; }
    public String tier() { return tier; }
    public int altura() { return altura; }
    public int carga() { return carga; }
    public double tempMaxC() { return tempMaxC; }
    public int alturaMax() { return alturaMax; }
    public int cargaMax() { return cargaMax; }
    public double tempMaxLimC() { return tempMaxLimC; }
    public boolean tieneFallo() { return tieneFallo; }
    public int falloX() { return falloX; }
    public int falloY() { return falloY; }
    public int falloZ() { return falloZ; }
    public String falloBloqueKey() { return falloBloqueKey; }

    public void aplicar(ValidadorEstructura.Resultado r, String falloKey) {
        if (r == null) return;
        boolean cambio = !validado || valida != r.valida() || !motivo.equals(r.motivo().id())
                || altura != r.altura() || carga != r.carga()
                || Double.compare(tempMaxC, r.tempMaxC()) != 0
                || alturaMax != r.limites().alturaMax() || cargaMax != r.limites().cargaMax()
                || Double.compare(tempMaxLimC, r.limites().tempMaxC()) != 0
                || tieneFallo != r.tieneFallo() || falloX != r.falloX() || falloY != r.falloY()
                || falloZ != r.falloZ()
                || !String.valueOf(falloBloqueKey).equals(String.valueOf(falloKey));
        validado = true;
        valida = r.valida();
        motivo = r.motivo().id();
        tier = r.tier() == null ? "cobre" : r.tier().id();
        altura = r.altura();
        carga = r.carga();
        tempMaxC = r.tempMaxC();
        alturaMax = r.limites().alturaMax();
        cargaMax = r.limites().cargaMax();
        tempMaxLimC = r.limites().tempMaxC();
        tieneFallo = r.tieneFallo();
        falloX = r.falloX(); falloY = r.falloY(); falloZ = r.falloZ();
        falloBloqueKey = falloKey == null ? "" : falloKey;
        if (cambio) setChanged();
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        if (level instanceof ServerLevel sl) {
            ControladoresMarco.registrar(sl, getBlockPos());
            ControladoresMarco.solicitar(sl, getBlockPos());
        }
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel sl) ControladoresMarco.quitar(sl, getBlockPos());
        super.setRemoved();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!validado) return;
        tag.putBoolean("Valida", valida);
        tag.putString("Motivo", motivo);
        tag.putString("Tier", tier);
        tag.putInt("Altura", altura);
        tag.putInt("Carga", carga);
        tag.putDouble("TempMaxC", tempMaxC);
        tag.putInt("AlturaMax", alturaMax);
        tag.putInt("CargaMax", cargaMax);
        tag.putDouble("TempMaxLimC", tempMaxLimC);
        tag.putBoolean("TieneFallo", tieneFallo);
        tag.putInt("FalloX", falloX); tag.putInt("FalloY", falloY); tag.putInt("FalloZ", falloZ);
        tag.putString("FalloBloque", falloBloqueKey);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        validado = tag.contains("Motivo");
        valida = tag.getBoolean("Valida");
        motivo = tag.getString("Motivo");
        tier = tag.contains("Tier") ? tag.getString("Tier") : "cobre";
        altura = tag.getInt("Altura");
        carga = tag.getInt("Carga");
        tempMaxC = tag.getDouble("TempMaxC");
        alturaMax = tag.contains("AlturaMax") ? tag.getInt("AlturaMax") : 10;
        cargaMax = tag.contains("CargaMax") ? tag.getInt("CargaMax") : 64;
        tempMaxLimC = tag.contains("TempMaxLimC") ? tag.getDouble("TempMaxLimC") : 300.0;
        tieneFallo = tag.getBoolean("TieneFallo");
        falloX = tag.getInt("FalloX"); falloY = tag.getInt("FalloY"); falloZ = tag.getInt("FalloZ");
        falloBloqueKey = tag.getString("FalloBloque");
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
