package com.angel.erosionflow.client;

import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Caché cliente de las celdas activas de metal fundido (cuenta en pepitas y
 * temperatura suavizada) para el render 3×3×9. Sin datos para celdas frías,
 * vacías o solidificadas.
 */
public final class ClientMetalCache {
    public static final class Entrada {
        public int pepitas;
        public double objetivo;
        public double mostrada;

        Entrada(int pepitas, double temp) {
            this.pepitas = pepitas;
            this.objetivo = temp;
            this.mostrada = temp;
        }
    }

    private static final Map<Long, Entrada> CELDAS = new HashMap<>();

    private ClientMetalCache() {}

    public static void reemplazar(Map<Long, int[]> pepitas, Map<Long, Double> temps) {
        if ((pepitas == null || pepitas.isEmpty()) && (temps == null || temps.isEmpty())) {
            CELDAS.clear();
            return;
        }
        Iterator<Map.Entry<Long, Entrada>> it = CELDAS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Long, Entrada> e = it.next();
            int[] p = pepitas == null ? null : pepitas.get(e.getKey());
            Double t = temps == null ? null : temps.get(e.getKey());
            if (p == null || p[0] <= 0 || t == null || t <= 20.5) {
                it.remove();
            } else {
                e.getValue().pepitas = p[0];
                e.getValue().objetivo = t;
            }
        }
        if (pepitas == null) return;
        for (Map.Entry<Long, int[]> n : pepitas.entrySet()) {
            if (n.getValue() == null || n.getValue()[0] <= 0) continue;
            Double t = temps == null ? null : temps.get(n.getKey());
            if (t == null || t <= 20.5) continue;
            Entrada e = CELDAS.get(n.getKey());
            if (e == null) CELDAS.put(n.getKey(), new Entrada(n.getValue()[0], t));
        }
    }

    public static void avanzarSuavizado(double dtSeg) {
        if (CELDAS.isEmpty()) return;
        double dt = Math.max(0.0, Math.min(0.25, dtSeg));
        if (dt <= 0.0) return;
        double factor = 1.0 - Math.exp(-dt / 0.35);
        for (Entrada e : CELDAS.values()) {
            double d = e.objetivo - e.mostrada;
            if (Math.abs(d) < 0.02) e.mostrada = e.objetivo;
            else e.mostrada += d * factor;
        }
    }

    public static Map<Long, Entrada> entradas() {
        return CELDAS;
    }

    public static void clear() {
        CELDAS.clear();
    }

    public static void quitarChunk(int chunkX, int chunkZ) {
        if (CELDAS.isEmpty()) return;
        Iterator<Long> it = CELDAS.keySet().iterator();
        while (it.hasNext()) {
            BlockPos p = BlockPos.of(it.next());
            if ((p.getX() >> 4) == chunkX && (p.getZ() >> 4) == chunkZ) it.remove();
        }
    }
}
