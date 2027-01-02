package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.MetalParcialBlock;
import com.angel.erosionflow.materiales.AsociacionMaterial;
import com.angel.erosionflow.materiales.FormaMaterial;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.materiales.TablaMateriales;
import com.angel.erosionflow.temperatura.CalorMetal;
import com.angel.erosionflow.temperatura.ColorMetalFundido;
import com.angel.erosionflow.temperatura.GeometriaMetalParcial;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * H3-F12: capa translúcida emisiva continua sobre la textura base intacta de
 * los bloques de metal. Una sola textura blanca 32x32 tintada por vértice
 * con el RGB y el alfa de {@link com.angel.erosionflow.temperatura.EscalaBrilloTermico};
 * un solo RenderType; sin asignaciones por bloque/fotograma; límite de 56
 * bloques.
 *
 * <p>Fix v0.2.2: los bloques parciales ({@code MetalParcialBlock}) ya no se
 * dibujan como una losa de altura pepitas/81 que cubría todo el tile: la
 * capa emisiva usa EXACTAMENTE las mismas cajas de vóxeles que el líquido al
 * solidificar ({@link GeometriaMetalParcial}) y el color continuo de
 * {@link ColorMetalFundido#argbSolido}. El alfa ya no se fuerza a 210 en los
 * parciales (eso producía un salto al cruzar el umbral visible).</p>
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RenderCalorMetal {

    public static final ResourceLocation TEXTURA =
            new ResourceLocation(ErosionFlow.MODID, "textures/block/metal_overlay_brillo.png");
    /** H3-F14 fix ronda 4: capa emisiva realmente sin luz direccional (shader de haz). */
    private static final class Estados extends RenderStateShard {
        private Estados() { super("erosionflow_calor_estados", () -> {}, () -> {}); }
        static ShaderStateShard beacon() { return RENDERTYPE_BEACON_BEAM_SHADER; }
        static TextureStateShard textura() { return new TextureStateShard(TEXTURA, false, false); }
        static TransparencyStateShard translucida() { return TRANSLUCENT_TRANSPARENCY; }
        static DepthTestStateShard lequal() { return LEQUAL_DEPTH_TEST; }
        static CullStateShard sinCull() { return NO_CULL; }
        static WriteMaskStateShard soloColor() { return COLOR_WRITE; }
    }
    private static final RenderType TIPO = RenderType.create(
            "erosionflow_calor_metal",
            DefaultVertexFormat.BLOCK,
            VertexFormat.Mode.QUADS,
            256, false, true,
            RenderType.CompositeState.builder()
                    .setShaderState(Estados.beacon())
                    .setTextureState(Estados.textura())
                    .setTransparencyState(Estados.translucida())
                    .setDepthTestState(Estados.lequal())
                    .setCullState(Estados.sinCull())
                    .setWriteMaskState(Estados.soloColor())
                    .createCompositeState(false));
    private static final double DIST_MAX_SQ = 56.0 * 56.0;
    /** Inflado mínimo de la capa sobre el modelo para evitar z-fighting. */
    private static final float A = -0.003f;
    private static final float B = 1.003f;
    private static final float EPS_CAJA = 0.0015f;

    private static final Direction[] DIRS = {
            Direction.DOWN, Direction.UP, Direction.NORTH,
            Direction.SOUTH, Direction.WEST, Direction.EAST
    };

    /** Por cara: 4 vértices {x,y,z,u,v} en coordenadas unitarias de caja. */
    private static final float[][][] CARAS_UNIT = {
            {{0, 0, 0, 0, 0}, {1, 0, 0, 1, 0}, {1, 0, 1, 1, 1}, {0, 0, 1, 0, 1}}, // DOWN
            {{0, 1, 0, 0, 0}, {0, 1, 1, 0, 1}, {1, 1, 1, 1, 1}, {1, 1, 0, 1, 0}}, // UP
            {{0, 1, 0, 0, 0}, {1, 1, 0, 1, 0}, {1, 0, 0, 1, 1}, {0, 0, 0, 0, 1}}, // NORTH
            {{1, 1, 1, 0, 0}, {0, 1, 1, 1, 0}, {0, 0, 1, 1, 1}, {1, 0, 1, 0, 1}}, // SOUTH
            {{0, 1, 1, 0, 0}, {0, 1, 0, 1, 0}, {0, 0, 0, 1, 1}, {0, 0, 1, 0, 1}}, // WEST
            {{1, 1, 0, 0, 0}, {1, 1, 1, 1, 0}, {1, 0, 1, 1, 1}, {1, 0, 0, 0, 1}}  // EAST
    };
    private static final float[][] NORMALES = {
            {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}
    };

    private static final Map<Block, DatosBloque> CACHE = new IdentityHashMap<>();
    private static TablaMateriales tablaCache;
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();
    private static final BlockPos.MutableBlockPos VECINO = new BlockPos.MutableBlockPos();
    private static final float[] CAJAS = new float[GeometriaMetalParcial.MAX_CAJAS
            * GeometriaMetalParcial.FLOATS_POR_CAJA];
    private static long ultimoNanos;
    private static ClientLevel nivelAnterior;

    private record DatosBloque(Material material, String materialId) {}

    private RenderCalorMetal() {}

    private static DatosBloque datosDe(Block block) {
        TablaMateriales tabla = ClientMaterialCache.tabla();
        if (tabla != tablaCache) {
            CACHE.clear();
            tablaCache = tabla;
        }
        if (CACHE.containsKey(block)) return CACHE.get(block);
        DatosBloque datos = null;
        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(block);
        if (block instanceof MetalParcialBlock parcial) {
            Material m = tabla.porId(parcial.materialId()).orElse(null);
            if (m != null && m.esMetalElaborado()) datos = new DatosBloque(m, parcial.materialId());
        } else if (key != null) {
            String id = key.toString();
            AsociacionMaterial a = Materiales.asociacionDe(id).orElse(null);
            if (a != null && (a.forma() == FormaMaterial.BLOQUE || a.forma() == FormaMaterial.MARCO)) {
                Material m = tabla.porId(a.materialId()).orElse(null);
                if (m != null && m.esMetalElaborado()) datos = new DatosBloque(m, a.materialId());
            }
        }
        CACHE.put(block, datos);
        return datos;
    }

    private static boolean solido(ClientLevel level, int x, int y, int z) {
        VECINO.set(x, y, z);
        BlockState st = level.getBlockState(VECINO);
        return !(st.getBlock() instanceof LightBlock) && st.isSolidRender(level, VECINO);
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Map<Long, ClientCalorCache.Entrada> activos = ClientCalorCache.entradas();
        if (activos.isEmpty()) {
            RenderOxidoMetal.render(event);
            return;
        }

        long ahoraNanos = System.nanoTime();
        ultimoNanos = ahoraNanos;
        double tickNow = mc.level.getGameTime() + event.getPartialTick();
        ClientCalorCache.avanzarSuavizado(tickNow);

        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = null;
        boolean dibujado = false;

        for (Map.Entry<Long, ClientCalorCache.Entrada> e : activos.entrySet()) {
            double temp = e.getValue().mostrada;
            if (temp < 400.0) continue;
            POS.set(e.getKey());
            int px = POS.getX(), py = POS.getY(), pz = POS.getZ();
            double dx = px + 0.5 - cam.x;
            double dy = py + 0.5 - cam.y;
            double dz = pz + 0.5 - cam.z;
            if (dx * dx + dy * dy + dz * dz > DIST_MAX_SQ) continue;
            BlockState state = mc.level.getBlockState(POS);
            DatosBloque datos = datosDe(state.getBlock());
            if (datos == null) continue;
            // v0.2.2: misma curva/escala continua que el líquido en el solidus.
            int argb = ColorMetalFundido.argbSolido(temp, datos.material(), datos.materialId());
            int alfa = (argb >>> 24) & 0xFF;
            if (alfa == 0) continue;
            if (vc == null) vc = buffers.getBuffer(TIPO);
            int rojo = (argb >> 16) & 0xFF;
            int verde = (argb >> 8) & 0xFF;
            int azul = argb & 0xFF;

            boolean parcial = state.getBlock() instanceof MetalParcialBlock;
            int nCajas;
            if (parcial) {
                int pep = state.getValue(MetalParcialBlock.PEPITAS);
                nCajas = GeometriaMetalParcial.cajas(pep, CAJAS);
                if (nCajas <= 0) continue;
            } else {
                CAJAS[0] = A; CAJAS[1] = A; CAJAS[2] = A;
                CAJAS[3] = B; CAJAS[4] = B; CAJAS[5] = B;
                nCajas = 1;
            }
            boolean tapa0 = solido(mc.level, px, py - 1, pz);
            boolean tapa1 = solido(mc.level, px, py + 1, pz);
            boolean tapa2 = solido(mc.level, px, py, pz - 1);
            boolean tapa3 = solido(mc.level, px, py, pz + 1);
            boolean tapa4 = solido(mc.level, px - 1, py, pz);
            boolean tapa5 = solido(mc.level, px + 1, py, pz);

            pose.pushPose();
            pose.translate(px - cam.x, py - cam.y, pz - cam.z);
            Matrix4f matriz = pose.last().pose();
            Matrix3f normal = pose.last().normal();
            for (int b = 0; b < nCajas; b++) {
                int o = b * GeometriaMetalParcial.FLOATS_POR_CAJA;
                float x0 = CAJAS[o], y0 = CAJAS[o + 1], z0 = CAJAS[o + 2];
                float x1 = CAJAS[o + 3], y1 = CAJAS[o + 4], z1 = CAJAS[o + 5];
                float xa = x0 - EPS_CAJA, ya = y0 - EPS_CAJA, za = z0 - EPS_CAJA;
                float xb = x1 + EPS_CAJA, yb = y1 + EPS_CAJA, zb = z1 + EPS_CAJA;
                for (int cara = 0; cara < 6; cara++) {
                    // Solo se consulta el vecino si la cara cae en el borde del bloque.
                    boolean borde = switch (cara) {
                        case 0 -> y0 <= 0.0001f;
                        case 1 -> y1 >= 0.9999f;
                        case 2 -> z0 <= 0.0001f;
                        case 3 -> z1 >= 0.9999f;
                        case 4 -> x0 <= 0.0001f;
                        default -> x1 >= 0.9999f;
                    };
                    if (borde) {
                        boolean tapada = switch (cara) {
                            case 0 -> tapa0;
                            case 1 -> tapa1;
                            case 2 -> tapa2;
                            case 3 -> tapa3;
                            case 4 -> tapa4;
                            default -> tapa5;
                        };
                        if (tapada) continue;
                    }
                    float[][] v = CARAS_UNIT[cara];
                    float[] n = NORMALES[cara];
                    for (int k = 0; k < 4; k++) {
                        float[] p = v[k];
                        float vx = p[0] < 0.5f ? xa : xb;
                        float vy = p[1] < 0.5f ? ya : yb;
                        float vz = p[2] < 0.5f ? za : zb;
                        vc.vertex(matriz, vx, vy, vz)
                                .color(rojo, verde, azul, alfa)
                                .uv(p[3], p[4])
                                .overlayCoords(OverlayTexture.NO_OVERLAY)
                                .uv2(0xF000F0)
                                .normal(normal, n[0], n[1], n[2])
                                .endVertex();
                    }
                }
            }
            pose.popPose();
            dibujado = true;
        }
        if (dibujado) buffers.endBatch(TIPO);
        // H3-F20: la costra de óxido se superpone al brillo térmico H3-F12
        // (RenderOxidoMetal la atenúa mientras el metal sigue incandescente).
        RenderOxidoMetal.render(event);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientCalorCache.clear();
        ClientMetalCache.clear();
        ClientOxidacionCache.clear();
        nivelAnterior = null;
        ultimoNanos = 0L;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        ClientLevel actual = Minecraft.getInstance().level;
        if (actual != nivelAnterior) {
            // Cambio de dimensión, entrada/salida de mundo: no arrastrar caché.
            nivelAnterior = actual;
            ClientCalorCache.clear();
            ClientMetalCache.clear();
            ClientOxidacionCache.clear();
            ultimoNanos = 0L;
        }
    }

    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel && event.getChunk() instanceof net.minecraft.world.level.chunk.LevelChunk lc) {
            ClientCalorCache.quitarChunk(lc.getPos().x, lc.getPos().z);
            ClientMetalCache.quitarChunk(lc.getPos().x, lc.getPos().z);
            ClientOxidacionCache.quitarChunk(lc.getPos().x, lc.getPos().z);
        }
    }

    /** ¿El bloque tiene datos de brillo? (para pruebas/otros render). */
    public static boolean esRenderizable(String id) {
        return CalorMetal.esBloqueMetal(id);
    }
}
