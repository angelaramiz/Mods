package com.angel.erosionflow.cobre;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.EFBlocks;
import com.angel.erosionflow.edad.ErasJugador;
import com.angel.erosionflow.registry.EFItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Bloqueo por era de la receta del marco de cobre (H18-F5-C2): si un
 * jugador que aún no está en la Edad del Cobre consigue fabricar un marco en
 * la mesa, se le retira el marco y se le devuelven las 3 barras y 4 remaches.
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RecetaMarcoCobreEventos {
    private RecetaMarcoCobreEventos() {}

    @SubscribeEvent
    public static void alFabricar(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        ItemStack resultado = event.getCrafting();
        if (resultado.isEmpty()) return;
        if (!resultado.is(EFBlocks.COPPER_FRAME.get().asItem())) return;
        if (!RecetaMarcoCobre.debeBloquear(RecetaMarcoCobre.ITEM_MARCO, ErasJugador.eraDe(sp))) return;
        // Retirar el marco obtenido (cursor o inventario) y devolver los ingredientes.
        int aQuitar = resultado.getCount();
        boolean quitado = false;
        ItemStack cursor = sp.containerMenu.getCarried();
        if (!cursor.isEmpty() && cursor.is(EFBlocks.COPPER_FRAME.get().asItem())) {
            cursor.shrink(aQuitar);
            quitado = true;
        }
        for (ItemStack stack : sp.getInventory().items) {
            if (quitado) break;
            if (!stack.isEmpty() && stack.is(EFBlocks.COPPER_FRAME.get().asItem())) {
                stack.shrink(aQuitar);
                quitado = true;
            }
        }
        devolver(sp, new ItemStack(EFItems.COPPER_BAR.get(), RecetaMarcoCobre.BARRAS_RECETA));
        devolver(sp, new ItemStack(EFItems.COPPER_RIVET.get(), RecetaMarcoCobre.REMACHES_RECETA));
        sp.displayClientMessage(Component.translatable("mensaje.erosionflow.marco_bloqueado",
                Component.translatable(com.angel.erosionflow.edad.Era.COBRE.translationKey())), false);
        sp.containerMenu.broadcastChanges();
    }

    private static void devolver(ServerPlayer sp, ItemStack stack) {
        if (!sp.getInventory().add(stack)) {
            ItemEntity ie = new ItemEntity(sp.serverLevel(), sp.getX(), sp.getY() + 0.5, sp.getZ(), stack);
            ie.setDefaultPickUpDelay();
            sp.serverLevel().addFreshEntity(ie);
        }
    }
}
