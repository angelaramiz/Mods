package com.angel.erosionflow.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import java.util.function.Supplier;

/**
 * Bloque del lodo ácido (fluido espeso y corto). El flujo lo pone la
 * física vainilla (cuesta abajo, lagunas, ríos). Además deslava: con
 * lluvia, cada randomTick corroe un vecino al azar (incluido abajo:
 * el cauce se hunde solo). Sin lluvia el lodo queda quieto.
 */
public class AcidMudFluidBlock extends LiquidBlock {
    public AcidMudFluidBlock(Supplier<? extends net.minecraft.world.level.material.FlowingFluid> fluid) {
        super(fluid, BlockBehaviour.Properties.of().mapColor(MapColor.STONE).replaceable()
                .noCollission().strength(100.0F).noLootTable().noOcclusion()
                .pushReaction(PushReaction.DESTROY).sound(SoundType.EMPTY).randomTicks());
    }

    @Override
    public boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // Con lluvia deslava hacia abajo (el cauce se hunde; a los lados
        // se encarga el flujo): así el crecimiento es lineal y no
        // exponencial. Al escampar se seca a tierra (el lodo no es
        // eterno: cierra el ciclo tierra->lodo->tierra).
        if (level.isRaining()) {
            BlockPos below = pos.below();
            Block target = level.getBlockState(below).getBlock();
            if (com.angel.erosionflow.corrode.AcidChain.liquefies(target)) {
                level.setBlock(below,
                        com.angel.erosionflow.blocks.EFBlocks.ACID_MUD.get().defaultBlockState()
                                .setValue(LiquidBlock.LEVEL, 4), 3);
            } else {
                Block result = com.angel.erosionflow.corrode.AcidChain.next(target);
                if (result != null) {
                    level.setBlock(below, result.defaultBlockState(), 3);
                }
            }
            return;
        }
        if (random.nextInt(100) < 60) {
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), 3);
        }
    }
}
