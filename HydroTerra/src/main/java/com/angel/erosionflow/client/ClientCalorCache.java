package com.angel.erosionflow.client;

import com.angel.erosionflow.temperatura.ModeloTemperatura;
import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Copia cliente mínima de las temperaturas activas para tooltips/render
 * (H3-F2/F5/F12). Guarda el objetivo recibido del servidor y un valor
 * suavizado que avanza cada fotograma para que el brillo no dé escalones
 * entre sincronizaciones (cada 20 ticks). Sin datos para bloques fríos.
 */
public final class ClientCalorCache {
    public static final class Entrada {
        public double objetivo;
        public double mostrada;

        Entrada(double temp) {
            this.objetivo = temp;
            this.mostrada = temp;
        }
    }

    private static final Map<Long, Entrada> TEMPS = new HashMap<>();

    private ClientCalorCache() {}

    public static double temperatura(BlockPos pos) {
        Entrada e = TEMPS.get(pos.asLong());
        return e == null ? ModeloTemperatura.AMBIENTE_C : e.objetivo;
    }

    public static void set(BlockPos pos, double temp) {
        long key = pos.asLong();
        if (temp <= ModeloTemperatura.AMBIENTE_C + 0.5) {
            TEMPS.remove(key);
        } else {
            Entrada e = TEMPS.get(key);
            if (e == null) TEMPS.put(key, new Entrada(temp));
            else e.objetivo = temp;
        }
    }

    public static void clear() {
        TEMPS.clear();
    }

    /** Sustituye el objetivo con la instantánea recibida del servidor. */
    public static void reemplazar(Map<Long, Double> nuevas) {
        if (nuevas == null || nuevas.isEmpty()) {
            TEMPS.clear();
            return;
        }
        Iterator<Map.Entry<Long, Entrada>> it = TEMPS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Long, Entrada> e = it.next();
            Double v = nuevas.get(e.getKey());
            if (v == null || v <= ModeloTemperatura.AMBIENTE_C + 0.5) {
                it.remove();
            } else {
                e.getValue().objetivo = v;
            }
        }
        for (Map.Entry<Long, Double> n : nuevas.entrySet()) {
            double v = n.getValue() == null ? 0.0 : n.getValue();
            if (v <= ModeloTemperatura.AMBIENTE_C + 0.5) continue;
            TEMPS.computeIfAbsent(n.getKey(), k -> new Entrada(v));
        }
    }

    /**
     * Avanza el valor mostrado hacia el objetivo. Se llama desde el render
     * con el delta de tiempo real (segundos); sin asignaciones por entrada.
     */
    public static void avanzarSuavizado(double dtSeg) {
        if (TEMPS.isEmpty()) return;
        double dt = Math.max(0.0, Math.min(0.25, dtSeg));
        if (dt <= 0.0) return;
        double factor = 1.0 - Math.exp(-dt / 0.35);
        for (Entrada e : TEMPS.values()) {
            double d = e.objetivo - e.mostrada;
            if (Math.abs(d) < 0.02) {
                e.mostrada = e.objetivo;
            } else {
                e.mostrada += d * factor;
            }
        }
    }

    public static Map<Long, Entrada> entradas() {
        return TEMPS;
    }

    public static int tamano() {
        return TEMPS.size();
    }

    /** Quita del caché las entradas de un chunk descargado en el cliente. */
    public static void quitarChunk(int chunkX, int chunkZ) {
        if (TEMPS.isEmpty()) return;
        Iterator<Long> it = TEMPS.keySet().iterator();
        while (it.hasNext()) {
            long l = it.next();
            BlockPos p = BlockPos.of(l);
            if ((p.getX() >> 4) == chunkX && (p.getZ() >> 4) == chunkZ) it.remove();
        }
    }
}
