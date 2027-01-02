package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.temperatura.CalorMetal;
import com.angel.erosionflow.temperatura.EscalaBrilloTermico;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import com.angel.erosionflow.temperatura.Termica;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
 * H3-F12: tinte térmico de los ítems de metal (inventario, barra rápida,
 * mano y tirados en el mundo). Usa ItemColors sobre el modelo del ítem;
 * envuelve los modelos de inventario para forzar tintIndex 0 también en los
 * ítems de bloque, y devuelve -1 (sin tinte) cuando el ítem está frío.
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ColoresMetalCaliente {

    private ColoresMetalCaliente() {}

    @SubscribeEvent
    public static void onItemColors(RegisterColorHandlersEvent.Item event) {
        List<Item> items = new ArrayList<>();
        for (String id : Materiales.asociaciones().keySet()) {
            if (!CalorMetal.esItemMetal(id)) continue;
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
            if (item != null) items.add(item);
        }
        if (!items.isEmpty()) {
            event.register(ColoresMetalCaliente::color, items.toArray(new Item[0]));
        }
    }

    @SubscribeEvent
    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        for (var entry : event.getModels().entrySet()) {
            ResourceLocation key = entry.getKey();
            if (!(key instanceof ModelResourceLocation mrl)) continue;
            if (!"inventory".equals(mrl.getVariant())) continue;
            String id = mrl.getNamespace() + ":" + mrl.getPath();
            if (!CalorMetal.esItemMetal(id)) continue;
            BakedModel original = entry.getValue();
            if (original != null && !(original instanceof ModeloConTinte)) {
                entry.setValue(new ModeloConTinte(original));
            }
        }
    }

    public static int color(ItemStack stack, int tintIndex) {
        if (tintIndex != 0 || stack == null || stack.isEmpty()) return -1;
        if (!Termica.tieneTemperatura(stack)) return -1;
        String id = Termica.idItem(stack);
        if (!CalorMetal.esItemMetal(id)) return -1;
        long ahora;
        var level = Minecraft.getInstance().level;
        if (level != null) {
            ahora = level.getGameTime();
        } else {
            ahora = stack.getTag() != null ? stack.getTag().getLong(Termica.TAG_TICK) : 0L;
        }
        double temp = Termica.leerTemperaturaItem(stack, ahora, EFConfig.velocidadTermica());
        Material mat = ModeloTemperatura.materialDeObjeto(id, ClientMaterialCache.tabla());
        int rgb = EscalaBrilloTermico.tinteItemRgb(temp, mat);
        return rgb == 0 ? -1 : (0xFF000000 | rgb);
    }

    /** Modelo de inventario con todas las caras marcadas para tinte (tintIndex 0). */
    static final class ModeloConTinte extends BakedModelWrapper<BakedModel> {
        private final List<BakedQuad> quadsInventario;

        ModeloConTinte(BakedModel original) {
            super(original);
            this.quadsInventario = forzarTinte(original.getQuads(null, null, RandomSource.create(42L)));
        }

        private static List<BakedQuad> forzarTinte(List<BakedQuad> entrada) {
            if (entrada == null || entrada.isEmpty()) return entrada == null ? List.of() : entrada;
            List<BakedQuad> salida = new ArrayList<>(entrada.size());
            for (BakedQuad q : entrada) {
                if (q.getTintIndex() == 0) {
                    salida.add(q);
                } else {
                    salida.add(new BakedQuad(q.getVertices(), 0, q.getDirection(),
                            q.getSprite(), q.isShade(), q.hasAmbientOcclusion()));
                }
            }
            return List.copyOf(salida);
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand) {
            if (state == null && side == null) return quadsInventario;
            return super.getQuads(state, side, rand);
        }
    }
}
