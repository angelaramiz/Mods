package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.MoltenMetalBlock;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.temperatura.ColorMetalFundido;
import com.angel.erosionflow.temperatura.ModeloTermicoCliente;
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
 * textura 32×32 luminosa {@code metal_animada.png} (los modelos de bloque y
 * cucharón siguen usando {@code molten_<id>_still} y {@code molten_<id>_flow})
 * teñida por
 * {@link ColorMetalFundido} con la escala H3-F12.
 *
 * <p>H3-F14 fix ronda 4 (rendimiento): una SOLA pasada de render. La antigua
 * segunda pasada aditiva se integró en el tinte (mismo brillo final en
 * pantalla, la mitad de relleno). Además se omiten caras tapadas por bloques
 * opacos/vecinos fundidos (incluida la tapa/base y alturas parciales) y las
 * caras traseras respecto a la cámara antes de emitir vértices; la matriz de
 * bloque se reutiliza sin push/pop ni asignaciones por bloque.</p>
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RenderMetalFundido {

    private static final double DIST_MAX_SQ = 96.0 * 96.0;
    private static final int MAX_BLOQUES = 512;
    private static final ResourceLocation TEX_METAL =
            new ResourceLocation(ErosionFlow.MODID, "textures/block/metal_animada.png");
    private static final RenderType TIPO;

    /** Acceso a estados protegidos de RenderStateShard. */
    private static final class Estados extends RenderStateShard {
        private Estados() { super("erosionflow_metal_fundido", () -> {}, () -> {}); }
        static ShaderStateShard shaderTranslucido() { return RENDERTYPE_TRANSLUCENT_SHADER; }
        static TextureStateShard texturaMetal() { return new TextureStateShard(TEX_METAL, false, false); }
        static TransparencyStateShard opaca() { return NO_TRANSPARENCY; }
        static WriteMaskStateShard colorDepth() { return COLOR_DEPTH_WRITE; }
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
                        .setTransparencyState(Estados.opaca())
                        .setDepthTestState(Estados.lequal())
                        .setCullState(Estados.cull())
                        .setLightmapState(Estados.lightmap())
                        .setWriteMaskState(Estados.colorDepth())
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
    /** Desplazamientos por cara: 0 down,1 up,2 north,3 south,4 west,5 east. */
    private static final int[] DX = {0, 0, 0, 0, -1, 1};
    private static final int[] DY = {-1, 1, 0, 0, 0, 0};
    private static final int[] DZ = {0, 0, -1, 1, 0, 0};

    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();
    private static final BlockPos.MutableBlockPos NEIGH = new BlockPos.MutableBlockPos();
    private static final Matrix4f MATRIZ = new Matrix4f();
    private static long ultimoNanos = 0L;
    private static long frameId = 0L;
    private static long dibujadosUltimoFrame = 0L;
    private static long quadsUltimoFrame = 0L;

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

    public static long bloquesDibujadosUltimoFrame() {
        return dibujadosUltimoFrame;
    }

    public static long quadsUltimoFrame() {
        return quadsUltimoFrame;
    }

    private static boolean esOpaco(ClientLevel level, int x, int y, int z) {
        NEIGH.set(x, y, z);
        BlockState st = level.getBlockState(NEIGH);
        return st.isSolidRender(level, NEIGH);
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        ClientMetalCache.Entrada[] activos = ClientMetalCache.instantanea();
        if (activos.length == 0) {
            dibujadosUltimoFrame = 0;
            quadsUltimoFrame = 0;
            return;
        }
        long ahoraNanos = System.nanoTime();
        double dt = ultimoNanos == 0L ? 0.0 : (ahoraNanos - ultimoNanos) * 1e-9;
        ultimoNanos = ahoraNanos;
        // Tick continuo del cliente para interpolar el enfriamiento entre sincronizaciones.
        double tickNow = level.getGameTime() + event.getPartialTick();
        ClientMetalCache.avanzarSuavizado(tickNow);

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

        frameId++;
        int dibujados = 0;
        long quads = 0;
        VertexConsumer vc = null;
        Matrix4f base = pose.last().pose();
        Matrix3f normalMat = pose.last().normal();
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
            // Solo las celdas que siguen siendo líquido espejan su temperatura
            // a la caché térmica (un fantasma de costura sobre un sólido ya no
            // debe sobrescribir el τ real del bloque parcial).
            ClientCalorCache.actualizarLiquido(ce.clave, temp, tickNow, ModeloTermicoCliente.tauSolidoPorDefecto());
            String matId = molido.materialId();
            if (ce.bloque != molido || !matId.equals(ce.materialId) || ce.material == null) {
                ce.bloque = molido;
                ce.materialId = matId;
                ce.material = material(matId);
                ce.colorTemp = Double.NaN;
            }
            Material mat = ce.material;
            if (mat == null) continue;
            // A partir de max(fusionC+50, 1538) el color ya es constante:
            // misma clave térmica => mismo ARGB.
            double claveTermica = Math.min(temp, Math.max(mat.fusionC() + 50.0, 1538.0));
            if (Double.isNaN(ce.colorTemp) || ce.colorTemp != claveTermica) {
                ce.argb = ColorMetalFundido.argb(temp, mat, matId);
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
            int vArriba = ClientMetalCache.pepitasEn(BlockPos.asLong(bx, by + 1, bz));
            int vAbajo = ClientMetalCache.pepitasEn(BlockPos.asLong(bx, by - 1, bz));

            // Cámara relativa al origen del bloque (para descartar caras traseras).
            double dxCam = cam.x - bx;
            double dyCam = cam.y - by;
            double dzCam = cam.z - bz;

            // Se calcula cada vecino una sola vez (vecino fundido u opaco).
            boolean opOeste = vOeste == 0 && esOpaco(level, bx - 1, by, bz);
            boolean opEste = vEste == 0 && esOpaco(level, bx + 1, by, bz);
            boolean opNorte = vNorte == 0 && esOpaco(level, bx, by, bz - 1);
            boolean opSur = vSur == 0 && esOpaco(level, bx, by, bz + 1);
            boolean opArriba = vArriba == 0 && esOpaco(level, bx, by + 1, bz);
            boolean opAbajo = vAbajo == 0 && esOpaco(level, bx, by - 1, bz);

            boolean emitio = false;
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
                    boolean opVecino = switch (cara) {
                        case 0 -> opAbajo;
                        case 1 -> opArriba;
                        case 2 -> opNorte;
                        case 3 -> opSur;
                        case 4 -> opOeste;
                        default -> opEste;
                    };
                    if (GeometriaMetalFundido.prismaCaraTapada(n, cara, vecino, opVecino,
                            vArriba, opArriba, vAbajo, opAbajo)) continue;
                    if (!GeometriaMetalFundido.caraFrenteCamara(cara, dxCam, dyCam, dzCam,
                            0f, 0f, 0f, 1f, yFin, 1f)) continue;
                    if (vc == null) vc = buffers.getBuffer(TIPO);
                    if (!emitio) {
                        MATRIZ.set(base).translate(bx - (float) cam.x, by - (float) cam.y, bz - (float) cam.z);
                        emitio = true;
                    }
                    float repV = cara <= 1 ? 3.0f : (float) full;
                    caraBase(vc, MATRIZ, normalMat, cara, 0f, 0f, 0f, 1f, yFin, 1f,
                            3.0f, repV, rojo, verde, azul, alfa);
                    quads++;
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
                        if (!GeometriaMetalFundido.voxelCaraVisibleVertical(n, capa, vx, vz, cara,
                                vArriba, vAbajo)) continue;
                        // Vecino opaco en la dirección de la cara (solo bordes de celda).
                        boolean bordeX = vx + DX[cara] < 0 || vx + DX[cara] >= 3;
                        boolean bordeZ = vz + DZ[cara] < 0 || vz + DZ[cara] >= 3;
                        boolean opCara = switch (cara) {
                            case 0 -> opAbajo;
                            case 1 -> opArriba;
                            case 2 -> bordeZ && vz == 0 && opNorte;
                            case 3 -> bordeZ && vz == 2 && opSur;
                            case 4 -> bordeX && vx == 0 && opOeste;
                            case 5 -> bordeX && vx == 2 && opEste;
                            default -> false;
                        };
                        if (opCara) continue;
                        if (!GeometriaMetalFundido.caraFrenteCamara(cara, dxCam, dyCam, dzCam,
                                x0v, y0v, z0v, x1v, y1v, z1v)) continue;
                        if (vc == null) vc = buffers.getBuffer(TIPO);
                        if (!emitio) {
                            MATRIZ.set(base).translate(bx - (float) cam.x, by - (float) cam.y, bz - (float) cam.z);
                            emitio = true;
                        }
                        caraBase(vc, MATRIZ, normalMat, cara, x0v, y0v, z0v, x1v, y1v, z1v,
                                1.0f, 1.0f, rojo, verde, azul, alfa);
                        quads++;
                    }
                }
            }
            dibujados++;
        }
        if (vc != null) buffers.endBatch(TIPO);
        dibujadosUltimoFrame = dibujados;
        quadsUltimoFrame = quads;
    }

    /** Una cara (4 vértices) de la pasada única, con textura 32×32 repetida. */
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
}
