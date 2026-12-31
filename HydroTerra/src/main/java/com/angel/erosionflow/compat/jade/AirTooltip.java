package com.angel.erosionflow.compat.jade;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.atmos.AtmosGas;
import com.angel.erosionflow.atmos.AtmosphereTicker;
import com.angel.erosionflow.blocks.GasConcentrationBlock;
import com.angel.erosionflow.blocks.SmogLayerBlock;
import com.angel.erosionflow.client.ClientAirCache;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * Tooltip de Jade para ErosionFlow. Todo sale del cliente (blockstate +
 * {@code ClientAirCache} ya sincronizada): cero paquetes Jade, cero
 * block entities, funciona sin dato de servidor.
 */
public class AirTooltip implements IBlockComponentProvider {
    @Override
    public ResourceLocation getUid() {
        return new ResourceLocation(ErosionFlow.MODID, "air_quality");
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        BlockState state = accessor.getBlockState();
        Block block = state.getBlock();
        if (block instanceof SmogLayerBlock layer) {
            tooltip.add(JadeText.layers(layer.gas(),
                    state.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS)));
        } else if (block instanceof GasConcentrationBlock conc) {
            tooltip.add(JadeText.concentration(conc.gas(),
                    state.getValue(GasConcentrationBlock.LEVEL)));
        } else if (block instanceof com.angel.erosionflow.blocks.AcidPuddleBlock) {
            tooltip.add(JadeText.acidLayers(
                    state.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS)));
        } else if (block instanceof com.angel.erosionflow.blocks.AcidWaterBlock) {
            tooltip.add(JadeText.acidLayers(
                    com.angel.erosionflow.corrode.PuddleRule.concForLevel(
                            state.getValue(net.minecraft.world.level.block.LiquidBlock.LEVEL))));
        } else {
            AtmosGas emitted = emittedGas(state, accessor);
            if (emitted == null) return;
            tooltip.add(JadeText.emits(emitted));
        }
        BlockPos pos = accessor.getPosition();
        int[] v = ClientAirCache.levels(new ChunkPos(pos));
        Component air = JadeText.airLine(v);
        if (air != null) tooltip.add(air);
    }

    /**
     * Gas que emite el bloque mirado (null si no emite). Primero el
     * block entity (cubre subclases de hornos de otros mods), si no hay,
     * inferencia por blockstate vainilla.
     */
    static AtmosGas emittedGas(BlockState state, BlockAccessor accessor) {
        if (accessor.getBlockEntity() != null) {
            AtmosGas viaBe = AtmosphereTicker.emitterLayerGas(accessor.getBlockEntity());
            if (viaBe != null) return viaBe;
        }
        if (!state.hasProperty(BlockStateProperties.LIT) || !state.getValue(BlockStateProperties.LIT)) {
            return null;
        }
        if (state.is(Blocks.BLAST_FURNACE) || state.is(Blocks.SOUL_FIRE) || state.is(Blocks.MAGMA_BLOCK)) {
            return AtmosGas.SO2;
        }
        if (state.is(Blocks.FURNACE) || state.is(Blocks.SMOKER)) return AtmosGas.CO2;
        if (state.is(Blocks.CAMPFIRE)) return AtmosGas.CO2;
        if (state.is(Blocks.FIRE)) return AtmosGas.CO2;
        // Hornos de otros mods con LIT pero sin BE accesible: CO2 genérico.
        if (accessor.getBlock() instanceof AbstractFurnaceBlock
                || accessor.getBlock() instanceof CampfireBlock) return AtmosGas.CO2;
        return null;
    }
}
