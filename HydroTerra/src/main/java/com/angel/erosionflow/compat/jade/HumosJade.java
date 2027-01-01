package com.angel.erosionflow.compat.jade;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.atmos.ConexionHumos;
import com.angel.erosionflow.blocks.ChimeneaBlock;
import com.angel.erosionflow.blocks.FiltroBlock;
import com.angel.erosionflow.blocks.FiltroBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Jade (H6-F3): altura de chimenea, obstrucción y estado/carga del filtro. */
public class HumosJade implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    public static final HumosJade INSTANCE = new HumosJade();

    private HumosJade() {}

    @Override
    public ResourceLocation getUid() {
        return new ResourceLocation(ErosionFlow.MODID, "humos");
    }

    @Override
    public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
        if (accessor.getBlockEntity() instanceof FiltroBlockEntity be) {
            tag.putInt("FiltroCarga", be.carga());
            tag.putInt("FiltroCap", be.capacidad());
            tag.putBoolean("FiltroLleno", be.lleno());
        }
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        BlockState state = accessor.getBlockState();
        if (state.getBlock() instanceof ChimeneaBlock) {
            ConexionHumos.InfoPila info = ConexionHumos.infoPila(accessor.getLevel(), accessor.getPosition());
            tooltip.add(JadeText.chimneyHeight(info.altura()));
            if (info.obstruida()) tooltip.add(JadeText.chimneyObstructed());
        } else if (state.getBlock() instanceof FiltroBlock) {
            CompoundTag tag = accessor.getServerData();
            if (tag.contains("FiltroCarga")) {
                boolean lleno = tag.getBoolean("FiltroLleno");
                tooltip.add(JadeText.filterStatus(tag.getInt("FiltroCarga"),
                        tag.getInt("FiltroCap"), lleno));
                if (lleno) tooltip.add(JadeText.filterFull());
            }
        }
    }
}
