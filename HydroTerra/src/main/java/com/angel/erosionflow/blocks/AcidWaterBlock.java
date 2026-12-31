package com.angel.erosionflow.blocks;

import com.angel.erosionflow.corrode.PuddleRule;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;

import java.util.function.Supplier;

/**
 * Agua ácida en el mundo: fluido de verdad (la física —niveles,
 * caídas, remansos— la pone vainilla). Encima, reglas del mod por
 * CONCENTRACIÓN (nivel de fluido 1-8, misma escala que las capas):
 * corroe el lecho, se evapora al escampar, frena y quema a 4+.
 * Sin cubo no habría recogida; con cubeta (ver EFItems) sí.
 */
public class AcidWaterBlock extends LiquidBlock {
    public AcidWaterBlock(Supplier<? extends net.minecraft.world.level.material.FlowingFluid> fluid) {
        super(fluid, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).replaceable()
                .noCollission().strength(100.0F).noLootTable().noOcclusion()
                .pushReaction(PushReaction.DESTROY).sound(SoundType.EMPTY).randomTicks());
    }

    @Override
    public boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int conc = PuddleRule.concForLevel(state.getValue(LiquidBlock.LEVEL));
        // 1. Deslava el lecho (más concentración, más mordiente). El suelo
        // blando tira dos veces (se deslava al doble de ritmo que la roca).
        // El LODO líquido solo nace de 4+: sin eso, cada charco sería una
        // fábrica de fuentes y el mundo se inunda.
        BlockPos below = pos.below();
        Block target = level.getBlockState(below).getBlock();
        int rolls = com.angel.erosionflow.corrode.AcidChain.isSoftSoil(target) ? 2 : 1;
        for (int r = 0; r < rolls; r++) {
            if (random.nextInt(100) < PuddleRule.corrodePercent(conc)) {
                if (com.angel.erosionflow.corrode.AcidChain.liquefies(target) && conc >= 4) {
                    com.angel.erosionflow.corrode.AcidChain.maybeDropDebris(
                            level, below, target, random);
                    level.setBlock(below,
                            com.angel.erosionflow.blocks.EFBlocks.ACID_MUD.get().defaultBlockState()
                                    .setValue(LiquidBlock.LEVEL, 4), 3);
                    break;
                } else if (!com.angel.erosionflow.corrode.AcidChain.liquefies(target)) {
                    Block result = com.angel.erosionflow.corrode.AcidChain.next(target);
                    if (result != null) {
                        com.angel.erosionflow.corrode.AcidChain.maybeDropDebris(
                                level, below, target, random);
                        level.setBlock(below, result.defaultBlockState(), 3);
                        break;
                    }
                }
            }
        }
        // 2. Se evapora (rápido al escampar, lento con lluvia).
        if (random.nextInt(100) < PuddleRule.evaporatePercent(conc, level.isRaining())) {
            level.removeBlock(pos, false);
        }
    }

    /** Vadeo ácido: frena como líquido espeso y a 4+ quema (igual que el charco). */
    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        entity.makeStuckInBlock(state, new Vec3(0.7D, 1.0D, 0.7D));
        if (level.isClientSide) return;
        if (!(entity instanceof net.minecraft.world.entity.LivingEntity living)) return;
        if (entity instanceof net.minecraft.world.entity.player.Player player
                && (player.isCreative() || player.isSpectator())) return;
        if (PuddleRule.concForLevel(state.getValue(LiquidBlock.LEVEL)) >= 4
                && entity.tickCount % 40 == 0) {
            living.hurt(level.damageSources().magic(), 1.0F);
        }
    }
}
