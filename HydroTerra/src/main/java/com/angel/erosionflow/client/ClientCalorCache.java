package com.angel.erosionflow.client;

import com.angel.erosionflow.blocks.MetalParcialBlock;
import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.materiales.AsociacionMaterial;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.temperatura.MetalPepitas;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import com.angel.erosionflow.temperatura.ModeloTermicoCliente;
import com.angel.erosionflow.temperatura.TemperaturaMundo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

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
 *
 * <p>Fix v0.2.2: cada entrada usa el τ real del bloque que representa — los
 * bloques parciales ({@code MetalParcialBlock}, 1..80 pepitas) tienen
 * {@code τ = tauTicks(material, pepitas × 16 mB)}, mucho menor que un bloque
 * completo — y se reemplaza en cada sincronización. Antes todos los sólidos
 * predecían con el τ de un bloque de 81 pepitas: los parciales pequeños se
 * quedaban "calientes" en el cliente y al llegar cada HeatSync (1 s) el color
 * saltaba de golpe (anillos blanco→gris).</p>
 */
public final class ClientCalorCache {
    public static final class Entrada {
        public double objetivo;
        public double mostrada;
        public final ModeloTermicoCliente modelo = new ModeloTermicoCliente();
        public boolean pendiente = true;

        Entrada(double temp, double tauFallback) {
            this.objetivo = temp;
            this.mostrada = temp;
            // τ exacto del bloque (masa real del parcial/bloque): no se estima,
            // se reemplaza en cada sincronización. Así un parcial de 1 pepita
            // (τ≈51 ticks) no arrastra el τ del bloque completo que tenía el
            // líquido espejado en la costura y no da un salto al primer HeatSync.
            this.modelo.solicitar(temp, tauFallback, false);
        }
    }

    private static final Map<Long, Entrada> TEMPS = new HashMap<>();

    private ClientCalorCache() {}

    public static double temperatura(BlockPos pos) {
        Entrada e = TEMPS.get(pos.asLong());
        return e == null ? ModeloTemperatura.AMBIENTE_C : e.mostrada;
    }

    /**
     * τ de respaldo para la posición según el bloque real en el cliente:
     * parcial = masa de sus pepitas; bloque metálico = su masa; si no se puede
     * consultar, el τ de bloque completo de siempre.
     */
    public static double tauFallback(BlockPos pos) {
        try {
            ClientLevel level = Minecraft.getInstance().level;
            if (level != null && pos != null && level.isLoaded(pos)) {
                BlockState st = level.getBlockState(pos);
                double vel = EFConfig.velocidadTermica();
                if (st.getBlock() instanceof MetalParcialBlock parcial) {
                    Material m = Materiales.tablaActiva().porId(parcial.materialId()).orElse(null);
                    int p = st.hasProperty(MetalParcialBlock.PEPITAS)
                            ? st.getValue(MetalParcialBlock.PEPITAS) : 1;
                    return Math.max(ModeloTermicoCliente.TAU_MIN,
                            ModeloTemperatura.tauTicks(m, MetalPepitas.mb(p), vel));
                }
                String id = TemperaturaMundo.idBloque(st);
                Material m = Materiales.asociacionDe(id)
                        .map(AsociacionMaterial::materialId)
                        .flatMap(mid -> Materiales.tablaActiva().porId(mid))
                        .orElse(null);
                if (m != null && m.esMetalElaborado()) {
                    return Math.max(ModeloTermicoCliente.TAU_MIN,
                            ModeloTemperatura.tauTicks(m, TemperaturaMundo.masaDe(st), vel));
                }
            }
        } catch (RuntimeException | LinkageError ignorado) {
            // sin nivel/registro (pruebas o arranque): usar respaldo
        }
        return ModeloTermicoCliente.tauSolidoPorDefecto();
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
            e = new Entrada(temp, fallbackTau);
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
            double tau = tauFallback(pos);
            Entrada e = TEMPS.get(key);
            if (e == null) {
                TEMPS.put(key, new Entrada(temp, tau));
            } else {
                e.objetivo = temp;
                e.pendiente = true;
                e.modelo.solicitar(temp, tau, false);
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
                double tau = tauFallback(BlockPos.of(e.getKey()));
                e.getValue().objetivo = v;
                e.getValue().pendiente = true;
                e.getValue().modelo.solicitar(v, tau, false);
            }
        }
        for (Map.Entry<Long, Double> n : nuevas.entrySet()) {
            double v = n.getValue() == null ? 0.0 : n.getValue();
            if (v <= ModeloTemperatura.AMBIENTE_C + 0.5) continue;
            TEMPS.computeIfAbsent(n.getKey(),
                    k -> new Entrada(v, tauFallback(BlockPos.of(k))));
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
