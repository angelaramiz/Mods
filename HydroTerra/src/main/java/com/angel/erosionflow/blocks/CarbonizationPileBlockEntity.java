package com.angel.erosionflow.blocks;

import com.angel.erosionflow.atmos.ApiEmisiones;
import com.angel.erosionflow.cobre.CarbonizacionLogica;
import com.angel.erosionflow.cobre.EmisionesH18;
import com.angel.erosionflow.cobre.EstadoPila;
import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * BlockEntity de la pila de carbonización (H18-F1). Sin ticker: el avance se
 * calcula por gameTime al consultar o cargar el bloque. Un bloque vacío no
 * guarda claves.
 */
public class CarbonizationPileBlockEntity extends BlockEntity {
    private EstadoPila estado = new EstadoPila();

    public CarbonizationPileBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.CARBONIZATION_PILE.get(), pos, state);
    }

    public int troncos() { return estado.troncos(); }
    public boolean listo() { return estado.listo(); }

    private static double multiplicador() {
        try {
            return EFConfig.MULTIPLICADOR_TIEMPO.get();
        } catch (RuntimeException | LinkageError sinConfig) {
            return 1.0;
        }
    }

    private static int ticksBase() {
        try {
            return EFConfig.CARBONIZACION_TICKS.get();
        } catch (RuntimeException | LinkageError sinConfig) {
            return CarbonizacionLogica.TICKS_BASE;
        }
    }

    public double progreso(long ahora) {
        return estado.progreso(ahora, multiplicador(), ticksBase());
    }

    public void agregarTronco(long ahora) {
        estado.agregarTronco(ahora);
        setChanged();
    }

    /** Avance por tiempo transcurrido y humo único al completar (vía ApiEmisiones). */
    public boolean actualizar(ServerLevel sl, long ahora) {
        boolean cambio = estado.actualizar(ahora, multiplicador(), ticksBase());
        if (estado.reclamarEmision()) {
            ApiEmisiones.emitirTasa(sl, worldPosition, EmisionesH18.tasaCarbonizacion());
            sl.sendParticles(ParticleTypes.LARGE_SMOKE,
                    worldPosition.getX() + 0.5, worldPosition.getY() + 0.8, worldPosition.getZ() + 0.5,
                    10, 0.3, 0.2, 0.3, 0.015);
            cambio = true;
        }
        if (cambio) {
            setChanged();
            sincronizar(sl);
        }
        return cambio;
    }

    public void cobrar() {
        estado.cobrar();
        setChanged();
    }

    public void sincronizar(ServerLevel sl) {
        BlockState st = sl.getBlockState(worldPosition);
        if (!(st.getBlock() instanceof CarbonizationPileBlock)) return;
        int nuevo = estado.listo() ? 2 : (estado.troncos() > 0 ? 1 : 0);
        if (st.getValue(CarbonizationPileBlock.ESTADO) != nuevo) {
            sl.setBlock(worldPosition, st.setValue(CarbonizationPileBlock.ESTADO, nuevo), 3);
        }
        sl.sendBlockUpdated(worldPosition, sl.getBlockState(worldPosition),
                sl.getBlockState(worldPosition), 3);
    }

    public void soltarContenido(ServerLevel sl, BlockPos pos, boolean estabaListo) {
        if (estabaListo) {
            Block.popResource(sl, pos, new ItemStack(Items.CHARCOAL, estado.troncos()));
        } else if (estado.troncos() > 0) {
            Block.popResource(sl, pos, new ItemStack(Items.OAK_LOG, estado.troncos()));
        }
        cobrar();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!(level instanceof ServerLevel sl)) return;
        var servidor = sl.getServer();
        if (servidor == null) return;
        // H18 fix ronda 2: no consultar level.getBlockEntity() desde setLevel()/
        // execute(), porque en el hilo del servidor execute() es síncrono y el
        // chunk aún no ha registrado este BlockEntity (recreaba otro -> recursión).
        // Forge llama a onLoad() tras registrarlo; además lo diferimos al
        // siguiente tick para no tocar el chunk a mitad de carga.
        servidor.tell(new net.minecraft.server.TickTask(servidor.getTickCount() + 1, () -> {
            if (!isRemoved() && sl.isLoaded(worldPosition)
                    && sl.getBlockEntity(worldPosition) == this) {
                actualizar(sl, sl.getGameTime());
            }
        }));
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.merge(estado.guardar());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        estado = EstadoPila.cargar(tag);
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
