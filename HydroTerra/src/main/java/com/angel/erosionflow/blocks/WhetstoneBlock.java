package com.angel.erosionflow.blocks;

import com.angel.erosionflow.cobre.FiloHerramienta;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Piedra de afilar sencilla de la Edad del Cobre (H18-F2): clic derecho con
 * una herramienta de cobre o bronce devuelve hasta 40 puntos de filo (máx.
 * 100) a cambio de 1 de durabilidad; no repara la durabilidad restante.
 */
public class WhetstoneBlock extends Block {
    public WhetstoneBlock(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        ItemStack stack = player.getItemInHand(hand);
        String id = com.angel.erosionflow.temperatura.Termica.idItem(stack);
        if (stack.isEmpty() || !FiloHerramienta.esHerramientaAfilable(id)) {
            player.displayClientMessage(Component.translatable("mensaje.erosionflow.afilar_solo_herramientas"), true);
            return InteractionResult.CONSUME;
        }
        int filo = FiloHerramienta.leer(stack);
        if (!FiloHerramienta.puedeAfilar(filo)) {
            player.displayClientMessage(Component.translatable("mensaje.erosionflow.afilar_ya"), true);
            return InteractionResult.CONSUME;
        }
        int nuevo = FiloHerramienta.afilar(filo);
        FiloHerramienta.escribir(stack, nuevo);
        if (!player.isCreative()) {
            stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        }
        if (level instanceof ServerLevel sl) {
            sl.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.8F, 1.1F);
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT,
                    pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5,
                    6, 0.2, 0.1, 0.2, 0.02);
        }
        player.displayClientMessage(Component.translatable("mensaje.erosionflow.afilado",
                filo, nuevo, player.isCreative() ? 0 : 1), true);
        return InteractionResult.CONSUME;
    }
}
