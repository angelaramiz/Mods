package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.materiales.AsociacionMaterial;
import com.angel.erosionflow.materiales.FormaMaterial;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.materiales.TablaMateriales;
import com.angel.erosionflow.temperatura.CalorMetal;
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
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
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
 * con el RGB y el alfa de {@link EscalaBrilloTermico}; un solo RenderType;
 * sin asignaciones por bloque/fotograma; caras ocultas contra bloques
 * opacos adyacentes omitidas; límite de 56 bloques.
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
    private static final float A = -0.004f;
    private static final float B = 1.004f;

    private static final Direction[] DIRS = {
            Direction.DOWN, Direction.UP, Direction.NORTH,
            Direction.SOUTH, Direction.WEST, Direction.EAST
    };

    /** Por cara: 4 vértices {x,y,z,u,v}; normales aparte. */
    private static final float[][][] CARAS = {
            // DOWN (0,-1,0)
            {{A, A, A, 0, 0}, {A, A, B, 0, 1}, {B, A, B, 1, 1}, {B, A, A, 1, 0}},
            // UP (0,1,0)
            {{A, B, A, 0, 0}, {B, B, A, 1, 0}, {B, B, B, 1, 1}, {A, B, B, 0, 1}},
            // NORTH (0,0,-1)
            {{A, B, A, 0, 0}, {A, A, A, 0, 1}, {B, A, A, 1, 1}, {B, B, A, 1, 0}},
            // SOUTH (0,0,1)
            {{B, B, B, 0, 0}, {B, A, B, 0, 1}, {A, A, B, 1, 1}, {A, B, B, 1, 0}},
            // WEST (-1,0,0)
            {{A, B, B, 0, 0}, {A, A, B, 0, 1}, {A, A, A, 1, 1}, {A, B, A, 1, 0}},
            // EAST (1,0,0)
            {{B, B, A, 0, 0}, {B, A, A, 0, 1}, {B, A, B, 1, 1}, {B, B, B, 1, 0}}
    };
    private static final float[][] NORMALES = {
            {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}
    };

    private static final Map<Block, DatosBloque> CACHE = new IdentityHashMap<>();
    private static TablaMateriales tablaCache;
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();
    private static final BlockPos.MutableBlockPos VECINO = new BlockPos.MutableBlockPos();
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
        if (block instanceof com.angel.erosionflow.blocks.MetalParcialBlock parcial) {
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
            double dx = POS.getX() + 0.5 - cam.x;
            double dy = POS.getY() + 0.5 - cam.y;
            double dz = POS.getZ() + 0.5 - cam.z;
            if (dx * dx + dy * dy + dz * dz > DIST_MAX_SQ) continue;
            BlockState state = mc.level.getBlockState(POS);
            DatosBloque datos = datosDe(state.getBlock());
            if (datos == null) continue;
            // H3-F14 fix ronda 4: misma curva de color/croma que el líquido en el
            // solidus (sin salto a gris al solidificar) y misma luminancia H3-F12.
            int argb = ColorMetalFundido.argbSolido(temp, datos.material(), datos.materialId());
            int alfa = (argb >>> 24) & 0xFF;
            if (state.getBlock() instanceof com.angel.erosionflow.blocks.MetalParcialBlock && alfa > 0) {
                // H3-F17: en la plancha/salpicadura el color caliente debe leerse nítido
                // (blanco→amarillo→naranja→rojo) sobre la textura base clara.
                alfa = Math.max(alfa, 210);
            }
            if (alfa == 0) continue;
            if (vc == null) vc = buffers.getBuffer(TIPO);
            int rojo = (argb >> 16) & 0xFF;
            int verde = (argb >> 8) & 0xFF;
            int azul = argb & 0xFF;

            float alto = 1.0f;
            if (state.getBlock() instanceof com.angel.erosionflow.blocks.MetalParcialBlock parcial) {
                alto = com.angel.erosionflow.temperatura.MetalPepitas.alturaParcial(
                        state.getValue(com.angel.erosionflow.blocks.MetalParcialBlock.PEPITAS));
            }
            pose.pushPose();
            pose.translate(POS.getX() - cam.x, POS.getY() - cam.y, POS.getZ() - cam.z);
            Matrix4f matriz = pose.last().pose();
            Matrix3f normal = pose.last().normal();
            for (int cara = 0; cara < 6; cara++) {
                VECINO.setWithOffset(POS, DIRS[cara]);
                BlockState vecino = mc.level.getBlockState(VECINO);
                // H3-F14 fix ronda 4: el bloque de luz técnica de la
                // transición no debe tapar la cara emisiva del sólido.
                if (!(vecino.getBlock() instanceof net.minecraft.world.level.block.LightBlock)
                        && vecino.isSolidRender(mc.level, VECINO)) continue;
                float[][] v = CARAS[cara];
                float[] n = NORMALES[cara];
                for (int k = 0; k < 4; k++) {
                    float[] p = v[k];
                    float py = p[1] < 0.5f ? p[1] * alto : p[1] * alto;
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
