package com.angel.erosionflow.client;

import com.angel.erosionflow.multiblock.MoldBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Dibuja la pieza solidificada dentro del molde (H3-F7). */
public class MoldRenderer implements BlockEntityRenderer<MoldBlockEntity> {
    public MoldRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(MoldBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light, int overlay) {
        ItemStack pieza = be.pieza();
        if (pieza.isEmpty()) return;
        Level level = be.getLevel();
        if (level == null) return;
        BlockState state = be.getBlockState();
        pose.pushPose();
        pose.translate(0.5, 1.08, 0.5);
        // adaptar tamaño al molde: lingote/lámina pequeños, bloque grande
        double escala = be.mB() > 0 ? 0.38 : 0.46;
        // si el BE ya tiene pieza, su capacidad se lee del bloque
        double cap = (state.getBlock() instanceof com.angel.erosionflow.blocks.MoldBlock m)
                ? m.capacidadMb() : 144.0;
        pose.scale((float) escala, (float) escala, (float) escala);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(45f));
        Minecraft.getInstance().getItemRenderer().renderStatic(pieza,
                com.angel.erosionflow.blocks.MoldBlock.Tipo.BLOQUE.capacidadMb() == cap
                        ? ItemDisplayContext.NONE : ItemDisplayContext.GUI,
                light == 0 ? 0xF000F0 : light, OverlayTexture.NO_OVERLAY,
                pose, buffers, level, 0);
        pose.popPose();
    }
}
