package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Daño al tocar/pisar bloques calientes (H3-F5): una vez por segundo, solo
 * sobre la posición de la entidad y el bloque bajo sus pies, consultando el
 * mapa disperso (O(1)). No daña en creativo/espectador ni a entidades
 * inmunes al fuego; tampoco a ≤50 °C.
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class DanioTermicoEventos {

    private DanioTermicoEventos() {}

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity e = event.getEntity();
        if (!(e.level() instanceof ServerLevel sl)) return;
        if (e.tickCount % 20 != 0) return;
        if (e.isSpectator()) return;
        if (e instanceof Player p && p.isCreative()) return;
        long ahora = sl.getGameTime();
        BlockPos pos = e.blockPosition();
        double temp = TemperaturaMundo.getTemperatura(sl, pos, ahora);
        BlockPos abajo = pos.below();
        double tempAbajo = TemperaturaMundo.getTemperatura(sl, abajo, ahora);
        if (tempAbajo > temp) {
            temp = tempAbajo;
            pos = abajo;
        }
        if (temp <= ModeloTemperatura.SEGURO_C) return;
        String id = TemperaturaMundo.idBloque(sl.getBlockState(pos));
        Material mat = Materiales.asociacionDe(id)
                .flatMap(a -> Materiales.tablaActiva().porId(a.materialId())).orElse(null);
        double danio = CalorMetal.danioPorIntervalo(temp, mat, false, e.fireImmune());
        if (danio > 0) {
            e.hurt(sl.damageSources().hotFloor(), (float) danio);
        }
    }
}
