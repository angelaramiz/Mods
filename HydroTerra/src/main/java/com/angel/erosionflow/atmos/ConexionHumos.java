package com.angel.erosionflow.atmos;

import com.angel.erosionflow.blocks.ChimeneaBlock;
import com.angel.erosionflow.blocks.FiltroBlock;
import com.angel.erosionflow.blocks.FiltroBlockEntity;
import com.angel.erosionflow.config.EFConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Conexión en caché de un emisor con su pila de chimenea/filtros (H6-F3).
 * La conexión se recalcula solo cuando cambian los bloques (versión por
 * dimensión que invalidan los eventos de bloque), nunca cada tick.
 */
public final class ConexionHumos {
    private ConexionHumos() {}

    /** Conexión de un emisor: boca de salida, altura de chimenea, filtros en el camino y obstrucción. */
    public record Conexion(BlockPos boca, int altura, float factorVariante,
                           boolean obstruida, List<BlockPos> filtros, boolean tienePaso) {
        public static final Conexion NINGUNA = new Conexion(BlockPos.ZERO, 0, 1f, false, List.of(), false);
    }

    public record InfoPila(int altura, int filtros, boolean obstruida) {}

    private static final class Entrada {
        final long version;
        final Conexion conexion;
        Entrada(long version, Conexion conexion) {
            this.version = version;
            this.conexion = conexion;
        }
    }

    private static final class NivelCache {
        long version;
        final Map<BlockPos, Entrada> porEmisor = new HashMap<>();
    }

    private static final Map<ServerLevel, NivelCache> CACHE =
            Collections.synchronizedMap(new WeakHashMap<>());

    private static NivelCache cache(ServerLevel level) {
        synchronized (CACHE) {
            return CACHE.computeIfAbsent(level, k -> new NivelCache());
        }
    }

    /** Se llama cuando cambia un bloque: las conexiones se recalculan al consultarse. */
    public static void invalidar(ServerLevel level) {
        if (level == null) return;
        cache(level).version++;
    }

    public static void limpiarChunk(ServerLevel level, ChunkPos chunk) {
        if (level == null || chunk == null) return;
        NivelCache c = CACHE.get(level);
        if (c == null) return;
        c.porEmisor.keySet().removeIf(p -> (p.getX() >> 4) == chunk.x && (p.getZ() >> 4) == chunk.z);
    }

    public static void limpiarNivel(ServerLevel level) {
        CACHE.remove(level);
    }

    public static int alturaMaxima() {
        try {
            return Math.max(1, EFConfig.CHIMENEA_ALTURA_MAX.get());
        } catch (RuntimeException | LinkageError sinConfig) {
            return Humos.ALTURA_MAX_DEFECTO;
        }
    }

    private static boolean esPaso(BlockState state) {
        return state.getBlock() instanceof ChimeneaBlock || state.getBlock() instanceof FiltroBlock;
    }

    /** Conexión cacheada de un emisor. */
    public static Conexion buscar(ServerLevel level, BlockPos emisor) {
        NivelCache nc = cache(level);
        long ver = nc.version;
        Entrada e = nc.porEmisor.get(emisor);
        if (e != null && e.version == ver) return e.conexion;
        Conexion c = calcular(level, emisor);
        nc.porEmisor.put(emisor.immutable(), new Entrada(ver, c));
        return c;
    }

    private static Conexion calcular(ServerLevel level, BlockPos emisor) {
        BlockPos base = null;
        if (esPaso(level.getBlockState(emisor.above()))) {
            base = emisor.above();
        } else {
            for (Direction d : new Direction[]{Direction.NORTH, Direction.SOUTH,
                    Direction.EAST, Direction.WEST}) {
                BlockPos n = emisor.relative(d);
                if (esPaso(level.getBlockState(n))) {
                    base = n;
                    break;
                }
            }
        }
        if (base == null) {
            BlockPos boca = emisor.above();
            BlockState st = level.getBlockState(boca);
            boolean obstruida = !(st.isAir() || st.canBeReplaced()) || !level.getFluidState(boca).isEmpty();
            return new Conexion(boca, 0, 1f, obstruida, List.of(), false);
        }
        int maxAltura = alturaMaxima();
        int altura = 0;
        float factor = 1f;
        List<BlockPos> filtros = new ArrayList<>();
        BlockPos cursor = base;
        int pasos = 0;
        while (pasos < maxAltura * 2 + 8 && cursor.getY() < level.getMaxBuildHeight()) {
            BlockState st = level.getBlockState(cursor);
            if (st.getBlock() instanceof FiltroBlock) {
                filtros.add(cursor.immutable());
                cursor = cursor.above();
                pasos++;
                continue;
            }
            if (st.getBlock() instanceof ChimeneaBlock ch) {
                if (altura >= maxAltura) {
                    // Una chimenea más allá de la altura máxima obstruye la salida.
                    return new Conexion(cursor, altura, factor, true, filtros, true);
                }
                altura++;
                factor = Math.max(factor, ch.era().factorDispersion);
                cursor = cursor.above();
                pasos++;
                continue;
            }
            break;
        }
        BlockState tope = level.getBlockState(cursor);
        boolean obstruida = !(tope.isAir() || tope.canBeReplaced()) || !level.getFluidState(cursor).isEmpty();
        return new Conexion(cursor.immutable(), altura, factor, obstruida, List.copyOf(filtros), true);
    }

    /** Pasa la tasa por los filtros de la conexión (de abajo hacia arriba). */
    public static Emisiones.Tasa aplicarFiltros(ServerLevel level, Conexion conexion, Emisiones.Tasa tasa) {
        if (conexion == null || conexion.obstruida() || tasa == null || tasa.vacia()) return tasa;
        Emisiones.Tasa actual = tasa;
        for (BlockPos p : conexion.filtros()) {
            if (level.getBlockEntity(p) instanceof FiltroBlockEntity be) {
                actual = be.capturar(actual);
                if (actual.vacia()) break;
            }
        }
        return actual;
    }

    /** Reparte la tasa según la conexión y el viento actual de la dimensión. */
    public static List<Humos.Reparto> repartir(ServerLevel level, Conexion conexion, Emisiones.Tasa tasa) {
        if (tasa == null || tasa.vacia()) return List.of();
        if (conexion == null || !conexion.tienePaso()) {
            return List.of(new Humos.Reparto(0, 0, tasa));
        }
        float angulo = Viento.de(level).anguloRad();
        return Humos.repartir(tasa, conexion.altura(), conexion.factorVariante(),
                angulo, alturaMaxima(), conexion.obstruida());
    }

    /** Altura, filtros y obstrucción de la pila que contiene {@code pos} (Jade/cliente). */
    public static InfoPila infoPila(BlockGetter level, BlockPos pos) {
        if (level == null || pos == null) return new InfoPila(0, 0, false);
        BlockPos base = pos;
        int guarda = 0;
        while (esPaso(level.getBlockState(base.below())) && guarda++ < 128) base = base.below();
        int altura = 0;
        int filtros = 0;
        BlockPos cursor = base;
        guarda = 0;
        while (esPaso(level.getBlockState(cursor)) && guarda++ < 128) {
            if (level.getBlockState(cursor).getBlock() instanceof ChimeneaBlock) altura++;
            else filtros++;
            cursor = cursor.above();
        }
        BlockState tope = level.getBlockState(cursor);
        boolean obstruida = !(tope.isAir() || tope.canBeReplaced());
        return new InfoPila(altura, filtros, obstruida);
    }
}
