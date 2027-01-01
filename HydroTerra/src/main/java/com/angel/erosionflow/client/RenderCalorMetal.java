package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.temperatura.CalorMetal;
import com.angel.erosionflow.temperatura.EstadoTermico;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import com.angel.erosionflow.temperatura.TemperaturaMundo;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.Map;

/** Capa emisiva de bloques de metal calientes (H3-F5), solo sobre activos. */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RenderCalorMetal {

    private RenderCalorMetal() {}

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Map<Long, Double> activos = ClientCalorCache.mapa();
        if (activos.isEmpty()) return;
        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        boolean dibujado = false;
        for (Map.Entry<Long, Double> e : activos.entrySet()) {
            double temp = e.getValue();
            if (temp <= ModeloTemperatura.AMBIENTE_C + 0.5) continue;
            BlockPos pos = BlockPos.of(e.getKey());
            double distSq = pos.distToCenterSqr(cam.x, cam.y, cam.z);
            if (distSq > 56.0 * 56.0) continue;
            BlockState state = mc.level.getBlockState(pos);
            String id = TemperaturaMundo.idBloque(state);
            if (!CalorMetal.esBloqueMetal(id)) continue;
            Material material = materialDe(id);
            EstadoTermico estado = ModeloTemperatura.estado(temp, material);
            if (estado == EstadoTermico.FRIO) continue;
            String capa = CalorMetal.capaParaEstado(estado);
            if (capa.isEmpty()) continue;
            int sep = capa.indexOf(':');
            ResourceLocation rl = new ResourceLocation(capa.substring(0, sep), capa.substring(sep + 1));
            RenderType rt = RenderType.entityTranslucentEmissive(rl);
            VertexConsumer vc = buffers.getBuffer(rt);
            pose.pushPose();
            pose.translate(pos.getX() - cam.x, pos.getY() - cam.y, pos.getZ() - cam.z);
            cubo(pose, vc);
            pose.popPose();
            dibujado = true;
        }
        if (dibujado) buffers.endBatch();
    }

    private static Material materialDe(String id) {
        return com.angel.erosionflow.materiales.Materiales.asociacionDe(id)
                .map(a -> ClientMaterialCache.tabla().porId(a.materialId()).orElse(null))
                .orElse(null);
    }

    private static void vert(VertexConsumer vc, Matrix4f m, Matrix3f n,
                             float x, float y, float z, float nx, float ny, float nz,
                             float u, float v) {
        vc.vertex(m, x, y, z).color(255, 255, 255, 255).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0)
                .normal(n, nx, ny, nz).endVertex();
    }

    private static void cubo(PoseStack pose, VertexConsumer vc) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float a = -0.004f, b = 1.004f;
        vert(vc, m, n, a, a, a, 0, -1, 0, 0, 0);
        vert(vc, m, n, a, a, b, 0, -1, 0, 0, 1);
        vert(vc, m, n, b, a, b, 0, -1, 0, 1, 1);
        vert(vc, m, n, b, a, a, 0, -1, 0, 1, 0);
        vert(vc, m, n, a, b, a, 0, 1, 0, 0, 0);
        vert(vc, m, n, b, b, a, 0, 1, 0, 1, 0);
        vert(vc, m, n, b, b, b, 0, 1, 0, 1, 1);
        vert(vc, m, n, a, b, b, 0, 1, 0, 0, 1);
        vert(vc, m, n, a, b, a, 0, 0, -1, 0, 0);
        vert(vc, m, n, a, a, a, 0, 0, -1, 0, 1);
        vert(vc, m, n, b, a, a, 0, 0, -1, 1, 1);
        vert(vc, m, n, b, b, a, 0, 0, -1, 1, 0);
        vert(vc, m, n, b, b, b, 0, 0, 1, 0, 0);
        vert(vc, m, n, b, a, b, 0, 0, 1, 0, 1);
        vert(vc, m, n, a, a, b, 0, 0, 1, 1, 1);
        vert(vc, m, n, a, b, b, 0, 0, 1, 1, 0);
        vert(vc, m, n, a, b, b, -1, 0, 0, 0, 0);
        vert(vc, m, n, a, a, b, -1, 0, 0, 0, 1);
        vert(vc, m, n, a, a, a, -1, 0, 0, 1, 1);
        vert(vc, m, n, a, b, a, -1, 0, 0, 1, 0);
        vert(vc, m, n, b, b, a, 1, 0, 0, 0, 0);
        vert(vc, m, n, b, a, a, 1, 0, 0, 0, 1);
        vert(vc, m, n, b, a, b, 1, 0, 0, 1, 1);
        vert(vc, m, n, b, b, b, 1, 0, 0, 1, 0);
    }
}
