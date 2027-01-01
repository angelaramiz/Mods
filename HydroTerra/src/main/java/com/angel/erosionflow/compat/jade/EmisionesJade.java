package com.angel.erosionflow.compat.jade;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.atmos.Emisiones;
import com.angel.erosionflow.atmos.RegistroEmisores;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Jade (H6-F1): emisiones por segundo de un emisor activo. */
public class EmisionesJade implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    public static final EmisionesJade INSTANCE = new EmisionesJade();

    private EmisionesJade() {}

    @Override
    public ResourceLocation getUid() {
        return new ResourceLocation(ErosionFlow.MODID, "emisiones");
    }

    @Override
    public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
        Level level = accessor.getLevel();
        if (!(level instanceof ServerLevel sl)) return;
        Emisiones.Tasa tasa = RegistroEmisores.tasaActual(sl, accessor.getPosition());
        if (!tasa.vacia()) tag.putIntArray("Rates", tasa.aArreglo());
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag tag = accessor.getServerData();
        if (!tag.contains("Rates")) return;
        Emisiones.Tasa tasa = Emisiones.Tasa.deArreglo(tag.getIntArray("Rates"));
        if (tasa.vacia()) return;
        tooltip.add(JadeText.emitsRates(tasa));
    }
}
