package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.bessemer.BessemerEstructura;
import com.angel.erosionflow.blocks.BessemerControllerBlock;
import com.angel.erosionflow.multiblock.BessemerControllerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Renderer del controlador Bessemer (H12-F2). Dibuja:
 * <ul>
 *   <li>la llama sobre la boca, con color y altura según {@code llama}
 *       (azul-blanca soplando, naranja baja si está listo, roja en exceso);</li>
 *   <li>una animación de recipiente girando sobre el controlador durante la
 *       carga o la colada (estilo Create). Solo es animación del renderizador:
 *       ningún bloque real se mueve, gira ni se vuelca.</li>
 * </ul>
 */
public class BessemerRenderer implements BlockEntityRenderer<BessemerControllerBlockEntity> {
    private static final ResourceLocation FLAMA =
            new ResourceLocation(ErosionFlow.MODID, "textures/block/bessemer_flame.png");
    private static final ResourceLocation ACERO =
            new ResourceLocation(ErosionFlow.MODID, "textures/block/riveted_steel_plate.png");

    public BessemerRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(BessemerControllerBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        BlockState state = be.getBlockState();
        int llama = state.hasProperty(BessemerControllerBlock.LLAMA)
                ? state.getValue(BessemerControllerBlock.LLAMA) : 0;
        Direction facing = state.hasProperty(BessemerControllerBlock.FACING)
                ? state.getValue(BessemerControllerBlock.FACING) : Direction.NORTH;
        BlockPos pos = be.getBlockPos();
        BlockPos boca = BessemerEstructura.posBoca(pos, facing);
        int dx = boca.getX() - pos.getX(), dy = boca.getY() - pos.getY(), dz = boca.getZ() - pos.getZ();
        long gameTime = be.getLevel() == null ? 0 : be.getLevel().getGameTime();
        if (llama > 0) {
            pose.pushPose();
            pose.translate(dx, dy, dz);
            renderFlama(pose, buffers, llama, gameTime, partialTick);
            pose.popPose();
        }
        // Animación de giro SOLO visual del recipiente sobre la boca (no mueve bloques reales)
        if (be.animadorActivo()) {
            pose.pushPose();
            pose.translate(dx + 0.5, dy + 1.55 + 0.08 * Math.sin((gameTime + partialTick) * 0.15), dz + 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(((gameTime % 360) + partialTick) * 6.0f));
            pose.mulPose(Axis.ZP.rotationDegrees(18.0f));
            pose.scale(1.25f, 1.25f, 1.25f);
            pose.translate(-0.24, -0.28, -0.24);
            renderRecipiente(pose, buffers);
            pose.popPose();
        }
    }

    private static void renderFlama(PoseStack pose, MultiBufferSource buffers, int llama,
                                    long gameTime, float partial) {
        float h;
        float r, g, b, a;
        float ancho;
        switch (llama) {
            case 1 -> { h = 0.95f; ancho = 0.42f; r = 0.65f; g = 0.86f; b = 1.0f; a = 0.95f; }
            case 2 -> { h = 0.32f; ancho = 0.34f; r = 1.0f; g = 0.66f; b = 0.28f; a = 0.92f; }
            case 3 -> { h = 1.05f; ancho = 0.48f; r = 1.0f; g = 0.32f; b = 0.20f; a = 0.95f; }
            default -> { return; }
        }
        float pulso = 1.0f + 0.08f * (float) Math.sin((gameTime + partial) * 0.5);
        h *= pulso;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(FLAMA));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float cx = 0.5f, cz = 0.5f, y0 = 1.02f, y1 = y0 + h;
        // Dos planos cruzados, por ambas caras
        plano(vc, m, n, cx - ancho / 2, y0, cz, cx + ancho / 2, y0, cz,
                cx + ancho / 2, y1, cz, cx - ancho / 2, y1, cz, r, g, b, a);
        plano(vc, m, n, cx + ancho / 2, y0, cz, cx - ancho / 2, y0, cz,
                cx - ancho / 2, y1, cz, cx + ancho / 2, y1, cz, r, g, b, a);
        plano(vc, m, n, cx, y0, cz - ancho / 2, cx, y0, cz + ancho / 2,
                cx, y1, cz + ancho / 2, cx, y1, cz - ancho / 2, r, g, b, a);
        plano(vc, m, n, cx, y0, cz + ancho / 2, cx, y0, cz - ancho / 2,
                cx, y1, cz - ancho / 2, cx, y1, cz + ancho / 2, r, g, b, a);
    }

    private static void plano(VertexConsumer vc, Matrix4f m, Matrix3f n,
                              float x0, float y0, float z0, float x1, float y1, float z1,
                              float x2, float y2, float z2, float x3, float y3, float z3,
                              float r, float g, float b, float a) {
        v(vc, m, n, x0, y0, z0, 0, 0, r, g, b, a);
        v(vc, m, n, x1, y1, z1, 1, 0, r, g, b, a);
        v(vc, m, n, x2, y2, z2, 1, 1, r, g, b, a);
        v(vc, m, n, x3, y3, z3, 0, 1, r, g, b, a);
    }

    private static void v(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z,
                          float u, float w, float r, float g, float b, float a) {
        vc.vertex(m, x, y, z).color(r, g, b, a).uv(u, w)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0)
                .normal(n, 0, 1, 0).endVertex();
    }

    private static void renderRecipiente(PoseStack pose, MultiBufferSource buffers) {
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(ACERO));
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float s = 0.48f;
        // 6 caras de un prisma pequeño con la textura de placa remachada
        quad(vc, m, n, 0, 0, 0, s, 0, 0, s, s, 0, 0, s, 0, 0, 0, -1);
        quad(vc, m, n, s, 0, s, s, 0, 0, 0, 0, 0, 0, s, s, 0, 0, 1);
        quad(vc, m, n, 0, 0, s, s, 0, s, s, s, s, 0, s, s, 0, 1, 0);
        quad(vc, m, n, 0, s, 0, s, s, 0, s, s, s, 0, s, s, 0, 1, 0);
        quad(vc, m, n, 0, 0, 0, 0, 0, s, s, 0, s, s, 0, 0, 0, 0, -1);
        quad(vc, m, n, s, 0, s, s, s, s, s, s, 0, s, 0, 0, 1, 0, 0);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3,
                             float nx, float ny, float nz) {
        vc.vertex(m, x0, y0, z0).color(255, 255, 255, 255).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(n, nx, ny, nz).endVertex();
        vc.vertex(m, x1, y1, z1).color(255, 255, 255, 255).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(n, nx, ny, nz).endVertex();
        vc.vertex(m, x2, y2, z2).color(255, 255, 255, 255).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(n, nx, ny, nz).endVertex();
        vc.vertex(m, x3, y3, z3).color(255, 255, 255, 255).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(n, nx, ny, nz).endVertex();
    }
}
