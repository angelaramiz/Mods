package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.blocks.BessemerControllerBlock;
import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** BlockEntity de la válvula de sangrado lateral del Bessemer (H12-F2). */
public class BessemerValveBlockEntity extends BlockEntity {
    private BlockPos controlador;

    public BessemerValveBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.BESSEMER_VALVE.get(), pos, state);
    }

    public BlockPos controlador() {
        return controlador;
    }

    public void setControlador(BlockPos pos) {
        this.controlador = pos == null ? null : pos.immutable();
        setChanged();
    }

    /** Busca el controlador enlazado o, si falta (colocada a mano), uno cercano. */
    public BessemerControllerBlockEntity resolver(Level level) {
        if (level == null) return null;
        if (controlador != null && level.getBlockEntity(controlador) instanceof BessemerControllerBlockEntity c) {
            return c;
        }
        BlockPos p = getBlockPos();
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-5, -4, -5), p.offset(5, 4, 5))) {
            if (level.getBlockEntity(q) instanceof BessemerControllerBlockEntity c) {
                BessemerValveBlockEntity e = this;
                if (level.getBlockState(q).getBlock() instanceof BessemerControllerBlock) {
                    controlador = q.immutable();
                    return c;
                }
            }
        }
        return null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (controlador != null) {
            tag.putLong("Controlador", controlador.asLong());
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        controlador = tag.contains("Controlador") ? BlockPos.of(tag.getLong("Controlador")) : null;
    }
}
