package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.blocks.BellowsBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Aire forzado temporal (H3-F3): un fuelle manual accionado a mano inyecta
 * aire durante unos segundos en su posición; las fuentes adyacentes lo
 * consultan para subir a su máximo con aire forzado. Compatible en el futuro
 * con una manivela o rueda de agua mediante {@link #activar}. Sin energía
 * animal. Los boosts son transitorios (no se guardan en el mundo).
 */
public final class AireForzado {

    private AireForzado() {}

    public static final int DURACION_DEFECTO_TICKS = 100;

    private static final Map<ServerLevel, Map<BlockPos, Long>> ACTIVOS =
            Collections.synchronizedMap(new WeakHashMap<>());

    public static int duracionTicks() {
        try {
            return Math.max(10, com.angel.erosionflow.config.EFConfig.FUELLE_DURACION_TICKS.get());
        } catch (RuntimeException | LinkageError sinConfig) {
            return DURACION_DEFECTO_TICKS;
        }
    }

    /** Activa un soplo de aire forzado en {@code pos} durante {@code duracionTicks}. */
    public static void activar(ServerLevel level, BlockPos pos, long duracionTicks) {
        if (level == null || pos == null) return;
        long ahora = level.getGameTime();
        long hasta = ahora + Math.max(1, duracionTicks);
        Map<BlockPos, Long> mapa = ACTIVOS.computeIfAbsent(level, k -> new HashMap<>());
        mapa.put(pos.immutable(), hasta);
        // H3-F12b: solo animación visual del fuelle; el aire forzado no cambia.
        if (level.getBlockState(pos).getBlock() instanceof BellowsBlock fuelle) {
            fuelle.iniciarSoplido(level, pos);
        }
    }

    public static void activar(ServerLevel level, BlockPos pos) {
        activar(level, pos, duracionTicks());
    }

    public static boolean activo(ServerLevel level, BlockPos pos, long ahora) {
        if (level == null || pos == null) return false;
        Map<BlockPos, Long> mapa = ACTIVOS.get(level);
        if (mapa == null) return false;
        Long hasta = mapa.get(pos);
        if (hasta == null) return false;
        if (hasta <= ahora) {
            mapa.remove(pos);
            return false;
        }
        return true;
    }

    public static long restante(ServerLevel level, BlockPos pos, long ahora) {
        Map<BlockPos, Long> mapa = ACTIVOS.get(level);
        if (mapa == null) return 0;
        Long hasta = mapa.get(pos);
        return hasta == null ? 0 : Math.max(0, hasta - ahora);
    }

    /** {@code true} si la propia posición o alguno de sus 6 vecinos tiene aire forzado. */
    public static boolean enVecindad(ServerLevel level, BlockPos centro, long ahora) {
        if (activo(level, centro, ahora)) return true;
        for (Direction d : Direction.values()) {
            if (activo(level, centro.relative(d), ahora)) return true;
        }
        return false;
    }

    public static void limpiar(ServerLevel level) {
        Map<BlockPos, Long> mapa = ACTIVOS.get(level);
        if (mapa != null) {
            long ahora = level.getGameTime();
            Iterator<Map.Entry<BlockPos, Long>> it = mapa.entrySet().iterator();
            while (it.hasNext()) {
                if (it.next().getValue() <= ahora) it.remove();
            }
            if (mapa.isEmpty()) ACTIVOS.remove(level);
        }
    }
}
