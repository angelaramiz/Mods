package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.MoltenMetalBlock;
import com.angel.erosionflow.items.CucharonColada;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.registry.EFItems;
import com.angel.erosionflow.temperatura.ColorMetalFundido;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/**
 * H3-F14: tintes dinámicos. Bloques de metal fundido (color base de la
 * textura de vetas/costra escalado con la temperatura) y el cucharón de
 * colada lleno (capa del metal con el mismo color que el metal fundido).
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ColorMetalFundidoClient {

    private ColorMetalFundidoClient() {}

    @SubscribeEvent
    public static void onBlockColors(RegisterColorHandlersEvent.Block event) {
        List<Block> bloques = new ArrayList<>();
        for (Block b : ForgeRegistries.BLOCKS) {
            if (b instanceof MoltenMetalBlock || b instanceof com.angel.erosionflow.blocks.MetalParcialBlock) {
                bloques.add(b);
            }
        }
        if (!bloques.isEmpty()) {
            event.register(ColorMetalFundidoClient::colorBloque, bloques.toArray(new Block[0]));
        }
    }

    @SubscribeEvent
    public static void onItemColors(RegisterColorHandlersEvent.Item event) {
        event.register(ColorMetalFundidoClient::colorItem, EFItems.CASTING_LADLE.get());
        event.register(com.angel.erosionflow.items.ItemPepitaMetal::colorItem, EFItems.METAL_NUGGET.get());
    }

    /**
     * H3-F14 fix: el cucharón lleno usa un modelo con render emisivo
     * ({@link RenderType#entityTranslucentEmissive}) sobre el atlas de
     * bloques, de modo que la capa de metal incandescente brilla igual de día
     * que de noche en mano, inventario y suelo. El cucharón vacío conserva el
     * render normal (interior oscuro).
     */
    @SubscribeEvent
    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        for (var entry : event.getModels().entrySet()) {
            ResourceLocation key = entry.getKey();
            String ks = key.toString();
            if (!ks.equals("erosionflow:casting_ladle#inventory")
                    && !(key instanceof ModelResourceLocation mrl
                        && "erosionflow".equals(mrl.getNamespace())
                        && "casting_ladle".equals(mrl.getPath())
                        && "inventory".equals(mrl.getVariant()))) continue;
            BakedModel original = entry.getValue();
            if (original != null && !(original instanceof ModeloCucharonEmisivo)) {
                entry.setValue(new ModeloCucharonEmisivo(original));
            }
        }
    }

    /**
     * Tras aplicar el horneado, refresca la caché de ItemModelShaper para que
     * el cucharón use ya el modelo envuelto (emisivo si está lleno).
     */
    @SubscribeEvent
    public static void onBakingCompleted(ModelEvent.BakingCompleted event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getItemRenderer() != null) {
            mc.getItemRenderer().getItemModelShaper().rebuildCache();
        }
    }

    /**
     * RenderType propio del metal del cucharón: shader de haz de faro (sin
     * luz direccional ni lightmap = emisivo full-bright real), formato BLOCK,
     * opaco (la geometría ya recorta la silueta del metal) y con escritura de
     * profundidad para que el orden de lotes no afecte.
     */
    private static final RenderType METAL_CUCH = crearMetalCucharon();

    private static final class Estados extends RenderStateShard {
        private Estados() { super("erosionflow_cucharon_estados", () -> {}, () -> {}); }
        static ShaderStateShard beacon() { return RENDERTYPE_BEACON_BEAM_SHADER; }
        static TextureStateShard atlas() { return new TextureStateShard(InventoryMenu.BLOCK_ATLAS, false, false); }
        static TransparencyStateShard opaca() { return NO_TRANSPARENCY; }
        static DepthTestStateShard lequal() { return LEQUAL_DEPTH_TEST; }
        static CullStateShard cull() { return CULL; }
        static WriteMaskStateShard colorDepth() { return COLOR_DEPTH_WRITE; }
    }

    private static RenderType crearMetalCucharon() {
        return RenderType.create(
                "erosionflow_cucharon_metal",
                DefaultVertexFormat.BLOCK,
                VertexFormat.Mode.QUADS,
                256, false, true,
                RenderType.CompositeState.builder()
                        .setShaderState(Estados.beacon())
                        .setTextureState(Estados.atlas())
                        .setTransparencyState(Estados.opaca())
                        .setDepthTestState(Estados.lequal())
                        .setCullState(Estados.cull())
                        .setWriteMaskState(Estados.colorDepth())
                        .createCompositeState(false));
    }

    /** Modelo del cucharón: capa de cuerpo + capa de metal separadas. */
    static final class ModeloCucharonEmisivo extends BakedModelWrapper<BakedModel> {
        /** Separación en z (bloques) entre la capa de metal y el cuerpo. */
        private static final float DELTA_Z = 0.002f;
        /** Filas (y de textura 32×32) que forman la silueta opaca del metal. */
        private static final int[][] FILAS_METAL = {
                {6, 18, 23}, {7, 17, 24}, {8, 16, 25}, {9, 15, 26},
                {10, 15, 26}, {11, 16, 25}, {12, 17, 24}, {13, 18, 23}
        };
        private boolean preparado;
        private List<BakedQuad> quadsMetal = List.of();

        ModeloCucharonEmisivo(BakedModel original) {
            super(original);
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext tipo, PoseStack pose, boolean izquierda) {
            // Aplica la transformación de cámara sobre la pose, pero conserva este
            // wrapper (el default devolvería el modelo original sin emisión).
            originalModel.applyTransform(tipo, pose, izquierda);
            return this;
        }

        /**
         * H3-F14 fix ronda 4: item/generated extruye cada capa como una losa 3D
         * con caras laterales y frente/dorso coplanares (z-fighting y franjas).
         * Aquí la capa de metal se reconstruye como 8 tiras planas opacas que
         * forman la elipse exacta del sprite, separadas DELTA_Z del cuerpo.
         */
        private void prepararCapas() {
            if (preparado) return;
            preparado = true;
            RandomSource rand = RandomSource.create();
            BakedQuad sur = null, norte = null;
            List<BakedQuad> todos = originalModel.getQuads(null, null, rand);
            for (BakedQuad q : todos) {
                if (q.getTintIndex() != 1) continue;
                if (q.getDirection() == Direction.SOUTH) sur = q;
                else if (q.getDirection() == Direction.NORTH) norte = q;
            }
            List<BakedQuad> out = new ArrayList<>(FILAS_METAL.length * 2);
            if (sur != null) {
                out.addAll(construirTiras(sur, true));
            }
            if (norte != null) {
                out.addAll(construirTiras(norte, false));
            }
            quadsMetal = out;
        }

        private static List<BakedQuad> construirTiras(BakedQuad plantilla, boolean sur) {
            List<BakedQuad> out = new ArrayList<>(FILAS_METAL.length);
            com.mojang.blaze3d.vertex.VertexFormat fmt = DefaultVertexFormat.BLOCK;
            var sprite = plantilla.getSprite();
            float u0 = sprite.getU0(), u1 = sprite.getU1();
            float v0 = sprite.getV0(), v1 = sprite.getV1();
            int[] base = plantilla.getVertices();
            float dz = sur ? DELTA_Z : -DELTA_Z;
            for (int[] fila : FILAS_METAL) {
                int yPix = fila[0], x0 = fila[1], x1 = fila[2] + 1;
                int[] v = base.clone();
                for (int k = 0; k < 4; k++) {
                    int off = k * 8;
                    float px = Float.intBitsToFloat(v[off]);
                    float py = Float.intBitsToFloat(v[off + 1]);
                    float pz = Float.intBitsToFloat(v[off + 2]);
                    float u = Float.intBitsToFloat(v[off + 4]);
                    float uv = Float.intBitsToFloat(v[off + 5]);
                    // Coordenada de recorte según el lado de sprite que usa la plantilla.
                    float fx = (u - u0) / Math.max(1e-6f, u1 - u0);
                    float fy = (uv - v0) / Math.max(1e-6f, v1 - v0);
                    float xa = x0 / 32f, xb = x1 / 32f;
                    float ya = 1f - yPix / 32f, yb = 1f - (yPix + 1) / 32f;
                    float nx = fx < 0.5f ? xa : xb;
                    float ny = fy < 0.5f ? ya : yb;
                    v[off] = Float.floatToRawIntBits(nx);
                    v[off + 1] = Float.floatToRawIntBits(ny);
                    v[off + 2] = Float.floatToRawIntBits(pz + dz);
                    v[off + 4] = Float.floatToRawIntBits(u0 + nx * (u1 - u0));
                    v[off + 5] = Float.floatToRawIntBits(v0 + (1f - ny) * (v1 - v0));
                }
                out.add(new BakedQuad(v, 1, plantilla.getDirection(), sprite, plantilla.isShade()));
            }
            return out;
        }

        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            prepararCapas();
            boolean lleno = stack != null && !stack.isEmpty() && CucharonColada.lleno(stack);
            RenderType tipoMetal = lleno ? METAL_CUCH
                    : RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS);
            return List.of(
                    new ModeloCapa(originalModel, 0, RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS), null),
                    new ModeloCapa(originalModel, 1, tipoMetal, quadsMetal));
        }

        @Override
        public List<RenderType> getRenderTypes(ItemStack stack, boolean fabulous) {
            if (stack != null && !stack.isEmpty() && CucharonColada.lleno(stack)) {
                return List.of(METAL_CUCH);
            }
            return super.getRenderTypes(stack, fabulous);
        }
    }

    /**
     * Un pase del cucharón: capa 0 usa los quads del cuerpo; capa 1 usa las
     * tiras planas opacas del metal (o los quads generados si está vacío).
     */
    static final class ModeloCapa extends BakedModelWrapper<BakedModel> {
        private final int capa;
        private final RenderType tipo;
        private final List<BakedQuad> personalizados;

        ModeloCapa(BakedModel original, int capa, RenderType tipo, List<BakedQuad> personalizados) {
            super(original);
            this.capa = capa;
            this.tipo = tipo;
            this.personalizados = personalizados;
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext t, PoseStack pose, boolean izquierda) {
            originalModel.applyTransform(t, pose, izquierda);
            return this;
        }

        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            return List.of(this);
        }

        @Override
        public List<RenderType> getRenderTypes(ItemStack stack, boolean fabulous) {
            return List.of(tipo);
        }

        private List<BakedQuad> filtrar(List<BakedQuad> quads) {
            if (quads.isEmpty()) return List.of();
            List<BakedQuad> out = new ArrayList<>(quads.size());
            for (BakedQuad q : quads) {
                if (q.getTintIndex() != capa) continue;
                // El metal ya no usa las extrusiones del modelo generado.
                if (capa == 1) continue;
                out.add(q);
            }
            return out;
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand) {
            if (personalizados != null) {
                return side == null ? personalizados : List.of();
            }
            return filtrar(originalModel.getQuads(state, side, rand));
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand,
                                        ModelData data, RenderType renderType) {
            if (personalizados != null) {
                return side == null ? personalizados : List.of();
            }
            return filtrar(originalModel.getQuads(state, side, rand, data, renderType));
        }
    }

    public static int colorBloque(BlockState state, BlockAndTintGetter nivel, BlockPos pos, int tintIndex) {
        if (tintIndex != 0) return -1;
        if (state.getBlock() instanceof com.angel.erosionflow.blocks.MetalParcialBlock parcial) {
            // v0.2.2: el tinte del modelo de bloque es SIEMPRE el color frío
            // real del metal (se hornea en la malla del chunk y no debe
            // cambiar con la temperatura). Todo el color caliente dinámico
            // (naranja→rojo→apagado) lo aporta la capa emisiva de
            // RenderCalorMetal, que sí se redibuja por fotograma; antes el
            // tinte caliente quedaba congelado en la malla y al desvanecerse
            // la capa emisiva el bloque quedaba de un color intermedio (blanco
            // / tan / mostaza) para siempre.
            String matId = parcial.materialId();
            return 0xFF000000 | (com.angel.erosionflow.items.ItemPepitaMetal.color(matId) & 0xFFFFFF);
        }
        if (!(state.getBlock() instanceof MoltenMetalBlock m)) return -1;
        String matId = m.materialId();
        Material mat = Materiales.tablaActiva().porId(matId).orElse(null);
        double temp = pos != null ? ClientCalorCache.temperatura(pos) : ModeloTemperatura.AMBIENTE_C;
        // recién colocado y aún sin instantánea: nunca mostrar un fundido frío
        if (temp <= ModeloTemperatura.AMBIENTE_C + 0.5) {
            temp = mat != null ? mat.fusionMaxC() : 1200.0;
        }
        return ColorMetalFundido.rgb(temp, mat, matId);
    }

    /**
     * Capa 1 del cucharón (metal interior): mismo color que el bloque fundido,
     * siempre opaco (alfa 0xFF) para que la capa luminosa tape el fondo oscuro.
     */
    public static int colorItem(ItemStack stack, int tintIndex) {
        if (tintIndex != 1 || stack == null || stack.isEmpty()) return -1;
        int rgb;
        if (!CucharonColada.lleno(stack)) {
            rgb = ColorMetalFundido.rgbCucharon(false, "", 20.0);
        } else {
            rgb = ColorMetalFundido.rgbCucharon(true, CucharonColada.material(stack),
                    CucharonColada.temperaturaC(stack));
        }
        return 0xFF000000 | (rgb & 0xFFFFFF);
    }
}
