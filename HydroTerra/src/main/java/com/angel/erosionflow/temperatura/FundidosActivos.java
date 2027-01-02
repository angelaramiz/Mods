package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.blocks.MoltenMetalBlock;
import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Registro disperso de bloques de metal fundido activos (H3-F7/F13). Solo se
 * tickean los bloques de fluido fundido colocados (lista activa, no todo el
 * mundo); al solidificar o enfriarse salen del registro.
 *
 * <p>H3-F13 adenda H3-F15 (fix ronda 1): cada fuente lleva la cuenta exacta de
 * sus pepitas (81 = 1,296 mB). Cada celda de flujo que Forge crea cobra su
 * coste (1–8 pepitas según nivel de llenado) de la(s) fuente(s) conectada(s);
 * si no hay masa suficiente el flujo no se crea. Al retirarse o solidificar,
 * cada celda devuelve exactamente sus pepitas asignadas y la fuente entrega
 * bloque sólido solo si conserva las 81; si le quedan 1–80 suelta esas
 * pepitas. Así el total recuperado es siempre igual a la masa original.</p>
 */
public final class FundidosActivos {
    private FundidosActivos() {}

    private static final class Dato {
        final String materialId;
        double tempC;
        long tick;
        final boolean fuente;
        int pepitasRestantes;
        int pepitasAsignadas;

        Dato(String materialId, double tempC, long tick, boolean fuente,
             int pepitasRestantes, int pepitasAsignadas) {
            this.materialId = materialId;
            this.tempC = tempC;
            this.tick = tick;
            this.fuente = fuente;
            this.pepitasRestantes = pepitasRestantes;
            this.pepitasAsignadas = pepitasAsignadas;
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
        if (existente != null) mapa.remove(clave);

        BlockState st = sl.getBlockState(pos);
        boolean fuente = !st.hasProperty(LiquidBlock.LEVEL) || st.getValue(LiquidBlock.LEVEL) == 0;
        double t0 = MetalFundido.temperaturaInicial(mat);
        Dato nuevo;
        if (fuente) {
            // Nace con la masa completa de 1 bloque (81 pepitas = 1,296 mB).
            nuevo = new Dato(materialId, t0, sl.getGameTime(), true,
                    MasaFundido.PEPITAS_POR_BLOQUE, 0);
        } else {
            int nivel = st.hasProperty(LiquidBlock.LEVEL) ? st.getValue(LiquidBlock.LEVEL) : 0;
            int coste = MasaFundido.costeFlujo(nivel);
            List<Dato> fuentes = new ArrayList<>();
            boolean hayFlujoConectado = false;
            Set<BlockPos> vistos = new HashSet<>();
            ArrayDeque<BlockPos> cola = new ArrayDeque<>();
            for (Direction dir : Direction.values()) {
                BlockPos q = pos.relative(dir);
                if (!vistos.add(q)) continue;
                Dato dq = mapa.get(q);
                if (dq != null && materialId.equals(dq.materialId)) cola.add(q);
            }
            while (!cola.isEmpty()) {
                BlockPos p = cola.poll();
                Dato dp = mapa.get(p);
                if (dp == null || !materialId.equals(dp.materialId)) continue;
                if (dp.fuente) fuentes.add(dp);
                else hayFlujoConectado = true;
                for (Direction dir : Direction.values()) {
                    BlockPos q = p.relative(dir);
                    if (!vistos.add(q)) continue;
                    Dato dq = mapa.get(q);
                    if (dq != null && materialId.equals(dq.materialId)) cola.add(q);
                }
            }
            if (!fuentes.isEmpty()) {
                int[] restantes = new int[fuentes.size()];
                for (int i = 0; i < fuentes.size(); i++) restantes[i] = fuentes.get(i).pepitasRestantes;
                int[] despues = MasaFundido.cobrar(restantes, coste);
                if (despues == null) {
                    // Fuentes conectadas agotadas: el flujo no puede crear masa.
                    sl.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    return;
                }
                for (int i = 0; i < fuentes.size(); i++) {
                    fuentes.get(i).pepitasRestantes = despues[i];
                }
                nuevo = new Dato(materialId, t0, sl.getGameTime(), false, 0, coste);
            } else if (hayFlujoConectado) {
                // Flujo colgando de otro flujo sin fuente: tampoco puede crear masa.
                sl.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                return;
            } else {
                // Celda aislada colocada por comando/creativo sin fuente conectada:
                // se le asigna su coste para que el comportamiento de niveles 1–8 se conserve.
                nuevo = new Dato(materialId, t0, sl.getGameTime(), false, 0, coste);
            }
        }
        mapa.put(clave, nuevo);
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
                registrar(sl, pos, m.materialId());
                d = mapa.get(pos);
            }
        }
        if (d != null) {
            d.tempC = t;
            d.tick = sl.getGameTime();
            if (!sl.players().isEmpty()) SincronizacionCalor.enviar(sl, sl.getGameTime());
        }
        return t;
    }

    /**
     * Quita la celda del registro y devuelve las pepitas que debe soltar:
     * para una fuente sus pepitas restantes (1–81); para una celda de flujo
     * las pepitas que tenía asignadas. 0 si no estaba registrada.
     */
    public static int retirar(ServerLevel sl, BlockPos pos) {
        Map<BlockPos, Dato> mapa = ACTIVOS.get(sl);
        if (mapa == null) return 0;
        Dato d = mapa.remove(pos);
        if (mapa.isEmpty()) ACTIVOS.remove(sl);
        if (d == null) return 0;
        return d.fuente ? Math.max(0, d.pepitasRestantes) : Math.max(0, d.pepitasAsignadas);
    }

    /** Quita del registro sin soltar nada (compatibilidad; usar {@link #retirar} para conservar masa). */
    public static void quitar(ServerLevel sl, BlockPos pos) {
        retirar(sl, pos);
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
        var copia = new ArrayList<>(mapa.entrySet());
        // Dos pasadas: primero el flujo no-fuente y después las fuentes.
        for (int pasada = 0; pasada < 2; pasada++) {
            boolean procesarFuentes = pasada == 1;
            for (Map.Entry<BlockPos, Dato> e : copia) {
                BlockPos pos = e.getKey();
                Dato d = e.getValue();
                if (mapa.get(pos) != d) continue;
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
                if (fuente != procesarFuentes) continue;
                long dt = Math.max(0L, ahora - d.tick);
                if (dt > 0) {
                    d.tempC = MetalFundido.enfriar(d.tempC, mat, (int) Math.min(Integer.MAX_VALUE, dt), vel, params);
                    d.tick = ahora;
                }
                if (MetalFundido.solidificado(d.tempC, mat)) {
                    double tempSolido = d.tempC;
                    if (fuente) {
                        int restantes = d.pepitasRestantes;
                        mapa.remove(pos);
                        // Endurece el flujo conectado: cada celda devuelve lo que cobró.
                        solidificarFlujoConectado(sl, mapa, pos, d.materialId);
                        if (restantes >= MasaFundido.PEPITAS_POR_BLOQUE) {
                            ResourceLocation key = new ResourceLocation(
                                    MetalFundido.idBloqueAlSolidificar(d.materialId));
                            Block solido = ForgeRegistries.BLOCKS.getValue(key);
                            if (solido != null) {
                                sl.setBlockAndUpdate(pos, solido.defaultBlockState());
                                // H3-F14: el sólido arranca con la temperatura del fundido.
                                if (tempSolido > ModeloTemperatura.AMBIENTE_C + 0.5) {
                                    MapaCalor.get(sl).setTemperatura(pos, tempSolido, ahora,
                                            d.materialId, TemperaturaMundo.masaDe(sl.getBlockState(pos)));
                                }
                            } else sl.removeBlock(pos, false);
                        } else {
                            // La fuente cedió masa al flujo (1–80 pepitas restantes):
                            // no da un bloque completo; suelta exactamente lo que queda.
                            int sueltas = MasaFundido.pepitasFuenteAlSolidificar(restantes);
                            if (sueltas > 0) {
                                FundicionMetal.soltarPepitas(sl, pos, d.materialId, sueltas);
                            }
                            sl.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                        }
                    } else {
                        // Flujo: onRemove devuelve las pepitas asignadas y quita el dato.
                        sl.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                } else if (ahora % 20L == 0L) {
                    FuegoMetal.ignitar(sl, pos);
                }
            }
        }
        if (mapa.isEmpty()) ACTIVOS.remove(sl);
    }

    /**
     * Recorre el componente de flujo conectado a una fuente que va a solidificar
     * y lo endurece en el sitio; cada celda de flujo llama a onRemove y devuelve
     * sus pepitas asignadas, sin drenarse perdiendo masa.
     */
    private static void solidificarFlujoConectado(ServerLevel sl, Map<BlockPos, Dato> mapa,
                                                  BlockPos origen, String materialId) {
        ArrayDeque<BlockPos> cola = new ArrayDeque<>();
        Set<BlockPos> vistos = new HashSet<>();
        cola.add(origen.immutable());
        vistos.add(origen.immutable());
        while (!cola.isEmpty()) {
            BlockPos p = cola.poll();
            for (Direction dir : Direction.values()) {
                BlockPos q = p.relative(dir);
                if (!vistos.add(q)) continue;
                Dato dq = mapa.get(q);
                if (dq == null || !materialId.equals(dq.materialId)) continue;
                if (!sl.isLoaded(q)) continue;
                BlockState sq = sl.getBlockState(q);
                if (!(sq.getBlock() instanceof MoltenMetalBlock)) continue;
                // Atraviesa fuentes y flujo para cubrir todo el componente.
                cola.add(q.immutable());
                if (!dq.fuente) {
                    // onRemove retira del mapa y suelta dq.pepitasAsignadas.
                    sl.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }
}
