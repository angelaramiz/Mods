package com.angel.erosionflow.client;

import com.angel.erosionflow.temperatura.ModeloTemperatura;
import net.minecraft.core.BlockPos;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Copia cliente mínima de las temperaturas activas para tooltips/render
 * (se llena por {@code HeatSync} en H3-F5; en H3-F1 devuelve ambiente).
 */
public final class ClientCalorCache {
    private static final Map<Long, Double> TEMPS = new ConcurrentHashMap<>();

    private ClientCalorCache() {}

    public static double temperatura(BlockPos pos) {
        return TEMPS.getOrDefault(pos.asLong(), ModeloTemperatura.AMBIENTE_C);
    }

    public static void set(BlockPos pos, double temp) {
        if (temp <= ModeloTemperatura.AMBIENTE_C + 0.5) TEMPS.remove(pos.asLong());
        else TEMPS.put(pos.asLong(), temp);
    }

    public static void clear() {
        TEMPS.clear();
    }

    /** Sustituye el caché por la instantánea recibida del servidor. */
    public static void reemplazar(Map<Long, Double> nuevas) {
        TEMPS.clear();
        if (nuevas != null) {
            for (Map.Entry<Long, Double> e : nuevas.entrySet()) {
                if (e.getValue() != null && e.getValue() > ModeloTemperatura.AMBIENTE_C + 0.5) {
                    TEMPS.put(e.getKey(), e.getValue());
                }
            }
        }
    }

    public static Map<Long, Double> mapa() {
        return TEMPS;
    }
}
