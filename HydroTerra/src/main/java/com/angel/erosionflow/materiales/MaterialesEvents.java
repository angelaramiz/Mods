package com.angel.erosionflow.materiales;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.net.MaterialSync;
import com.angel.erosionflow.net.Net;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Engancha el recargador de materiales al ciclo de recursos de Forge y
 * sincroniza la tabla con los clientes (H1-F4).
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class MaterialesEvents {

    private MaterialesEvents() {}

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new MaterialReloadListener());
    }

    /** Tras cargar datapacks (incluido /reload) o al entrar un jugador, reenvía la tabla. */
    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        MaterialSync paquete = new MaterialSync(Materiales.jsonActivo());
        for (ServerPlayer jugador : event.getPlayers()) {
            Net.sendMateriales(jugador, paquete);
        }
    }

    /** Refuerzo en el login para que el cliente tenga la tabla activa desde el primer tick. */
    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer jugador) {
            Net.sendMateriales(jugador, new MaterialSync(Materiales.jsonActivo()));
        }
    }
}
