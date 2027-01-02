package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.MetalParcialBlock;
import com.angel.erosionflow.materiales.AsociacionMaterial;
import com.angel.erosionflow.materiales.FormaMaterial;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.materiales.OxidacionMaterial;
import com.angel.erosionflow.materiales.TablaMateriales;
import com.angel.erosionflow.temperatura.MetalPepitas;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * H3-F20: capa superpuesta de costra de óxido 32×32 tintada con el color
 * del material. La opacidad crece con el % de oxidación y convive con el
 * brillo térmico H3-F12 (RenderCalorMetal la invoca después de su capa
 * emisiva). También dibuja bloques fríos oxidados. Sin asignaciones por
 * bloque/fotograma salvo las mínimas de iteración del caché existente.
 */
public final class RenderOxidoMetal {

    public static final ResourceLocation TEXTURA =
            new ResourceLocation(ErosionFlow.MODID, "textures/block/metal_oxido.png");
    private static final RenderType TIPO = RenderType.entityTranslucent(TEXTURA);
    private static final double DIST_MAX_SQ = 56.0 * 56.0;
    private static final float A = -0.006f;
    private static final float B = 1.006f;

    private static final Direction[] DIRS = {
            Direction.DOWN, Direction.UP, Direction.NORTH,
            Direction.SOUTH, Direction.WEST, Direction.EAST
    };

    private static final float[][][] CARAS = {
            {{A, A, A, 0, 0}, {A, A, B, 0, 1}, {B, A, B, 1, 1}, {B, A, A, 1, 0}},
            {{A, B, A, 0, 0}, {B, B, A, 1, 0}, {B, B, B, 1, 1}, {A, B, B, 0, 1}},
            {{A, B, A, 0, 0}, {A, A, A, 0, 1}, {B, A, A, 1, 1}, {B, B, A, 1, 0}},
            {{B, B, B, 0, 0}, {B, A, B, 0, 1}, {A, A, B, 1, 1}, {A, B, B, 1, 0}},
            {{A, B, B, 0, 0}, {A, A, B, 0, 1}, {A, A, A, 1, 1}, {A, B, A, 1, 0}},
            {{B, B, A, 0, 0}, {B, A, A, 0, 1}, {B, A, B, 1, 1}, {B, B, B, 1, 0}}
    };
    private static final float[][] NORMALES = {
            {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}
    };

    private static final Map<Block, Material> CACHE = new IdentityHashMap<>();
    private static TablaMateriales tablaCache;
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();
    private static final BlockPos.MutableBlockPos VECINO = new BlockPos.MutableBlockPos();

    private RenderOxidoMetal() {}

    private static Material materialDe(Block block) {
        TablaMateriales tabla = ClientMaterialCache.tabla();
        if (tabla != tablaCache) {
            CACHE.clear();
            tablaCache = tabla;
        }
        if (CACHE.containsKey(block)) return CACHE.get(block);
        Material m = null;
        if (block instanceof MetalParcialBlock parcial) {
            m = tabla.porId(parcial.materialId()).orElse(null);
        } else {
            ResourceLocation key = ForgeRegistries.BLOCKS.getKey(block);
            if (key != null) {
                AsociacionMaterial a = Materiales.asociacionDe(key.toString()).orElse(null);
                if (a != null && (a.forma() == FormaMaterial.BLOQUE
                        || a.forma() == FormaMaterial.MARCO)) {
                    m = tabla.porId(a.materialId()).orElse(null);
                }
            }
        }
        if (m != null && !m.esMetalElaborado()) m = null;
        CACHE.put(block, m);
        return m;
    }

    /** Opacidad de la costra (0..1) creciente con el % de oxidación. */
    public static float cobertura(double oxidacionPct) {
        double x = Math.max(0.0, Math.min(1.0, oxidacionPct / 100.0));
        return (float) Math.min(1.0, 0.18 + 0.82 * Math.pow(x, 0.55));
    }

    /** Dibuja todas las capas de óxido cercanas visibles. */
    public static void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        Map<Long, Double> oxidados = ClientOxidacionCache.entradas();
        if (oxidados.isEmpty()) return;

        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = null;
        boolean dibujado = false;

        for (Map.Entry<Long, Double> e : oxidados.entrySet()) {
            double ox = e.getValue() == null ? 0.0 : e.getValue();
            if (ox <= 0.0) continue;
            POS.set(e.getKey());
            double dx = POS.getX() + 0.5 - cam.x;
            double dy = POS.getY() + 0.5 - cam.y;
            double dz = POS.getZ() + 0.5 - cam.z;
            if (dx * dx + dy * dy + dz * dz > DIST_MAX_SQ) continue;
            BlockState state = level.getBlockState(POS);
            Material material = materialDe(state.getBlock());
            if (material == null || material.oxidacion() == null) continue;
            OxidacionMaterial cfg = material.oxidacion();
            int rgb = cfg.color();
            int rojo = (rgb >> 16) & 0xFF;
            int verde = (rgb >> 8) & 0xFF;
            int azul = rgb & 0xFF;
            int alfa = Math.max(1, Math.min(255, Math.round(cobertura(ox) * 255f)));
            // H3-F14 fix ronda 4: mientras el metal sigue incandescente la
            // costra no puede tapar el brillo térmico (el sólido recién
            // solidificado debe conservar el tono/luminancia del líquido).
            double tempOc = ClientCalorCache.temperatura(POS);
            if (tempOc > 400.0) {
                int aTerm = com.angel.erosionflow.temperatura.EscalaBrilloTermico
                        .muestra(tempOc, material).alfa();
                double velo = 1.0 - 0.92 * Math.min(1.0, aTerm / 232.0);
                alfa = Math.max(1, (int) Math.round(alfa * velo));
            }
            if (vc == null) vc = buffers.getBuffer(TIPO);

            float alto = 1.0f;
            if (state.getBlock() instanceof MetalParcialBlock parcial) {
                alto = MetalPepitas.alturaParcial(
                        state.getValue(MetalParcialBlock.PEPITAS));
            }
            pose.pushPose();
            pose.translate(POS.getX() - cam.x, POS.getY() - cam.y, POS.getZ() - cam.z);
            Matrix4f matriz = pose.last().pose();
            Matrix3f normal = pose.last().normal();
            for (int cara = 0; cara < 6; cara++) {
                VECINO.setWithOffset(POS, DIRS[cara]);
                BlockState vecino = level.getBlockState(VECINO);
                if (vecino.isSolidRender(level, VECINO)) continue;
                float[][] v = CARAS[cara];
                float[] n = NORMALES[cara];
                for (int k = 0; k < 4; k++) {
                    float[] p = v[k];
                    float py = p[1] * alto;
                    vc.vertex(matriz, p[0], py, p[2])
                            .color(rojo, verde, azul, alfa)
                            .uv(p[3], p[4])
                            .overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(0xF000F0)
                            .normal(normal, n[0], n[1], n[2])
                            .endVertex();
                }
            }
            pose.popPose();
            dibujado = true;
        }
        if (dibujado) buffers.endBatch(TIPO);
    }
}
