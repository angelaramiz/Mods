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
        // Copia de entradas: al solidificar/quitar un bloque, onRemove modifica el mapa
        for (Map.Entry<BlockPos, Dato> e : new java.util.ArrayList<>(mapa.entrySet())) {
            BlockPos pos = e.getKey();
            Dato d = e.getValue();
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
            long dt = Math.max(0L, ahora - d.tick);
            if (dt > 0) {
                d.tempC = MetalFundido.enfriar(d.tempC, mat, (int) Math.min(Integer.MAX_VALUE, dt), vel, params);
                d.tick = ahora;
            }
            if (MetalFundido.solidificado(d.tempC, mat)) {
                boolean fuente = !st.hasProperty(LiquidBlock.LEVEL) || st.getValue(LiquidBlock.LEVEL) == 0;
                double tempSolido = d.tempC;
                mapa.remove(pos);
                if (fuente) {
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
                    sl.removeBlock(pos, false);
                }
            } else if (ahora % 20L == 0L) {
                FuegoMetal.ignitar(sl, pos);
            }
        }
        if (mapa.isEmpty()) ACTIVOS.remove(sl);
    }
}
