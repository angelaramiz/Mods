package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.MoltenMetalBlock;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.temperatura.ColorMetalFundido;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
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

/**
 * H3-F14 + H3-F15/F19: capa emisiva full-bright de los voxels de metal
 * fundido activo. Dibuja el modelo real 3×3×9 (9 capas de 3×3 pepitas) según
 * la cuenta en pepitas sincronizada en {@link ClientMetalCache}; usa la
 * textura 32×32 luminosa {@code metal_animada.png} teñida por
 * {@link ColorMetalFundido} con la escala H3-F12.
 *
 * <p>Se conservan las texturas {@code molten_<id>_still} y
 * {@code molten_<id>_flow} de los modelos de bloque/cucharón; el render de
 * las celdas usa la textura 32×32 {@code metal_animada.png} con repetición
 * UV (GL_REPEAT) para fundir cada capa completa 3×3×N en un único prisma de
 * 6 caras.</p>
 *
 * <p>H3-F19 fix ronda 1 (rendimiento): la geometría se precomputa en
 * {@link GeometriaMetalFundido}, sin asignaciones en el camino por frame.
 * Solo la capa superior incompleta se dibuja como vóxeles sueltos y las
 * caras laterales tapadas por celdas vecinas con capas suficientes se omiten
 * (también en la segunda pasada aditiva, que usa la misma geometría con
 * culling). Los dos pases se emiten por separado para no entremezclar
 * buffers de distintos RenderType.</p>
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RenderMetalFundido {

    private static final double DIST_MAX_SQ = 96.0 * 96.0;
    private static final int MAX_BLOQUES = 512;
    private static final float EXP = 0.0025f;
    private static final ResourceLocation TEX_METAL =
            new ResourceLocation(ErosionFlow.MODID, "textures/block/metal_animada.png");
    private static final RenderType TIPO;
    private static final RenderType ADITIVO;

    /** Acceso a estados protegidos de RenderStateShard para ambos pases. */
    private static final class Estados extends RenderStateShard {
        private Estados() { super("erosionflow_metal_fundido", () -> {}, () -> {}); }
        static ShaderStateShard shaderTranslucido() { return RENDERTYPE_TRANSLUCENT_SHADER; }
        static ShaderStateShard shaderAditivo() { return RENDERTYPE_LIGHTNING_SHADER; }
        static TextureStateShard texturaMetal() { return new TextureStateShard(TEX_METAL, false, false); }
        static EmptyTextureStateShard sinTextura() { return NO_TEXTURE; }
        static TransparencyStateShard translucida() { return TRANSLUCENT_TRANSPARENCY; }
        static TransparencyStateShard aditiva() { return ADDITIVE_TRANSPARENCY; }
        static WriteMaskStateShard colorDepth() { return COLOR_DEPTH_WRITE; }
        static WriteMaskStateShard soloColor() { return COLOR_WRITE; }
        static DepthTestStateShard lequal() { return LEQUAL_DEPTH_TEST; }
        static CullStateShard cull() { return CULL; }
        static LightmapStateShard lightmap() { return LIGHTMAP; }
    }

    static {
        TIPO = RenderType.create(
                "erosionflow_metal_fundido",
                DefaultVertexFormat.BLOCK,
                VertexFormat.Mode.QUADS,
                256, false, true,
                RenderType.CompositeState.builder()
                        .setShaderState(Estados.shaderTranslucido())
                        .setTextureState(Estados.texturaMetal())
                        .setTransparencyState(Estados.translucida())
                        .setDepthTestState(Estados.lequal())
                        .setCullState(Estados.cull())
                        .setLightmapState(Estados.lightmap())
                        .setWriteMaskState(Estados.colorDepth())
                        .createCompositeState(false));
        ADITIVO = RenderType.create(
                "erosionflow_metal_aditivo",
                DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS,
                256, false, true,
                RenderType.CompositeState.builder()
                        .setShaderState(Estados.shaderAditivo())
                        .setTextureState(Estados.sinTextura())
                        .setTransparencyState(Estados.aditiva())
                        .setWriteMaskState(Estados.soloColor())
                        .setDepthTestState(Estados.lequal())
                        .setCullState(Estados.cull())
                        .createCompositeState(false));
    }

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

    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();
    private static long ultimoNanos = 0L;
    private static long frameId = 0L;

    // Desfase UV del vaivén líquido, calculado una vez por frame (sin trig por vértice).
    private static float addU0, addU1, addV0, addV1;

    private RenderMetalFundido() {}

    private static Material material(String materialId) {
        return ClientMaterialCache.tabla().mapa().get(materialId);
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
        ClientMetalCache.Entrada[] activos = ClientMetalCache.instantanea();
        if (activos.length == 0) return;
        long ahoraNanos = System.nanoTime();
        double dt = ultimoNanos == 0L ? 0.0 : (ahoraNanos - ultimoNanos) * 1e-9;
        ultimoNanos = ahoraNanos;
        ClientMetalCache.avanzarSuavizado(dt);

        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        double seg = (System.nanoTime() % 4_000_000_000L) / 1_000_000_000.0;
        double fase = seg % 1.0;
        float vaiven = (float) Math.sin(seg * Math.PI * 2.0) * 0.028f;
        double ang = fase * Math.PI * 2.0;
        addU0 = vaiven * (float) Math.sin(ang);
        addU1 = vaiven * (float) Math.sin(3.1 + ang);
        addV0 = vaiven * (float) Math.cos(ang);
        addV1 = vaiven * (float) Math.cos(3.1 + ang);

        // Pasada 1: capa emisiva con textura 32×32 repetida por vóxel.
        // Calcula y cachea color, material y vecinos para reutilizarlos en la
        // pasada 2 sin repetir búsquedas ni operaciones de color.
        long frame = ++frameId;
        int dibujados = 0;
        VertexConsumer vc = null;
        for (int idx = 0; idx < activos.length && dibujados < MAX_BLOQUES; idx++) {
            ClientMetalCache.Entrada ce = activos[idx];
            int pepitas = ce.pepitas;
            if (pepitas <= 0) continue;
            double temp = ce.mostrada;
            if (temp < 400.0) continue;
            long clave = ce.clave;
            int bx = BlockPos.getX(clave);
            int by = BlockPos.getY(clave);
            int bz = BlockPos.getZ(clave);
            double dx = bx + 0.5 - cam.x;
            double dy = by + 0.5 - cam.y;
            double dz = bz + 0.5 - cam.z;
            if (dx * dx + dy * dy + dz * dz > DIST_MAX_SQ) continue;
            POS.set(bx, by, bz);
            BlockState state = level.getBlockState(POS);
            if (!(state.getBlock() instanceof MoltenMetalBlock molido)) continue;
            String matId = molido.materialId();
            if (ce.bloque != molido || !matId.equals(ce.materialId) || ce.material == null) {
                ce.bloque = molido;
                ce.materialId = matId;
                ce.material = material(matId);
                ce.colorTemp = Double.NaN;
            }
            Material mat = ce.material;
            if (mat == null) continue;
            // A partir de max(fusionC+50, 1538) el color de H3-F12/H3-F14 ya
            // es constante (tabla, rampa y mezcla saturadas): misma clave
            // térmica => mismo ARGB y misma ganancia aditiva.
            double claveTermica = Math.min(temp,
                    Math.max(mat.fusionC() + 50.0, 1538.0));
            if (Double.isNaN(ce.colorTemp) || ce.colorTemp != claveTermica) {
                int argb = ColorMetalFundido.argb(temp, mat, matId);
                ce.argb = argb;
                int alfaAd = ColorMetalFundido.alfaAditivo(temp, mat);
                ce.alfaAd = alfaAd;
                if (alfaAd > 0 && ((argb >>> 24) & 0xFF) != 0) {
                    int rojo = (argb >> 16) & 0xFF;
                    int verde = (argb >> 8) & 0xFF;
                    int azul = argb & 0xFF;
                    int azulAd = (int) Math.round(azul * ColorMetalFundido.ATENUACION_AZUL_ADITIVO);
                    ce.addRojo = (int) Math.round(rojo * (alfaAd / 255.0));
                    ce.addVerde = (int) Math.round(verde * (alfaAd / 255.0));
                    ce.addAzul = (int) Math.round(azulAd * (alfaAd / 255.0));
                } else {
                    ce.addRojo = ce.addVerde = ce.addAzul = 0;
                }
                ce.colorTemp = claveTermica;
            }
            int argb = ce.argb;
            if (((argb >>> 24) & 0xFF) == 0) continue;
            int alfa = 255;
            int rojo = (argb >> 16) & 0xFF;
            int verde = (argb >> 8) & 0xFF;
            int azul = argb & 0xFF;
            int n = GeometriaMetalFundido.normalizar(pepitas);
            if (n <= 0) continue;
            int full = GeometriaMetalFundido.capasCompletas(n);
            int resto = GeometriaMetalFundido.restoSuperior(n);
            int vOeste = ClientMetalCache.pepitasEn(BlockPos.asLong(bx - 1, by, bz));
            int vEste = ClientMetalCache.pepitasEn(BlockPos.asLong(bx + 1, by, bz));
            int vNorte = ClientMetalCache.pepitasEn(BlockPos.asLong(bx, by, bz - 1));
            int vSur = ClientMetalCache.pepitasEn(BlockPos.asLong(bx, by, bz + 1));
            ce.vecinoOeste = vOeste;
            ce.vecinoEste = vEste;
            ce.vecinoNorte = vNorte;
            ce.vecinoSur = vSur;
            ce.frameVisible = frame;

            if (vc == null) vc = buffers.getBuffer(TIPO);
            pose.pushPose();
            pose.translate(bx - cam.x, by - cam.y, bz - cam.z);
            Matrix4f matriz = pose.last().pose();
            Matrix3f normalMat = pose.last().normal();

            if (full > 0) {
                float yFin = full / 9.0f;
                for (int cara = 0; cara < 6; cara++) {
                    int vecino = switch (cara) {
                        case 2 -> vNorte;
                        case 3 -> vSur;
                        case 4 -> vOeste;
                        case 5 -> vEste;
                        default -> 0;
                    };
                    if (GeometriaMetalFundido.prismaCaraCubierta(n, cara, vecino)) continue;
                    float repV = cara <= 1 ? 3.0f : (float) full;
                    caraBase(vc, matriz, normalMat, cara, 0f, 0f, 0f, 1f, yFin, 1f,
                            3.0f, repV, rojo, verde, azul, alfa);
                }
            }
            if (resto > 0) {
                int capa = full;
                float y0v = capa / 9.0f;
                float y1v = (capa + 1) / 9.0f;
                for (int d = 0; d < resto; d++) {
                    int vx = GeometriaMetalFundido.voxelX(d);
                    int vz = GeometriaMetalFundido.voxelZ(d);
                    float x0v = vx / 3.0f, x1v = (vx + 1) / 3.0f;
                    float z0v = vz / 3.0f, z1v = (vz + 1) / 3.0f;
                    for (int cara = 0; cara < 6; cara++) {
                        if (!GeometriaMetalFundido.voxelCaraVisible(n, capa, vx, vz, cara,
                                vOeste, vEste, vNorte, vSur)) continue;
                        caraBase(vc, matriz, normalMat, cara, x0v, y0v, z0v, x1v, y1v, z1v,
                                1.0f, 1.0f, rojo, verde, azul, alfa);
                    }
                }
            }
            pose.popPose();
            dibujados++;
        }
        if (vc != null) buffers.endBatch(TIPO);

        // Pasada 2: ganancia aditiva cálida solo por encima del solidus, misma
        // geometría fusionada y con el mismo culling entre celdas. Reutiliza
        // color, material, visibilidad y vecinos cacheados en la pasada 1.
        int nAd = 0;
        VertexConsumer vcAd = null;
        for (int idx = 0; idx < activos.length && nAd < MAX_BLOQUES; idx++) {
            ClientMetalCache.Entrada ce = activos[idx];
            if (ce.frameVisible != frame) continue;
            if (ce.alfaAd <= 0) continue;
            int addRojo = ce.addRojo, addVerde = ce.addVerde, addAzul = ce.addAzul;
            int pepitas = ce.pepitas;
            int n = GeometriaMetalFundido.normalizar(pepitas);
            if (n <= 0) continue;
            int full = GeometriaMetalFundido.capasCompletas(n);
            int resto = GeometriaMetalFundido.restoSuperior(n);
            int vOeste = ce.vecinoOeste, vEste = ce.vecinoEste;
            int vNorte = ce.vecinoNorte, vSur = ce.vecinoSur;
            long clave = ce.clave;
            int bx = BlockPos.getX(clave);
            int by = BlockPos.getY(clave);
            int bz = BlockPos.getZ(clave);

            if (vcAd == null) vcAd = buffers.getBuffer(ADITIVO);
            pose.pushPose();
            pose.translate(bx - cam.x, by - cam.y, bz - cam.z);
            Matrix4f matriz = pose.last().pose();

            if (full > 0) {
                float yFin = full / 9.0f;
                for (int cara = 0; cara < 6; cara++) {
                    int vecino = switch (cara) {
                        case 2 -> vNorte;
                        case 3 -> vSur;
                        case 4 -> vOeste;
                        case 5 -> vEste;
                        default -> 0;
                    };
                    if (GeometriaMetalFundido.prismaCaraCubierta(n, cara, vecino)) continue;
                    caraAditiva(vcAd, matriz, cara, 0f, 0f, 0f, 1f, yFin, 1f,
                            addRojo, addVerde, addAzul);
                }
            }
            if (resto > 0) {
                int capa = full;
                float y0v = capa / 9.0f;
                float y1v = (capa + 1) / 9.0f;
                for (int d = 0; d < resto; d++) {
                    int vx = GeometriaMetalFundido.voxelX(d);
                    int vz = GeometriaMetalFundido.voxelZ(d);
                    float x0v = vx / 3.0f, x1v = (vx + 1) / 3.0f;
                    float z0v = vz / 3.0f, z1v = (vz + 1) / 3.0f;
                    for (int cara = 0; cara < 6; cara++) {
                        if (!GeometriaMetalFundido.voxelCaraVisible(n, capa, vx, vz, cara,
                                vOeste, vEste, vNorte, vSur)) continue;
                        caraAditiva(vcAd, matriz, cara, x0v, y0v, z0v, x1v, y1v, z1v,
                                addRojo, addVerde, addAzul);
                    }
                }
            }
            pose.popPose();
            nAd++;
        }
        if (vcAd != null) buffers.endBatch(ADITIVO);
    }

    /** Una cara (4 vértices) de la pasada base, con textura 32×32 repetida. */
    private static void caraBase(VertexConsumer vc, Matrix4f matriz, Matrix3f normalMat,
                                 int cara, float x0, float y0, float z0,
                                 float x1, float y1, float z1,
                                 float repU, float repV,
                                 int rojo, int verde, int azul, int alfa) {
        float[][] v = CARAS[cara];
        float[] n = NORMALES[cara];
        for (int k = 0; k < 4; k++) {
            float[] p = v[k];
            float px = p[0] < 0.5f ? x0 : x1;
            float py = p[1] < 0.5f ? y0 : y1;
            float pz = p[2] < 0.5f ? z0 : z1;
            // 1 tile de la textura 32×32 por vóxel; GL_REPEAT repite el tile.
            float uf = p[3] * repU + (p[4] < 0.5f ? addU0 : addU1);
            float vf = p[4] * repV + (p[3] < 0.5f ? addV0 : addV1);
            vc.vertex(matriz, px, py, pz)
                    .color(rojo, verde, azul, alfa)
                    .uv(uf, vf)
                    .uv2(0xF000F0)
                    .normal(normalMat, n[0], n[1], n[2])
                    .endVertex();
        }
    }

    /** Una cara (4 vértices) de la pasada aditiva, con expansión mínima anti z-fighting. */
    private static void caraAditiva(VertexConsumer vc, Matrix4f matriz, int cara,
                                    float x0, float y0, float z0,
                                    float x1, float y1, float z1,
                                    int addRojo, int addVerde, int addAzul) {
        float[][] v = CARAS[cara];
        for (int k = 0; k < 4; k++) {
            float[] p = v[k];
            float px = (p[0] < 0.5f ? x0 : x1) + (p[0] < 0.5f ? -EXP : EXP);
            float py = (p[1] < 0.5f ? y0 : y1) + (p[1] < 0.5f ? -EXP : EXP);
            float pz = (p[2] < 0.5f ? z0 : z1) + (p[2] < 0.5f ? -EXP : EXP);
            vc.vertex(matriz, px, py, pz)
                    .color(addRojo, addVerde, addAzul, 255)
                    .endVertex();
        }
    }
}
