package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.ErosionFlow;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Activación puntual del motor térmico al colocar lava o un bloque junto a
 * ella (H3-F4): solo se registran los vecinos afectados; nunca se escanea el
 * mundo ni se cargan chunks.
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class CalorEventos {

    private CalorEventos() {}

    private static void activar(ServerLevel sl, BlockPos pos, long ahora) {
        MapaCalor mapa = MapaCalor.get(sl);
        if (mapa.contiene(pos)) return;
        double actual = TemperaturaMundo.getTemperatura(sl, pos, ahora);
        if (actual <= ModeloTemperatura.AMBIENTE_C + 0.5) {
            TemperaturaMundo.setTemperatura(sl, pos, ModeloTemperatura.AMBIENTE_C + 1.0, ahora);
        }
    }

    private static void alCambiarEstado(ServerLevel sl, BlockPos pos) {
        long ahora = sl.getGameTime();
        BlockState state = sl.getBlockState(pos);
        if (MotorCalor.esLava(state)) {
            for (Direction d : Direction.values()) {
                BlockPos np = pos.relative(d);
                if (!sl.isLoaded(np)) continue;
                if (MotorCalor.relevante(sl.getBlockState(np))) activar(sl, np, ahora);
            }
        } else if (MotorCalor.relevante(state)) {
            for (Direction d : Direction.values()) {
                BlockPos np = pos.relative(d);
                if (!sl.isLoaded(np)) continue;
                if (MotorCalor.esLava(sl.getBlockState(np))) {
                    activar(sl, pos, ahora);
                    break;
                }
            }
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        alCambiarEstado(sl, event.getPos());
    }

    @SubscribeEvent
    public static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        alCambiarEstado(sl, event.getPos());
    }
}
