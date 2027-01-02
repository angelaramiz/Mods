package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.blocks.MoltenMetalBlock;
import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Registro disperso de bloques de metal fundido activos (H3-F7). Solo se
 * tickean los bloques de fluido fundido colocados (lista activa, no todo el
 * mundo); al solidificar o enfriarse salen del registro.
 */
public final class FundidosActivos {
    private FundidosActivos() {}

    private static final class Dato {
        final String materialId;
        double tempC;
        long tick;
        Dato(String materialId, double tempC, long tick) {
            this.materialId = materialId;
            this.tempC = tempC;
            this.tick = tick;
        }
    }

    private static final Map<ServerLevel, Map<BlockPos, Dato>> ACTIVOS =
            Collections.synchronizedMap(new WeakHashMap<>());

    public static void registrar(ServerLevel sl, BlockPos pos, String materialId) {
        Material mat = Materiales.tablaActiva().porId(materialId).orElse(null);
        if (mat == null || !mat.esMetalElaborado()) return;
        Map<BlockPos, Dato> mapa = ACTIVOS.computeIfAbsent(sl, k -> new HashMap<>());
        BlockPos clave = pos.immutable();
        Dato existente = mapa.get(clave);
        if (existente != null && materialId.equals(existente.materialId)) {
            // Ya registrado: una actualización de estado/vecino no reinicia su temperatura.
            return;
        }
        double t0 = MetalFundido.temperaturaInicial(mat);
        // Nace ya a temperatura inicial en el mismo tick (nunca 20 °C).
        mapa.put(clave, new Dato(materialId, t0, sl.getGameTime()));
        FuegoMetal.ignitar(sl, pos);
        // Sincroniza de inmediato para que el cliente/Jade no vean un instante frío.
        if (!sl.players().isEmpty()) {
            SincronizacionCalor.enviar(sl, sl.getGameTime());
        }
    }

    /** Fija la temperatura de un bloque fundido activo (comando/mezcla); lo registra si falta. */
    public static double fijarTemperatura(ServerLevel sl, BlockPos pos, double tempC) {
        double t = Double.isFinite(tempC) ? Math.max(ModeloTemperatura.AMBIENTE_C, tempC)
                : ModeloTemperatura.AMBIENTE_C;
        Map<BlockPos, Dato> mapa = ACTIVOS.computeIfAbsent(sl, k -> new HashMap<>());
        Dato d = mapa.get(pos);
        if (d == null) {
            if (sl.getBlockState(pos).getBlock() instanceof MoltenMetalBlock m) {
                Material mat = Materiales.tablaActiva().porId(m.materialId()).orElse(null);
                if (mat != null) {
                    mapa.put(pos.immutable(), new Dato(m.materialId(), t, sl.getGameTime()));
                    if (!sl.players().isEmpty()) SincronizacionCalor.enviar(sl, sl.getGameTime());
                }
            }
        } else {
            d.tempC = t;
            d.tick = sl.getGameTime();
            if (!sl.players().isEmpty()) SincronizacionCalor.enviar(sl, sl.getGameTime());
        }
        return t;
    }

    public static void quitar(ServerLevel sl, BlockPos pos) {
        Map<BlockPos, Dato> mapa = ACTIVOS.get(sl);
        if (mapa != null) {
            mapa.remove(pos);
            if (mapa.isEmpty()) ACTIVOS.remove(sl);
        }
    }

    public static int activos(ServerLevel sl) {
        Map<BlockPos, Dato> m = ACTIVOS.get(sl);
        return m == null ? 0 : m.size();
    }

    /** Temperaturas actuales de los bloques de metal fundido activos (copia para sincronizar/Jade). */
    public static Map<BlockPos, Double> temperaturas(ServerLevel sl) {
        Map<BlockPos, Dato> m = ACTIVOS.get(sl);
        if (m == null || m.isEmpty()) return Map.of();
        Map<BlockPos, Double> out = new HashMap<>();
        for (Map.Entry<BlockPos, Dato> e : m.entrySet()) out.put(e.getKey(), e.getValue().tempC);
        return out;
    }

    public static double temperatura(ServerLevel sl, BlockPos pos) {
        Map<BlockPos, Dato> m = ACTIVOS.get(sl);
        if (m == null) return ModeloTemperatura.AMBIENTE_C;
        Dato d = m.get(pos);
        return d == null ? ModeloTemperatura.AMBIENTE_C : d.tempC;
    }

    public static void tick(ServerLevel sl, long ahora) {
        Map<BlockPos, Dato> mapa = ACTIVOS.get(sl);
        if (mapa == null || mapa.isEmpty()) return;
        double vel = EFConfig.velocidadTermica();
        MetalFundido.Parametros params = MetalFundido.activos();
        // Copia de entradas: al solidificar/quitar un bloque, onRemove modifica el mapa.
        var copia = new java.util.ArrayList<>(mapa.entrySet());
        // Dos pasadas: primero el flujo no-fuente (suelta pepitas sin avisar al
        // vecino para que la fuente aún líquida no lo rellene) y después las
        // fuentes (bloque sólido). Así el derrame no pierde metal al solidificar.
        for (int pasada = 0; pasada < 2; pasada++) {
            boolean procesarFuentes = pasada == 1;
            for (Map.Entry<BlockPos, Dato> e : copia) {
                BlockPos pos = e.getKey();
                Dato d = e.getValue();
                if (mapa.get(pos) != d) continue; // ya procesado/quitado en la otra pasada
                if (!sl.isLoaded(pos)) continue;
                BlockState st = sl.getBlockState(pos);
                if (!(st.getBlock() instanceof MoltenMetalBlock)) {
                    mapa.remove(pos);
                    continue;
                }
                Material mat = Materiales.tablaActiva().porId(d.materialId).orElse(null);
                if (mat == null) {
                    mapa.remove(pos);
                    continue;
                }
                boolean fuente = !st.hasProperty(LiquidBlock.LEVEL) || st.getValue(LiquidBlock.LEVEL) == 0;
                if (fuente != procesarFuentes) continue; // cada pasada atiende su tipo
                long dt = Math.max(0L, ahora - d.tick);
                if (dt > 0) {
                    d.tempC = MetalFundido.enfriar(d.tempC, mat, (int) Math.min(Integer.MAX_VALUE, dt), vel, params);
                    d.tick = ahora;
                }
                if (MetalFundido.solidificado(d.tempC, mat)) {
                    double tempSolido = d.tempC;
                    mapa.remove(pos);
                    if (fuente) {
                        // H3-F13 adenda H3-F15: al solidificar la fuente, el flujo
                        // conectado deja de estar alimentado; se endurece de una vez
                        // y suelta sus pepitas con el nivel que tenía (sin perderse
                        // al drenarse por niveles ni crear metal de más).
                        solidificarFlujoConectado(sl, mapa, pos, d.materialId);
                        ResourceLocation key = new ResourceLocation(MetalFundido.idBloqueAlSolidificar(d.materialId));
                        Block solido = ForgeRegistries.BLOCKS.getValue(key);
                        if (solido != null) {
                            sl.setBlockAndUpdate(pos, solido.defaultBlockState());
                            // H3-F14: el sólido arranca con la temperatura del fundido (sin salto de brillo).
                            if (tempSolido > ModeloTemperatura.AMBIENTE_C + 0.5) {
                                MapaCalor.get(sl).setTemperatura(pos, tempSolido, ahora,
                                        d.materialId, TemperaturaMundo.masaDe(sl.getBlockState(pos)));
                            }
                        } else sl.removeBlock(pos, false);
                    } else {
                        // H3-F13 adenda H3-F15: el flujo no-fuente no desaparece;
                        // al quitar la celda, MoltenMetalBlock.onRemove suelta
                        // pepitas equivalentes a su nivel (1–8 pepitas).
                        // Sin aviso a vecinos (UPDATE_CLIENTS): la fuente se
                        // solidifica enseguida en esta misma pasada y no rellena.
                        sl.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                                Block.UPDATE_CLIENTS);
                    }
                } else if (ahora % 20L == 0L) {
                    FuegoMetal.ignitar(sl, pos);
                }
            }
        }
        if (mapa.isEmpty()) ACTIVOS.remove(sl);
    }

    /**
     * Recorre el flujo no-fuente conectado a una fuente que va a solidificar y
     * lo endurece en el sitio (sin aviso a vecinos) para que suelte sus pepitas
     * según el nivel de llenado que tiene en ese momento. El propio
     * {@code onRemove} de {@link MoltenMetalBlock} crea las pepitas.
     */
    private static void solidificarFlujoConectado(ServerLevel sl, Map<BlockPos, Dato> mapa,
                                                  BlockPos origen, String materialId) {
        java.util.ArrayDeque<BlockPos> cola = new java.util.ArrayDeque<>();
        java.util.Set<BlockPos> vistos = new java.util.HashSet<>();
        cola.add(origen.immutable());
        vistos.add(origen.immutable());
        while (!cola.isEmpty()) {
            BlockPos p = cola.poll();
            for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
                BlockPos q = p.relative(dir);
                if (!vistos.add(q)) continue;
                Dato dq = mapa.get(q);
                if (dq == null || !materialId.equals(dq.materialId)) continue;
                if (!sl.isLoaded(q)) continue;
                BlockState sq = sl.getBlockState(q);
                if (!(sq.getBlock() instanceof MoltenMetalBlock)) continue;
                boolean fuenteQ = !sq.hasProperty(LiquidBlock.LEVEL)
                        || sq.getValue(LiquidBlock.LEVEL) == 0;
                if (fuenteQ) {
                    // Otra fuente conectada: se atraviesa para llegar a su flujo,
                    // pero no se endurece aquí (la procesa su propia pasada).
                    cola.add(q.immutable());
                    continue;
                }
                // Celda de flujo: al quitarla sin aviso a vecinos, onRemove suelta
                // las pepitas equivalentes a su nivel de llenado actual.
                mapa.remove(q);
                sl.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                        Block.UPDATE_CLIENTS);
            }
        }
    }
}
