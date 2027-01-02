package com.angel.erosionflow.client;

import com.angel.erosionflow.temperatura.ModeloTemperatura;
import com.angel.erosionflow.temperatura.ModeloTermicoCliente;
import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Copia cliente mínima de las temperaturas activas para tooltips/render
 * (H3-F2/F5/F12). Guarda el último valor recibido del servidor y lo extrapola
 * con el modelo de enfriamiento del servidor ({@link ModeloTermicoCliente})
 * entre sincronizaciones (cada 20 ticks), de modo que el brillo de los
 * sólidos calientes también evoluciona de forma continua. Sin datos para
 * bloques fríos.
 */
public final class ClientCalorCache {
    public static final class Entrada {
        public double objetivo;
        public double mostrada;
        public final ModeloTermicoCliente modelo = new ModeloTermicoCliente();
        public boolean pendiente = true;

        Entrada(double temp) {
            this.objetivo = temp;
            this.mostrada = temp;
            this.modelo.solicitar(temp, ModeloTermicoCliente.tauSolidoPorDefecto(), false);
        }
    }

    private static final Map<Long, Entrada> TEMPS = new HashMap<>();

    private ClientCalorCache() {}

    public static double temperatura(BlockPos pos) {
        Entrada e = TEMPS.get(pos.asLong());
        return e == null ? ModeloTemperatura.AMBIENTE_C : e.mostrada;
    }

    /**
     * Espeja la temperatura del líquido realmente dibujado (RenderMetalFundido)
     * para que en la costura líquido→sólido el cliente ya tenga ese valor en la
     * caché térmica aunque el HeatSync del sólido llegue en el tick siguiente.
     */
    public static void actualizarLiquido(long clave, double temp, double tickNow, double fallbackTau) {
        if (temp <= ModeloTemperatura.AMBIENTE_C + 0.5) return;
        Entrada e = TEMPS.get(clave);
        if (e == null) {
            e = new Entrada(temp);
            TEMPS.put(clave, e);
        }
        e.objetivo = temp;
        e.pendiente = false;
        e.modelo.reiniciar(temp, tickNow, fallbackTau);
        e.mostrada = temp;
    }

    public static void set(BlockPos pos, double temp) {
        long key = pos.asLong();
        if (temp <= ModeloTemperatura.AMBIENTE_C + 0.5) {
            TEMPS.remove(key);
        } else {
            Entrada e = TEMPS.get(key);
            if (e == null) {
                TEMPS.put(key, new Entrada(temp));
            } else {
                e.objetivo = temp;
                e.pendiente = true;
                e.modelo.solicitar(temp, ModeloTermicoCliente.tauSolidoPorDefecto(), false);
            }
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
                e.getValue().pendiente = true;
                e.getValue().modelo.solicitar(v, ModeloTermicoCliente.tauSolidoPorDefecto(), false);
            }
        }
        for (Map.Entry<Long, Double> n : nuevas.entrySet()) {
            double v = n.getValue() == null ? 0.0 : n.getValue();
            if (v <= ModeloTemperatura.AMBIENTE_C + 0.5) continue;
            TEMPS.computeIfAbsent(n.getKey(), k -> new Entrada(v));
        }
    }

    /** Avanza la predicción hasta el tick continuo dado (sin asignaciones por entrada). */
    public static void avanzarSuavizado(double tickNow) {
        if (TEMPS.isEmpty()) return;
        for (Entrada e : TEMPS.values()) {
            e.mostrada = e.modelo.avanzarYMostrar(tickNow);
        }
    }

    /** Compatibilidad con la firma anterior basada en segundos. */
    public static void avanzarSuavizado(double dtSeg, double tickNow) {
        avanzarSuavizado(tickNow);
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
