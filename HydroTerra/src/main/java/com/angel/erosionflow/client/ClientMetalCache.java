package com.angel.erosionflow.client;

import com.angel.erosionflow.temperatura.ModeloTermicoCliente;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;

import java.util.Iterator;
import java.util.Map;

/**
 * Caché cliente de las celdas activas de metal fundido (cuenta en pepitas y
 * temperatura suavizada) para el render 3×3×9. Sin datos para celdas frías,
 * vacías o solidificadas.
 *
 * <p>H3-F14 fix ronda 4: entre sincronizaciones (cada 20 ticks) la
 * temperatura se predice con el mismo enfriamiento exponencial del servidor
 * ({@link ModeloTermicoCliente}), de modo que el color y el brillo bajan de
 * forma continua mientras el bloque sigue líquido.</p>
 */
public final class ClientMetalCache {
    public static final class Entrada {
        public final long clave;
        public int pepitas;
        public double objetivo;
        public double mostrada;
        public final ModeloTermicoCliente modelo = new ModeloTermicoCliente();
        // Caché de render reutilizada entre frames mientras el bloque y la
        // temperatura de color no cambien.
        public com.angel.erosionflow.blocks.MoltenMetalBlock bloque;
        public String materialId = "";
        public com.angel.erosionflow.materiales.Material material;
        public double colorTemp = Double.NaN;
        public int argb;
        /** Fantasma de un tick de costura: celda que dejó de llegar en MetalSync
         * pero cuyo bloque aún puede verse como MoltenMetalBlock un fotograma. */
        public boolean fantasma;
        public long genSync;

        Entrada(long clave, int pepitas, double temp) {
            this.clave = clave;
            this.pepitas = pepitas;
            this.objetivo = temp;
            this.mostrada = temp;
            this.modelo.solicitar(temp, ModeloTermicoCliente.tauLiquidoPorDefecto(), true);
        }
    }

    private static final Long2ObjectOpenHashMap<Entrada> CELDAS = new Long2ObjectOpenHashMap<>();
    private static Entrada[] instantanea = new Entrada[0];
    private static long syncGen = 0L;

    private ClientMetalCache() {}

    private static void reconstruirInstantanea() {
        instantanea = CELDAS.isEmpty() ? new Entrada[0] : CELDAS.values().toArray(new Entrada[0]);
    }

    public static void reemplazar(Map<Long, int[]> pepitas, Map<Long, Double> temps) {
        boolean cambio = false;
        long gen = ++syncGen;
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
                Entrada v = e.getValue();
                if (!v.fantasma && v.pepitas > 0) {
                    // Fantasma de costura: conserva la última celda un ciclo
                    // para no dejar un fotograma vacío si MetalSync llega antes
                    // que el cambio de bloque a sólido.
                    v.fantasma = true;
                    v.genSync = gen;
                    cambio = true;
                } else if (gen - v.genSync >= 2) {
                    it.remove();
                    cambio = true;
                }
            } else {
                Entrada v = e.getValue();
                v.pepitas = p[0];
                v.objetivo = t;
                v.fantasma = false;
                v.genSync = gen;
                v.modelo.solicitar(t, ModeloTermicoCliente.tauLiquidoPorDefecto(), true);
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
                    Entrada nueva = new Entrada(clave, n.getValue()[0], t);
                    nueva.genSync = gen;
                    CELDAS.put(clave, nueva);
                    cambio = true;
                }
            }
        }
        if (cambio) reconstruirInstantanea();
    }

    /**
     * Avanza la predicción hasta el tick continuo dado y actualiza
     * {@code mostrada}. Sin asignaciones por entrada ni por fotograma.
     */
    public static void avanzarSuavizado(double tickNow) {
        Entrada[] vistas = instantanea;
        for (int i = 0; i < vistas.length; i++) {
            Entrada e = vistas[i];
            if (e.fantasma) continue;
            e.mostrada = e.modelo.avanzarYMostrar(tickNow);
        }
    }

    /** Compatibilidad con la firma anterior basada en segundos. */
    public static void avanzarSuavizado(double dtSeg, double tickNow) {
        avanzarSuavizado(tickNow);
    }

    /** Instantánea para iterar en el render sin crear iteradores ni cajas. */
    public static Entrada[] instantanea() {
        return instantanea;
    }

    /** Pepitas de una celda por clave de posición, sin boxear {@code Long}. */
    public static int pepitasEn(long clave) {
        Entrada e = CELDAS.get(clave);
        return e == null || e.fantasma ? 0 : e.pepitas;
    }

    public static void clear() {
        CELDAS.clear();
        instantanea = new Entrada[0];
        syncGen = 0L;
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
