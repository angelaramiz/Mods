package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.atmos.AtmosphereSim;
import com.angel.erosionflow.atmos.Efectos;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Niebla de smog: a más concentración, más oscura y corta la vista.
 *
 * <p>Anti-lag por diseño: sin geometría ni entidades — solo dos eventos de
 * niebla por frame con matemática trivial sobre tiers discretos (0-4). El
 * tier discreto evita parpadeo y recálculo constante; el color lo pone el
 * gas dominante (gris humo, amarillo sulfuro, marrón polvo).</p>
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class SmogClientEvents {
    /** Cuánto tiñe el gas el color del cielo (0..1 a factor máximo). */
    static final float COLOR_WEIGHT = 0.8f;
    /** Cuánto se acorta la vista a factor máximo (0..1). */
    static final float RANGE_CUT = 0.7f;

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        int[] levels = playerLevels();
        if (levels == null) return;
        Efectos.Config cfg = EfectosCliente.config();
        float factor = Efectos.factorNeblina(levels, cfg);
        if (factor <= 0f) return;
        float f = Math.min(1f, factor) * COLOR_WEIGHT;
        int color = Efectos.dominanteDanino(levels).color;
        event.setRed(AtmosphereSim.blendChannel(event.getRed(), color, 16, f));
        event.setGreen(AtmosphereSim.blendChannel(event.getGreen(), color, 8, f));
        event.setBlue(AtmosphereSim.blendChannel(event.getBlue(), color, 0, f));
    }

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        int[] levels = playerLevels();
        if (levels == null) return;
        float factor = Efectos.factorNeblina(levels, EfectosCliente.config());
        if (factor <= 0f) return;
        float escala = Math.max(0.05f, 1f - RANGE_CUT * Math.min(1.25f, factor));
        // RenderFog exige cancelarlo para que el escalado aplique.
        event.scaleFarPlaneDistance(escala);
        event.scaleNearPlaneDistance(escala);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLogout(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        ClientAirCache.clear();
    }

    /** Niveles del chunk del jugador (null sin jugador). */
    private static int[] playerLevels() {
        var player = Minecraft.getInstance().player;
        if (player == null) return null;
        return ClientAirCache.levels(new ChunkPos(player.blockPosition()));
    }
}
