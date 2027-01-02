package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.MoltenMetalBlock;
import com.angel.erosionflow.items.CucharonColada;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.registry.EFItems;
import com.angel.erosionflow.temperatura.ColorMetalFundido;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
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

    /** Modelo del cucharón: emisivo cuando contiene metal (lleno). */
    static final class ModeloCucharonEmisivo extends BakedModelWrapper<BakedModel> {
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

        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            // El modelo generado del cucharón es de una sola pasada; devolver este
            // wrapper garantiza que ItemRenderer consulte getRenderTypes de aquí.
            return List.of(this);
        }

        @Override
        public List<RenderType> getRenderTypes(ItemStack stack, boolean fabulous) {
            if (stack != null && !stack.isEmpty() && CucharonColada.lleno(stack)) {
                return List.of(RenderType.entityTranslucentEmissive(InventoryMenu.BLOCK_ATLAS));
            }
            return super.getRenderTypes(stack, fabulous);
        }
    }

    public static int colorBloque(BlockState state, BlockAndTintGetter nivel, BlockPos pos, int tintIndex) {
        if (tintIndex != 0) return -1;
        if (state.getBlock() instanceof com.angel.erosionflow.blocks.MetalParcialBlock parcial) {
            String matId = parcial.materialId();
            Material mat = Materiales.tablaActiva().porId(matId).orElse(null);
            double temp = pos != null ? ClientCalorCache.temperatura(pos) : ModeloTemperatura.AMBIENTE_C;
            int rgb;
            if (temp > 400.0) {
                rgb = com.angel.erosionflow.temperatura.EscalaBrilloTermico.muestra(temp, mat).rgb();
            } else {
                rgb = com.angel.erosionflow.items.ItemPepitaMetal.color(matId);
            }
            return 0xFF000000 | (rgb & 0xFFFFFF);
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
