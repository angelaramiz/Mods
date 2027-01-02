package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.MoltenMetalBlock;
import com.angel.erosionflow.items.CucharonColada;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.registry.EFItems;
import com.angel.erosionflow.temperatura.ColorMetalFundido;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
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
            if (b instanceof MoltenMetalBlock) bloques.add(b);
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

    public static int colorBloque(BlockState state, BlockAndTintGetter nivel, BlockPos pos, int tintIndex) {
        if (tintIndex != 0 || !(state.getBlock() instanceof MoltenMetalBlock m)) return -1;
        String matId = m.materialId();
        Material mat = Materiales.tablaActiva().porId(matId).orElse(null);
        double temp = pos != null ? ClientCalorCache.temperatura(pos) : ModeloTemperatura.AMBIENTE_C;
        // recién colocado y aún sin instantánea: nunca mostrar un fundido frío
        if (temp <= ModeloTemperatura.AMBIENTE_C + 0.5) {
            temp = mat != null ? mat.fusionMaxC() : 1200.0;
        }
        return ColorMetalFundido.rgb(temp, mat, matId);
    }

    /** Capa 1 del cucharón (metal interior): mismo color que el bloque fundido. */
    public static int colorItem(ItemStack stack, int tintIndex) {
        if (tintIndex != 1 || stack == null || stack.isEmpty()) return -1;
        if (!CucharonColada.lleno(stack)) return ColorMetalFundido.rgbCucharon(false, "", 20.0);
        return ColorMetalFundido.rgbCucharon(true, CucharonColada.material(stack),
                CucharonColada.temperaturaC(stack));
    }
}
