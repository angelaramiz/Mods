package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.canales.CanalColadaLogica;
import com.angel.erosionflow.multiblock.CanalColadaBlockEntity;
import com.angel.erosionflow.registry.EFFluids;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Renderer del canal de colada (H3-F11): dibuja la superficie del metal
 * fundido dentro de la artesa según el nivel en mB guardado en el bloque.
 * Solo es visual; no mueve bloques ni datos.
 */
public class CanalColadaRenderer implements BlockEntityRenderer<CanalColadaBlockEntity> {
    public CanalColadaRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(CanalColadaBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light, int overlay) {
        if (be.tapon() || !be.tieneMetal()) return;
        String mat = be.material();
        if (mat == null || mat.isEmpty()) return;
        String texMat = EFFluids.fuenteFundida(mat) != null ? mat : "iron";
        ResourceLocation tex = new ResourceLocation(ErosionFlow.MODID, "textures/block/molten_" + texMat + "_still.png");
        RenderType rt = RenderType.entityTranslucentEmissive(tex);
        VertexConsumer vc = buffers.getBuffer(rt);
        float fill = (float) Math.max(0.0, Math.min(1.0, be.mb() / CanalColadaLogica.capacidad()));
        // suelo interior en y=0.25 (4/16); borde superior en 0.625 (10/16)
        float y = 0.26f + 0.34f * fill;
        float a = 0.19f, b = 0.81f;
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        vertex(vc, m, n, a, y, a, 0, 1, 0, 0, 0);
        vertex(vc, m, n, a, y, b, 0, 1, 0, 0, 1);
        vertex(vc, m, n, b, y, b, 0, 1, 0, 1, 1);
        vertex(vc, m, n, b, y, a, 0, 1, 0, 1, 0);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Matrix3f n,
                               float x, float y, float z, float nx, float ny, float nz,
                               float u, float v) {
        vc.vertex(m, x, y, z).color(255, 255, 255, 255).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0)
                .normal(n, nx, ny, nz).endVertex();
    }
}
