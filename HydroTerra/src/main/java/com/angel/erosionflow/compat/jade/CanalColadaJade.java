package com.angel.erosionflow.compat.jade;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.canales.CanalColadaLogica;
import com.angel.erosionflow.multiblock.CanalColadaBlockEntity;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Jade del canal de colada (H3-F11): metal, mB, temperatura, tapón y límite nivel 1. */
public class CanalColadaJade implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    public static final CanalColadaJade INSTANCE = new CanalColadaJade();

    private CanalColadaJade() {}

    @Override
    public ResourceLocation getUid() {
        return new ResourceLocation(ErosionFlow.MODID, "canal_colada");
    }

    @Override
    public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
        BlockEntity be = accessor.getBlockEntity();
        if (!(be instanceof CanalColadaBlockEntity c)) return;
        tag.putString("Material", c.material());
        tag.putDouble("Mb", c.mb());
        tag.putDouble("TempC", c.tempC());
        tag.putBoolean("Tapon", c.tapon());
        tag.putDouble("LimiteC", CanalColadaLogica.limiteTemperatura());
        tag.putDouble("Capacidad", CanalColadaLogica.capacidad());
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag tag = accessor.getServerData();
        if (!tag.contains("Capacidad")) return;
        String mat = tag.getString("Material");
        double mb = tag.getDouble("Mb");
        double temp = tag.getDouble("TempC");
        if (tag.getBoolean("Tapon") && !mat.isEmpty()) {
            tooltip.add(Component.translatable("jade.erosionflow.canal_tapon",
                    Component.translatable("fluid.erosionflow.molten_" + mat),
                    Math.round(mb)).withStyle(ChatFormatting.GOLD));
        } else if (!mat.isEmpty() && mb > 1e-6) {
            tooltip.add(Component.translatable("jade.erosionflow.canal_metal",
                    Component.translatable("fluid.erosionflow.molten_" + mat),
                    Math.round(mb),
                    ModeloTemperatura.formatearCelsius(temp)).withStyle(ChatFormatting.AQUA));
        } else {
            tooltip.add(Component.translatable("jade.erosionflow.canal_vacio").withStyle(ChatFormatting.GRAY));
        }
        if (!mat.isEmpty() && mb > 1e-6) {
            var material = com.angel.erosionflow.materiales.Materiales.tablaActiva().porId(mat).orElse(null);
            tooltip.add(tag.getBoolean("Tapon")
                    ? com.angel.erosionflow.temperatura.FormatoTemperatura.linea(temp, material)
                    : com.angel.erosionflow.temperatura.FormatoTemperatura.lineaFundida(temp, material));
        }
        tooltip.add(Component.translatable("jade.erosionflow.canal_limite",
                ModeloTemperatura.formatearCelsius(tag.getDouble("LimiteC"))).withStyle(ChatFormatting.DARK_GRAY));
    }
}
