package com.angel.erosionflow.blocks;

import com.angel.erosionflow.temperatura.AireForzado;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Fuelle manual (H3-F3): al usarlo inyecta aire forzado durante unos segundos
 * en el propio bloque; las fuentes adyacentes (carbón, coque, crisol) suben
 * a su máximo con aire forzado. No usa energía animal.
 */
public class BellowsBlock extends Block {
    public BellowsBlock(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                 Player player, InteractionHand hand, BlockHitResult hit) {
        if (level instanceof ServerLevel sl) {
            int dur = AireForzado.duracionTicks();
            AireForzado.activar(sl, pos, dur);
            sl.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.55F, 1.35F);
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD,
                    pos.getX() + 0.5, pos.getY() + 0.55, pos.getZ() + 0.5,
                    4, 0.18, 0.1, 0.18, 0.015);
            if (player instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.translatable("message.erosionflow.fuelle", dur / 20), true);
            }
            return InteractionResult.CONSUME;
        }
        return InteractionResult.SUCCESS;
    }
}
