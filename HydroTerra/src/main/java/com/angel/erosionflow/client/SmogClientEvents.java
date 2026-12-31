package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.atmos.AtmosphereSim;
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
        int tier = AtmosphereSim.chunkTier(levels);
        if (tier == 0) return;
        float f = AtmosphereSim.fogFactor(tier) * COLOR_WEIGHT;
        int color = AtmosphereSim.dominant(levels).color;
        event.setRed(AtmosphereSim.blendChannel(event.getRed(), color, 16, f));
        event.setGreen(AtmosphereSim.blendChannel(event.getGreen(), color, 8, f));
        event.setBlue(AtmosphereSim.blendChannel(event.getBlue(), color, 0, f));
    }

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        int[] levels = playerLevels();
        if (levels == null) return;
        float factor = AtmosphereSim.fogFactor(
                AtmosphereSim.chunkTier(levels));
        if (factor <= 0f) return;
        // RenderFog exige cancelarlo para que el escalado aplique.
        event.scaleFarPlaneDistance(1f - RANGE_CUT * factor);
        event.scaleNearPlaneDistance(1f - RANGE_CUT * factor);
        event.setCanceled(true);
    }

    /** Niveles del chunk del jugador (null sin jugador). */
    private static int[] playerLevels() {
        var player = Minecraft.getInstance().player;
        if (player == null) return null;
        return ClientAirCache.levels(new ChunkPos(player.blockPosition()));
    }
}
