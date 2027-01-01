package com.angel.erosionflow.compat.jade;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.cobre.ControladoresMarco;
import com.angel.erosionflow.multiblock.FrameControllerBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade del controlador de marcos (H18-F5): muestra si la estructura es
 * válida o el motivo exacto del fallo con el bloque y sus coordenadas, más
 * altura, carga, temperatura y límites. El marco de cobre muestra su
 * temperatura y límites en {@link TemperaturaJade}.
 */
public class EstructuraJade implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    public static final EstructuraJade INSTANCE = new EstructuraJade();

    private EstructuraJade() {}

    @Override
    public ResourceLocation getUid() {
        return new ResourceLocation(ErosionFlow.MODID, "estructura_marco");
    }

    @Override
    public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
        BlockEntity be = accessor.getBlockEntity();
        if (!(be instanceof FrameControllerBlockEntity c)) return;
        if (!c.validado() && accessor.getLevel() instanceof ServerLevel sl) {
            ControladoresMarco.validarYActualizar(sl, accessor.getPosition());
        }
        tag.putBoolean("Valida", c.valida());
        tag.putString("Motivo", c.motivo());
        tag.putString("Tier", c.tier());
        tag.putInt("Altura", c.altura());
        tag.putInt("Carga", c.carga());
        tag.putDouble("TempMaxC", c.tempMaxC());
        tag.putInt("AlturaMax", c.alturaMax());
        tag.putInt("CargaMax", c.cargaMax());
        tag.putDouble("TempMaxLimC", c.tempMaxLimC());
        if (c.tieneFallo()) {
            tag.putBoolean("TieneFallo", true);
            tag.putInt("FalloX", c.falloX());
            tag.putInt("FalloY", c.falloY());
            tag.putInt("FalloZ", c.falloZ());
            tag.putString("FalloBloque", c.falloBloqueKey());
        }
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag tag = accessor.getServerData();
        if (!tag.contains("AlturaMax")) return;
        boolean valida = tag.getBoolean("Valida");
        int altura = tag.getInt("Altura"), carga = tag.getInt("Carga");
        int alturaMax = tag.getInt("AlturaMax"), cargaMax = tag.getInt("CargaMax");
        String temp = ControladoresMarco.fmt(tag.getDouble("TempMaxC"));
        String tempLim = ControladoresMarco.fmt(tag.getDouble("TempMaxLimC"));
        if (valida) {
            tooltip.add(Component.translatable("jade.erosionflow.marco_valido",
                    altura, alturaMax, carga, cargaMax, temp, tempLim).withStyle(ChatFormatting.GREEN));
        } else {
            String motivo = tag.getString("Motivo");
            Component razon = switch (motivo) {
                case "altura" -> Component.translatable("motivo.erosionflow.altura", altura, alturaMax);
                case "carga" -> Component.translatable("motivo.erosionflow.carga", carga, cargaMax);
                case "temperatura" -> Component.translatable("motivo.erosionflow.temperatura", temp, tempLim);
                default -> Component.translatable("motivo.erosionflow." + motivo);
            };
            tooltip.add(Component.translatable("jade.erosionflow.marco_invalido",
                    razon, Component.translatable(tag.getString("FalloBloque")),
                    tag.getInt("FalloX"), tag.getInt("FalloY"), tag.getInt("FalloZ"))
                    .withStyle(ChatFormatting.RED));
            tooltip.add(Component.translatable("jade.erosionflow.marco_medidas",
                    altura, alturaMax, carga, cargaMax, temp, tempLim).withStyle(ChatFormatting.GRAY));
        }
    }
}
