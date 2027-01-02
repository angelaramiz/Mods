package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.canales.CanalColadaLogica;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.multiblock.CanalColadaBlockEntity;
import com.angel.erosionflow.registry.EFFluids;
import com.angel.erosionflow.temperatura.ColorMetalFundido;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Renderer del canal de colada (H3-F11): dibuja la superficie del metal
 * fundido dentro de la artesa según el nivel en mB guardado en el bloque.
 * H3-F14: mismo color de incandescencia que el bloque/lingote fundido y
 * textura luminosa full-bright con animación de UV dentro del sprite. Usa el
 * shader de bloque translúcido sin luz direccional (uv2 0xF000F0) y alfa 255
 * opaco para que la superficie del metal no deje ver el interior oscuro de la
 * artesa. También dibuja el tapón solidificado caliente como metal
 * incandescente (escala H3-F12) para que no se vea gris oscuro. Solo es visual.
 */
public class CanalColadaRenderer implements BlockEntityRenderer<CanalColadaBlockEntity> {
    /** Shader de bloque translúcido: sin luz direccional; uv2 full-bright da la emisión. */
    private static final RenderType TIPO = RenderType.translucent();

    public CanalColadaRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(CanalColadaBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light, int overlay) {
        String matId = be.material();
        if (matId == null || matId.isEmpty()) return;
        String texMat = EFFluids.fuenteFundida(matId) != null ? matId : "iron";
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(new ResourceLocation(ErosionFlow.MODID, "block/molten_" + texMat + "_still"));
        Material mat = Materiales.tablaActiva().porId(matId).orElse(null);
        VertexConsumer vc = buffers.getBuffer(TIPO);
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float fase = (float) ((System.nanoTime() % 4_000_000_000L) / 1_000_000_000.0 % 1.0);
        float onda = (float) Math.sin(fase * Math.PI * 2.0) * 0.03f;
        float u0 = sprite.getU0(), u1 = sprite.getU1(), v0 = sprite.getV0(), v1 = sprite.getV1();

        if (be.tapon()) {
            // Tapón solidificado: si sigue caliente (p. ej. hierro a ~1,493 °C) se
            // dibuja con la escala de brillo sólida H3-F12 sobre la tapa del tapón;
            // así no queda gris oscuro con grietas mientras está incandescente.
            var muestra = com.angel.erosionflow.temperatura.EscalaBrilloTermico.muestra(be.tempC(), mat);
            if (muestra.alfa() <= 0) return;
            int r = muestra.r(), g = muestra.g(), bl = muestra.b();
            // Tapa del tapón: x,z de 1/16 a 15/16; cara superior en y=12/16.
            float a = 0.0625f, b = 0.9375f, y = 0.752f;
            vertex(vc, m, n, a, y, a, u0 + (u1 - u0) * 0.08f, v0 + (v1 - v0) * 0.08f, r, g, bl, 255);
            vertex(vc, m, n, a, y, b, u0 + (u1 - u0) * 0.08f, v0 + (v1 - v0) * 0.92f, r, g, bl, 255);
            vertex(vc, m, n, b, y, b, u0 + (u1 - u0) * 0.92f, v0 + (v1 - v0) * 0.92f, r, g, bl, 255);
            vertex(vc, m, n, b, y, a, u0 + (u1 - u0) * 0.92f, v0 + (v1 - v0) * 0.08f, r, g, bl, 255);
            return;
        }
        if (!be.tieneMetal()) return;
        float fill = (float) Math.max(0.0, Math.min(1.0, be.mb() / CanalColadaLogica.capacidad()));
        int argb = ColorMetalFundido.argb(be.tempC(), mat, matId);
        // Opaco: la superficie brillante cubre el fondo oscuro de la artesa.
        int alfa = 255;
        int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, bl = argb & 0xFF;
        // suelo interior en y=0.25 (4/16); borde superior en 0.625 (10/16)
        float y = 0.26f + 0.34f * fill;
        float a = 0.19f, b = 0.81f;
        vertex(vc, m, n, a, y, a, u0 + (u1 - u0) * (0.06f + onda), v0 + (v1 - v0) * 0.06f, r, g, bl, alfa);
        vertex(vc, m, n, a, y, b, u0 + (u1 - u0) * (0.06f - onda), v0 + (v1 - v0) * 0.94f, r, g, bl, alfa);
        vertex(vc, m, n, b, y, b, u0 + (u1 - u0) * 0.94f, v0 + (v1 - v0) * (0.94f + onda), r, g, bl, alfa);
        vertex(vc, m, n, b, y, a, u0 + (u1 - u0) * 0.94f, v0 + (v1 - v0) * (0.06f - onda), r, g, bl, alfa);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Matrix3f n,
                               float x, float y, float z, float u, float v, int r, int g, int b, int a) {
        vc.vertex(m, x, y, z).color(r, g, b, a).uv(u, v).uv2(0xF000F0)
                .normal(n, 0, 1, 0).endVertex();
    }
}
