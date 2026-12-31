package com.angel.erosionflow.client;

import com.angel.erosionflow.atmos.AtmosGas;
import com.angel.erosionflow.net.AirSync;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ChunkPos;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Caché cliente de niveles de gas (solo lectura para el render).
 * Las entradas caducan a los 15 s sin actualización: si el servidor deja
 * de enviar un chunk (aire limpio), la niebla se disipa sola.
 */
public class ClientAirCache {
    /** Ticks de juego sin actualización antes de olvidar un chunk (15 s). */
    static final long EXPIRY_TICKS = 300;

    private record Sample(int[] levels, long tick) {}

    private static final Map<ChunkPos, Sample> CACHE = new ConcurrentHashMap<>();

    public static void update(AirSync msg) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        long now = level.getGameTime();
        for (AirSync.Entry e : msg.entries()) {
            CACHE.put(new ChunkPos(e.x(), e.z()),
                    new Sample(e.values().clone(), now));
        }
    }

    /** Niveles del chunk (ceros si desconocido o caducado). */
    public static int[] levels(ChunkPos pos) {
        Sample s = CACHE.get(pos);
        if (s == null) return new int[AtmosGas.values().length];
        var level = Minecraft.getInstance().level;
        if (level == null) return new int[AtmosGas.values().length];
        if (level.getGameTime() - s.tick() > EXPIRY_TICKS) {
            CACHE.remove(pos);
            return new int[AtmosGas.values().length];
        }
        return s.levels().clone();
    }

    static int size() {
        return CACHE.size();
    }
}
