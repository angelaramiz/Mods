package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.MoltenMetalBlock;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.temperatura.ColorMetalFundido;
import com.angel.erosionflow.temperatura.MetalPepitas;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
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
 * H3-F14 + H3-F15/F19: capa emisiva full-bright de los voxels de metal
 * fundido activo. Dibuja el modelo real 3×3×9 (9 capas de 3×3 pepitas) según
 * la cuenta en pepitas sincronizada en {@link ClientMetalCache}; usa las
 * texturas 32×32 luminosas del atlas teñidas por {@link ColorMetalFundido}
 * con la escala H3-F12. Mantiene la pasada emisiva opaca y la segunda pasada
 * aditiva cálida de H3-F14 para brillar igual de día que de noche.
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RenderMetalFundido {

    private static final double DIST_MAX_SQ = 96.0 * 96.0;
    private static final int MAX_BLOQUES = 512;
    private static final float EXP = 0.0025f;
    private static final RenderType TIPO = RenderType.translucent();

    /** Acceso a estados protegidos de RenderStateShard para la pasada aditiva. */
    private static final class Estados extends RenderStateShard {
        private Estados() { super("erosionflow_metal_aditivo", () -> {}, () -> {}); }
        static ShaderStateShard shader() { return RENDERTYPE_LIGHTNING_SHADER; }
        static EmptyTextureStateShard texture() { return NO_TEXTURE; }
        static TransparencyStateShard additive() { return ADDITIVE_TRANSPARENCY; }
        static WriteMaskStateShard colorWrite() { return COLOR_WRITE; }
        static DepthTestStateShard lequal() { return LEQUAL_DEPTH_TEST; }
        static CullStateShard noCull() { return NO_CULL; }
    }

    private static final RenderType ADITIVO = RenderType.create(
            "erosionflow_metal_aditivo",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            256, false, true,
            RenderType.CompositeState.builder()
                    .setShaderState(Estados.shader())
                    .setTextureState(Estados.texture())
                    .setTransparencyState(Estados.additive())
                    .setWriteMaskState(Estados.colorWrite())
                    .setDepthTestState(Estados.lequal())
                    .setCullState(Estados.noCull())
                    .createCompositeState(false));

    // Caras del cubo unitario: 0 down, 1 up, 2 north, 3 south, 4 west, 5 east.
    // Cada vértice: x,y,z en {0,1} y u,v en {0,1}.
    private static final float[][][] CARAS = {
            {{0, 0, 0, 0, 0}, {1, 0, 0, 1, 0}, {1, 0, 1, 1, 1}, {0, 0, 1, 0, 1}},
            {{0, 1, 0, 0, 0}, {0, 1, 1, 0, 1}, {1, 1, 1, 1, 1}, {1, 1, 0, 1, 0}},
            {{0, 1, 0, 0, 0}, {1, 1, 0, 1, 0}, {1, 0, 0, 1, 1}, {0, 0, 0, 0, 1}},
            {{1, 1, 1, 0, 0}, {0, 1, 1, 1, 0}, {0, 0, 1, 1, 1}, {1, 0, 1, 0, 1}},
            {{0, 1, 1, 0, 0}, {0, 1, 0, 1, 0}, {0, 0, 0, 1, 1}, {0, 0, 1, 0, 1}},
            {{1, 1, 0, 0, 0}, {1, 1, 1, 1, 0}, {1, 0, 1, 1, 1}, {1, 0, 0, 0, 1}}
    };
    private static final float[][] NORMALES = {
            {0f, -1f, 0f}, {0f, 1f, 0f}, {0f, 0f, -1f}, {0f, 0f, 1f}, {-1f, 0f, 0f}, {1f, 0f, 0f}
    };
    private static final int[][] VECINO_CARA = {
            {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}
    };

    private record Sprites(TextureAtlasSprite still, TextureAtlasSprite flow, TextureAtlasSprite animada) {}
    private static final Map<String, Sprites> SPRITES = new HashMap<>();
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();
    private static long ultimoNanos = 0L;

    private RenderMetalFundido() {}

    private static Sprites sprites(String materialId) {
        return SPRITES.computeIfAbsent(materialId, id -> {
            var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
            TextureAtlasSprite still = atlas.apply(new ResourceLocation(ErosionFlow.MODID,
                    "block/molten_" + id + "_still"));
            TextureAtlasSprite flow = atlas.apply(new ResourceLocation(ErosionFlow.MODID,
                    "block/molten_" + id + "_flow"));
            // H3-F19: textura animada 32×32 propia para los voxels 3×3×9.
            TextureAtlasSprite animada = atlas.apply(new ResourceLocation(ErosionFlow.MODID,
                    "block/metal_animada"));
            return new Sprites(still, flow, animada);
        });
    }

    public static void limpiarCache() {
        ClientMetalCache.clear();
        ultimoNanos = 0L;
    }

    public static void quitarChunk(int x, int z) {
        ClientMetalCache.quitarChunk(x, z);
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        Map<Long, ClientMetalCache.Entrada> activos = ClientMetalCache.entradas();
        if (activos.isEmpty()) return;
        long ahoraNanos = System.nanoTime();
        double dt = ultimoNanos == 0L ? 0.0 : (ahoraNanos - ultimoNanos) * 1e-9;
        ultimoNanos = ahoraNanos;
        ClientMetalCache.avanzarSuavizado(dt);

        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        double seg = (System.nanoTime() % 4_000_000_000L) / 1_000_000_000.0;
        float fase = (float) (seg % 1.0);
        float vaiven = (float) Math.sin(seg * Math.PI * 2.0) * 0.028f;

        // Pasada 1: capa emisiva opaca con textura casi blanca × tinte.
        int dibujados = 0;
        boolean alguno = false;
        VertexConsumer vc = null;
        for (Map.Entry<Long, ClientMetalCache.Entrada> e : activos.entrySet()) {
            if (dibujados >= MAX_BLOQUES) break;
            ClientMetalCache.Entrada ce = e.getValue();
            int pepitas = ce.pepitas;
            if (pepitas <= 0) continue;
            double temp = ce.mostrada;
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
            int alfa = 255;
            int rojo = (argb >> 16) & 0xFF;
            int verde = (argb >> 8) & 0xFF;
            int azul = argb & 0xFF;
            Sprites spr = sprites(matId);
            boolean[][][] lleno = rejilla(pepitas);
            pose.pushPose();
            pose.translate(POS.getX() - cam.x, POS.getY() - cam.y, POS.getZ() - cam.z);
            Matrix4f matriz = pose.last().pose();
            Matrix3f normal = pose.last().normal();
            for (int capa = 0; capa < 9; capa++) {
                for (int ix = 0; ix < 3; ix++) {
                    for (int iz = 0; iz < 3; iz++) {
                        if (!lleno[capa][iz][ix]) continue;
                        for (int cara = 0; cara < 6; cara++) {
                            int nx = ix + VECINO_CARA[cara][0];
                            int ny = capa + VECINO_CARA[cara][1];
                            int nz = iz + VECINO_CARA[cara][2];
                            if (nx >= 0 && nx < 3 && ny >= 0 && ny < 9 && nz >= 0 && nz < 3
                                    && lleno[ny][nz][nx]) continue;
                            if (vc == null) vc = buffers.getBuffer(TIPO);
                            // Textura animada 32×32 con borde por cara: cada voxel se lee separado.
                            TextureAtlasSprite s = spr.animada();
                            float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
                            float[][] v = CARAS[cara];
                            float[] n = NORMALES[cara];
                            float x0 = ix / 3.0f, x1 = (ix + 1) / 3.0f;
                            float y0 = capa / 9.0f, y1 = (capa + 1) / 9.0f;
                            float z0 = iz / 3.0f, z1 = (iz + 1) / 3.0f;
                            for (int k = 0; k < 4; k++) {
                                float[] p = v[k];
                                float px = p[0] < 0.5f ? x0 : x1;
                                float py = p[1] < 0.5f ? y0 : y1;
                                float pz = p[2] < 0.5f ? z0 : z1;
                                float uf = 0.04f + 0.92f * p[3] + vaiven * (float) Math.sin(p[4] * 3.1f + fase * 6.283f);
                                float vf = 0.04f + 0.92f * p[4] + vaiven * (float) Math.cos(p[3] * 3.1f + fase * 6.283f);
                                uf = Math.max(0.01f, Math.min(0.99f, uf));
                                vf = Math.max(0.01f, Math.min(0.99f, vf));
                                vc.vertex(matriz, px, py, pz)
                                        .color(rojo, verde, azul, alfa)
                                        .uv(u0 + (u1 - u0) * uf, v0 + (v1 - v0) * vf)
                                        .uv2(0xF000F0)
                                        .normal(normal, n[0], n[1], n[2])
                                        .endVertex();
                            }
                        }
                    }
                }
            }
            pose.popPose();
            alguno = true;
            dibujados++;
        }
        if (alguno) buffers.endBatch(TIPO);

        // Pasada 2: ganancia aditiva cálida solo por encima del solidus.
        int nAd = 0;
        boolean algunAditivo = false;
        VertexConsumer vcAd = null;
        for (Map.Entry<Long, ClientMetalCache.Entrada> e : activos.entrySet()) {
            if (nAd >= MAX_BLOQUES) break;
            ClientMetalCache.Entrada ce = e.getValue();
            int pepitas = ce.pepitas;
            if (pepitas <= 0) continue;
            double temp = ce.mostrada;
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
            int alfaAd = ColorMetalFundido.alfaAditivo(temp, material);
            if (alfaAd <= 0) continue;
            int argb = ColorMetalFundido.argb(temp, material, matId);
            if (((argb >>> 24) & 0xFF) == 0) continue;
            int rojo = (argb >> 16) & 0xFF;
            int verde = (argb >> 8) & 0xFF;
            int azul = argb & 0xFF;
            int azulAd = (int) Math.round(azul * ColorMetalFundido.ATENUACION_AZUL_ADITIVO);
            int addRojo = (int) Math.round(rojo * (alfaAd / 255.0));
            int addVerde = (int) Math.round(verde * (alfaAd / 255.0));
            int addAzul = (int) Math.round(azulAd * (alfaAd / 255.0));
            boolean[][][] lleno = rejilla(pepitas);
            if (vcAd == null) vcAd = buffers.getBuffer(ADITIVO);
            pose.pushPose();
            pose.translate(POS.getX() - cam.x, POS.getY() - cam.y, POS.getZ() - cam.z);
            Matrix4f matriz = pose.last().pose();
            for (int capa = 0; capa < 9; capa++) {
                for (int ix = 0; ix < 3; ix++) {
                    for (int iz = 0; iz < 3; iz++) {
                        if (!lleno[capa][iz][ix]) continue;
                        for (int cara = 0; cara < 6; cara++) {
                            int nx = ix + VECINO_CARA[cara][0];
                            int ny = capa + VECINO_CARA[cara][1];
                            int nz = iz + VECINO_CARA[cara][2];
                            if (nx >= 0 && nx < 3 && ny >= 0 && ny < 9 && nz >= 0 && nz < 3
                                    && lleno[ny][nz][nx]) continue;
                            float[][] v = CARAS[cara];
                            float x0 = ix / 3.0f, x1 = (ix + 1) / 3.0f;
                            float y0 = capa / 9.0f, y1 = (capa + 1) / 9.0f;
                            float z0 = iz / 3.0f, z1 = (iz + 1) / 3.0f;
                            for (int k = 0; k < 4; k++) {
                                float[] p = v[k];
                                float px = (p[0] < 0.5f ? x0 : x1);
                                float py = (p[1] < 0.5f ? y0 : y1);
                                float pz = (p[2] < 0.5f ? z0 : z1);
                                // Expansión mínima para evitar z-fighting con la pasada base.
                                px += p[0] < 0.5f ? -EXP : EXP;
                                py += p[1] < 0.5f ? -EXP : EXP;
                                pz += p[2] < 0.5f ? -EXP : EXP;
                                vcAd.vertex(matriz, px, py, pz)
                                        .color(addRojo, addVerde, addAzul, 255)
                                        .endVertex();
                            }
                        }
                    }
                }
            }
            pose.popPose();
            algunAditivo = true;
            nAd++;
        }
        if (algunAditivo) buffers.endBatch(ADITIVO);
    }

    /** Rejilla de voxels ocupados [capa 0..8][z 0..2][x 0..2] para una cuenta. */
    private static boolean[][][] rejilla(int pepitas) {
        boolean[][][] lleno = new boolean[9][3][3];
        int n = Math.max(0, Math.min(MetalPepitas.PEPITAS_BLOQUE, pepitas));
        for (int i = 0; i < n; i++) {
            int[] p = MetalPepitas.posicionVoxel(i);
            lleno[p[1]][p[2]][p[0]] = true;
        }
        return lleno;
    }
}
