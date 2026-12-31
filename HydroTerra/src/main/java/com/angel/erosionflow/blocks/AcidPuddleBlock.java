package com.angel.erosionflow.blocks;

import com.angel.erosionflow.corrode.CorrosionRule;
import com.angel.erosionflow.corrode.PuddleRule;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.LootParams;

import java.util.List;

/**
 * Charco ácido LEGADO (capas 1-8 estilo nieve). Desde el fluido, la
 * lluvia ya no pone capas: pone fuentes de agua ácida. Los charcos
 * viejos se autoconvierten a fluido en su randomTick (sin perder el
 * ácido). Se mantiene el registro para no romper mundos.
 */
public class AcidPuddleBlock extends SnowLayerBlock {
    public AcidPuddleBlock() {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).replaceable()
                .noCollission().strength(-1.0F, 3600000.0F).sound(SoundType.SNOW).noOcclusion()
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos) -> false));
    }

    /** No flota: exige suelo (al romperse el apoyo, la nieve lo quita sola). */
    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return !level.getBlockState(pos.below()).isAir();
    }

    @Override
    public boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // Legado: la capa se vuelve fuente de agua ácida (la lluvia ya
        // no pone capas y el fluido se extiende solo).
        level.setBlock(pos, EFBlocks.ACID_WATER.get().defaultBlockState(), 3);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of();
    }

    /** Vadeo ácido: frena como un líquido espeso y a 4+ capas quema.
     * El freno corre en ambos lados (como la baya dulce); el daño solo
     * en servidor. Creativo/espectador, exentos. */
    @Override
    public void entityInside(BlockState state, net.minecraft.world.level.Level level,
            BlockPos pos, net.minecraft.world.entity.Entity entity) {
        entity.makeStuckInBlock(state, new net.minecraft.world.phys.Vec3(0.7D, 1.0D, 0.7D));
        if (level.isClientSide) return;
        if (!(entity instanceof net.minecraft.world.entity.LivingEntity living)) return;
        if (entity instanceof net.minecraft.world.entity.player.Player player
                && (player.isCreative() || player.isSpectator())) return;
        if (state.getValue(LAYERS) >= 4 && entity.tickCount % 40 == 0) {
            living.hurt(level.damageSources().magic(), 1.0F);
        }
    }
}
