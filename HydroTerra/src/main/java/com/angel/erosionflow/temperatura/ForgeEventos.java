package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.items.ItemTermico;
import com.angel.erosionflow.materiales.AsociacionMaterial;
import com.angel.erosionflow.materiales.FormaMaterial;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.registry.EFItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Forja manual sobre yunque (H3-F8): martillo + lingote caliente -> lámina. */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class ForgeEventos {
    private ForgeEventos() {}

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide) return;
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        ItemStack martillo = sp.getMainHandItem();
        boolean esMartillo = (martillo.getItem() instanceof ItemTermico it
                && it.tipo() == ItemTermico.Tipo.MARTILLO)
                || martillo.getItem() instanceof com.angel.erosionflow.items.HerramientasCobre.Martillo;
        if (!esMartillo) {
            return;
        }
        BlockPos pos = event.getPos();
        BlockState state = sl.getBlockState(pos);
        if (!(state.getBlock() instanceof AnvilBlock)) return;
        ItemStack metal = sp.getOffhandItem();
        if (metal.isEmpty()) return;
        String id = Termica.idItem(metal);
        AsociacionMaterial asoc = Materiales.asociacionDe(id).orElse(null);
        if (asoc == null || asoc.forma() != FormaMaterial.LINGOTE) return;
        Material mat = Materiales.tablaActiva().porId(asoc.materialId()).orElse(null);
        if (mat == null || !mat.esMetalElaborado()) return;

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
        long ahora = sl.getGameTime();
        double temp = Termica.leerTemperaturaItem(metal, ahora);
        if (!VentanaForja.enVentana(asoc.materialId(), temp)) {
            sp.displayClientMessage(Component.literal("Forja rechazada: "
                    + ModeloTemperatura.formatearCelsius(temp) + " °C ("
                    + VentanaForja.motivoRechazo(asoc.materialId(), temp) + "). Ventana de "
                    + asoc.materialId() + ": " + VentanaForja.descripcion(asoc.materialId())), false);
            return;
        }
        String plateId = FormasMetal.idLamina(asoc.materialId());
        Item plate = ForgeRegistries.ITEMS.getValue(new ResourceLocation(plateId));
        if (plate == null) return;
        ItemStack resultado = new ItemStack(plate, 1);
        Termica.escribirTemperaturaItem(resultado, temp, ahora);
        metal.shrink(1);
        if (!sp.getInventory().add(resultado)) {
            Block.popResource(sl, sp.blockPosition(), resultado);
        }
        martillo.hurtAndBreak(1, sp, p -> p.broadcastBreakEvent(EquipmentSlot.MAINHAND));
        sl.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.85F, 1.0F);
        sp.displayClientMessage(Component.literal("Forjado: lámina de " + mat.nombre().toLowerCase()
                + " a " + ModeloTemperatura.formatearCelsius(temp) + " °C"), false);
    }
}
