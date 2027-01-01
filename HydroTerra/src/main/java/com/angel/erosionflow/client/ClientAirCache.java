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
    /**
     * Ticks de juego sin actualización antes de olvidar un chunk. H6-F2
     * sincroniza solo cambios (y envía ceros al limpiarse), así que la caché
     * se conserva mientras el servidor mantenga el chunk contaminado; se
     * limpia al desconectarse del mundo. Un valor enorme evita que la niebla
     * o las hojas pardas parpadeen con contaminación estable.
     */
    static final long EXPIRY_TICKS = 120000;

    private record Sample(int[] levels, long tick) {}

    private static final Map<ChunkPos, Sample> CACHE = new ConcurrentHashMap<>();

    public static void update(AirSync msg) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null) return;
        long now = level.getGameTime();
        java.util.Set<ChunkPos> recolorear = new java.util.HashSet<>();
        for (AirSync.Entry e : msg.entries()) {
            ChunkPos cp = new ChunkPos(e.x(), e.z());
            Sample previo = CACHE.get(cp);
            int nivelAntes = previo == null ? 0
                    : com.angel.erosionflow.atmos.Efectos.nivelDanino(previo.levels());
            int nivelAhora = com.angel.erosionflow.atmos.Efectos.nivelDanino(e.values());
            CACHE.put(cp, new Sample(e.values().clone(), now));
            // Reconstruir solo si cambió de forma visible (categoría o tramo de 100).
            if ((nivelAntes == 0) != (nivelAhora == 0)
                    || nivelAntes / 100 != nivelAhora / 100) {
                recolorear.add(cp);
            }
        }
        if (!recolorear.isEmpty() && mc.levelRenderer != null) {
            int yMin = level.getMinBuildHeight();
            int yMax = level.getMaxBuildHeight() - 1;
            for (ChunkPos cp : recolorear) {
                mc.levelRenderer.setBlocksDirty(cp.getMinBlockX(), yMin, cp.getMinBlockZ(),
                        cp.getMaxBlockX(), yMax, cp.getMaxBlockZ());
            }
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

    /** Vacía la caché (al salir del mundo o cambiar de dimensión). */
    public static void clear() {
        CACHE.clear();
    }
}
