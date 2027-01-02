package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.MoltenMetalBlock;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.temperatura.ColorMetalFundido;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * H3-F14: capa emisiva full-bright animada para los bloques de metal
 * fundido activos. Usa las texturas líquidas 32×32 luminosas del atlas de
 * bloques, muestreadas con coordenadas de sprite y teñidas por vértice con
 * {@link ColorMetalFundido} según la temperatura sincronizada en
 * {@link ClientCalorCache}. Renderiza con {@link RenderType#translucent()}
 * (shader de bloque sin luz direccional), uv2 {@code 0xF000F0} full-bright y
 * alfa 255 para que la textura luminosa cubra por completo el fluido oscuro
 * subyacente (sin manchas ni base gris asomando); así brilla igual de día que
 * de noche, con animación de UV por fotograma. Sin asignaciones por bloque y
 * sin tocar bloques fríos (solo entradas activas del caché).
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RenderMetalFundido {

    private static final double DIST_MAX_SQ = 96.0 * 96.0;
    private static final int MAX_BLOQUES = 256;
    private static final float A = -0.004f;
    private static final float B = 1.004f;
    /** Shader de bloque translúcido: sin luz direccional; uv2 full-bright da la emisión. */
    private static final RenderType TIPO = RenderType.translucent();

    private static final Direction[] DIRS = {
            Direction.DOWN, Direction.UP, Direction.NORTH,
            Direction.SOUTH, Direction.WEST, Direction.EAST
    };
    /** Por cara: 4 vértices {x,y,z,u,v} en orden antihorario visto desde fuera. */
    private static final float[][][] CARAS = {
            // DOWN (0,-1,0)
            {{A, A, A, 0, 0}, {B, A, A, 1, 0}, {B, A, B, 1, 1}, {A, A, B, 0, 1}},
            // UP (0,1,0)
            {{A, B, A, 0, 0}, {A, B, B, 0, 1}, {B, B, B, 1, 1}, {B, B, A, 1, 0}},
            // NORTH (0,0,-1)
            {{A, B, A, 0, 0}, {B, B, A, 1, 0}, {B, A, A, 1, 1}, {A, A, A, 0, 1}},
            // SOUTH (0,0,1)
            {{B, B, B, 0, 0}, {A, B, B, 1, 0}, {A, A, B, 1, 1}, {B, A, B, 0, 1}},
            // WEST (-1,0,0)
            {{A, B, B, 0, 0}, {A, B, A, 1, 0}, {A, A, A, 1, 1}, {A, A, B, 0, 1}},
            // EAST (1,0,0)
            {{B, B, A, 0, 0}, {B, B, B, 1, 0}, {B, A, B, 1, 1}, {B, A, A, 0, 1}}
    };
    private static final float[][] NORMALES = {
            {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}
    };

    private record Sprites(TextureAtlasSprite still, TextureAtlasSprite flow) {}
    private static final Map<String, Sprites> SPRITES = new HashMap<>();
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();

    private RenderMetalFundido() {}

    private static Sprites sprites(String materialId) {
        return SPRITES.computeIfAbsent(materialId, id -> {
            var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
            TextureAtlasSprite still = atlas.apply(new ResourceLocation(ErosionFlow.MODID,
                    "block/molten_" + id + "_still"));
            TextureAtlasSprite flow = atlas.apply(new ResourceLocation(ErosionFlow.MODID,
                    "block/molten_" + id + "_flow"));
            return new Sprites(still, flow);
        });
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        Map<Long, ClientCalorCache.Entrada> activos = ClientCalorCache.entradas();
        if (activos.isEmpty()) return;
        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        double seg = (System.nanoTime() % 4_000_000_000L) / 1_000_000_000.0;
        float fase = (float) (seg % 1.0);
        float onda = (float) Math.sin(seg * Math.PI * 2.0);
        float vaiven = onda * 0.035f;
        int dibujados = 0;
        boolean alguno = false;
        VertexConsumer vc = null;
        for (Map.Entry<Long, ClientCalorCache.Entrada> e : activos.entrySet()) {
            if (dibujados >= MAX_BLOQUES) break;
            double temp = e.getValue().mostrada;
            if (temp < 400.0) continue;
            POS.set(e.getKey());
            double dx = POS.getX() + 0.5 - cam.x;
            double dy = POS.getY() + 0.5 - cam.y;
            double dz = POS.getZ() + 0.5 - cam.z;
            if (dx * dx + dy * dy + dz * dz > DIST_MAX_SQ) continue;
            BlockState state = level.getBlockState(POS);
            if (!(state.getBlock() instanceof MoltenMetalBlock molido)) continue;
            String matId = molido.materialId();
            Material material = ClientMaterialCache.tabla().porId(matId).orElse(null);
            int argb = ColorMetalFundido.argb(temp, material, matId);
            if (((argb >>> 24) & 0xFF) == 0) continue;
            // Opaco: la capa luminosa tapa el fluido base (su tinte de metal es
            // más oscuro y dejaba asomar gris/manchas con el alfa < 255).
            int alfa = 255;
            int rojo = (argb >> 16) & 0xFF;
            int verde = (argb >> 8) & 0xFF;
            int azul = argb & 0xFF;
            Sprites spr = sprites(matId);
            if (vc == null) vc = buffers.getBuffer(TIPO);
            pose.pushPose();
            pose.translate(POS.getX() - cam.x, POS.getY() - cam.y, POS.getZ() - cam.z);
            Matrix4f matriz = pose.last().pose();
            Matrix3f normal = pose.last().normal();
            for (int cara = 0; cara < 6; cara++) {
                boolean flujo = cara >= 2; // laterales: textura de flujo animada
                TextureAtlasSprite s = flujo ? spr.flow() : spr.still();
                float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
                float[][] v = CARAS[cara];
                float[] n = NORMALES[cara];
                for (int k = 0; k < 4; k++) {
                    float[] p = v[k];
                    // Ventana de muestreo dentro del sprite (sin envolver los extremos, que
                    // colapsarían la UV): late/ondula suavemente para animar vetas y costra.
                    float uf, vf;
                    if (flujo) {
                        uf = 0.07f + 0.86f * p[3] + vaiven * (float) Math.sin(p[4] * 3.1f + fase * 6.283f);
                        vf = 0.07f + 0.86f * p[4] + vaiven * (float) Math.cos(p[3] * 3.1f + fase * 6.283f);
                    } else {
                        uf = 0.06f + 0.88f * p[3] + vaiven * 0.6f * (float) Math.sin(p[4] * 2.4f + fase * 6.283f);
                        vf = 0.06f + 0.88f * p[4] + vaiven * 0.6f * (float) Math.cos(p[3] * 2.4f + fase * 6.283f);
                    }
                    uf = Math.max(0.01f, Math.min(0.99f, uf));
                    vf = Math.max(0.01f, Math.min(0.99f, vf));
                    vc.vertex(matriz, p[0], p[1], p[2])
                            .color(rojo, verde, azul, alfa)
                            .uv(u0 + (u1 - u0) * uf, v0 + (v1 - v0) * vf)
                            .uv2(0xF000F0)
                            .normal(normal, n[0], n[1], n[2])
                            .endVertex();
                }
            }
            pose.popPose();
            alguno = true;
            dibujados++;
        }
        if (alguno) buffers.endBatch(TIPO);
    }
}
