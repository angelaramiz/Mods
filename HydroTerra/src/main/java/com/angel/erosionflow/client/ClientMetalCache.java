package com.angel.erosionflow.client;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;

import java.util.Iterator;
import java.util.Map;

/**
 * Caché cliente de las celdas activas de metal fundido (cuenta en pepitas y
 * temperatura suavizada) para el render 3×3×9. Sin datos para celdas frías,
 * vacías o solidificadas.
 *
 * <p>H3-F19 fix ronda 1: mapa primitivo (sin boxeo de {@code Long}) para las
 * consultas de vecinos durante el render y una instantánea en arreglo que se
 * reconstruye solo al recibir datos; el camino por frame no asigna objetos.</p>
 */
public final class ClientMetalCache {
    public static final class Entrada {
        public final long clave;
        public int pepitas;
        public double objetivo;
        public double mostrada;
        // H3-F19 fix ronda 1: caché de render reutilizada entre los dos pases
        // y entre frames mientras el bloque y la temperatura de color no cambien.
        public com.angel.erosionflow.blocks.MoltenMetalBlock bloque;
        public String materialId = "";
        public com.angel.erosionflow.materiales.Material material;
        public double colorTemp = Double.NaN;
        public int argb;
        public int alfaAd;
        public int addRojo;
        public int addVerde;
        public int addAzul;
        public int vecinoOeste, vecinoEste, vecinoNorte, vecinoSur;
        public long frameVisible = -1L;

        Entrada(long clave, int pepitas, double temp) {
            this.clave = clave;
            this.pepitas = pepitas;
            this.objetivo = temp;
            this.mostrada = temp;
        }
    }

    private static final Long2ObjectOpenHashMap<Entrada> CELDAS = new Long2ObjectOpenHashMap<>();
    private static Entrada[] instantanea = new Entrada[0];

    private ClientMetalCache() {}

    private static void reconstruirInstantanea() {
        instantanea = CELDAS.isEmpty() ? new Entrada[0] : CELDAS.values().toArray(new Entrada[0]);
    }

    public static void reemplazar(Map<Long, int[]> pepitas, Map<Long, Double> temps) {
        boolean cambio = false;
        if ((pepitas == null || pepitas.isEmpty()) && (temps == null || temps.isEmpty())) {
            if (!CELDAS.isEmpty()) {
                CELDAS.clear();
                instantanea = new Entrada[0];
            }
            return;
        }
        Iterator<Long2ObjectOpenHashMap.Entry<Entrada>> it = CELDAS.long2ObjectEntrySet().iterator();
        while (it.hasNext()) {
            Long2ObjectOpenHashMap.Entry<Entrada> e = it.next();
            long clave = e.getLongKey();
            int[] p = pepitas == null ? null : pepitas.get(clave);
            Double t = temps == null ? null : temps.get(clave);
            if (p == null || p[0] <= 0 || t == null || t <= 20.5) {
                it.remove();
                cambio = true;
            } else {
                e.getValue().pepitas = p[0];
                e.getValue().objetivo = t;
            }
        }
        if (pepitas != null) {
            for (Map.Entry<Long, int[]> n : pepitas.entrySet()) {
                if (n.getValue() == null || n.getValue()[0] <= 0) continue;
                long clave = n.getKey();
                Double t = temps == null ? null : temps.get(clave);
                if (t == null || t <= 20.5) continue;
                Entrada e = CELDAS.get(clave);
                if (e == null) {
                    CELDAS.put(clave, new Entrada(clave, n.getValue()[0], t));
                    cambio = true;
                }
            }
        }
        if (cambio) reconstruirInstantanea();
    }

    public static void avanzarSuavizado(double dtSeg) {
        Entrada[] vistas = instantanea;
        if (vistas.length == 0) return;
        double dt = Math.max(0.0, Math.min(0.25, dtSeg));
        if (dt <= 0.0) return;
        double factor = 1.0 - Math.exp(-dt / 0.35);
        for (int i = 0; i < vistas.length; i++) {
            Entrada e = vistas[i];
            double d = e.objetivo - e.mostrada;
            if (Math.abs(d) < 0.02) e.mostrada = e.objetivo;
            else e.mostrada += d * factor;
        }
    }

    /** Instantánea para iterar en el render sin crear iteradores ni cajas. */
    public static Entrada[] instantanea() {
        return instantanea;
    }

    /** Pepitas de una celda por clave de posición, sin boxear {@code Long}. */
    public static int pepitasEn(long clave) {
        Entrada e = CELDAS.get(clave);
        return e == null ? 0 : e.pepitas;
    }

    public static void clear() {
        CELDAS.clear();
        instantanea = new Entrada[0];
    }

    public static void quitarChunk(int chunkX, int chunkZ) {
        if (CELDAS.isEmpty()) return;
        boolean cambio = false;
        Iterator<Long2ObjectOpenHashMap.Entry<Entrada>> it = CELDAS.long2ObjectEntrySet().iterator();
        while (it.hasNext()) {
            long clave = it.next().getLongKey();
            if ((BlockPos.getX(clave) >> 4) == chunkX && (BlockPos.getZ(clave) >> 4) == chunkZ) {
                it.remove();
                cambio = true;
            }
        }
        if (cambio) reconstruirInstantanea();
    }
}
