package com.angel.erosionflow.cobre;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.config.EFConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Puente entre {@link ApiVetas} y el mundo real (H18-F4, H1-F6): genera las
 * vetas una sola vez al cargar un chunk NUEVO ({@code ChunkEvent.Load.isNewChunk}),
 * nunca en chunks ya generados ni al extraer mineral. El chunk del punto de
 * aparición recibe una veta de cobre garantizada cerca del spawn. La
 * colocación se difiere al tick siguiente (cola ligera, 2 chunks/tick) para no
 * mutar ni consultar chunks durante su carga. La escritura concreta vive en
 * {@link ColocadorVetas}/{@link ColocadorMinecraft}.
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VetasMundo {
    private VetasMundo() {}

    private static final Map<ServerLevel, Deque<long[]>> PENDIENTES =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final ColocadorVetas COLOCADOR = ColocadorMinecraft.INSTANCIA;
    /** Reintentos si el chunk aún no está promocionado a FULL al procesar la cola. */
    private static final int MAX_REINTENTOS_COLA = 8;

    // Métricas de diagnóstico para la medición real por chunk (no datos de mundo).
    private static volatile long nanosGeneracion;
    private static volatile int chunksProcesados;
    private static volatile int chunksConVeta;
    private static volatile int vetasColocadas;

    @SubscribeEvent
    public static void alCargarChunk(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!(event.getChunk() instanceof LevelChunk lc)) return;
        if (!EFConfig.vetasActivas()) return;
        if (!GeneracionVetas.debeGenerar(event.isNewChunk())) return;
        PENDIENTES.computeIfAbsent(sl, k -> new ArrayDeque<>())
                .add(new long[]{lc.getPos().x, lc.getPos().z, 0});
    }

    @SubscribeEvent
    public static void alTickNivel(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel sl)) return;
        if (!EFConfig.vetasActivas()) {
            PENDIENTES.remove(sl);
            return;
        }
        procesarPendientes(sl, 2);
    }

    /** Procesa hasta {@code max} chunks de la cola diferida. Devuelve cuántos procesó. */
    public static int procesarPendientes(ServerLevel sl, int max) {
        Deque<long[]> cola = PENDIENTES.get(sl);
        if (cola == null) return 0;
        int hechos = 0;
        while (hechos < max) {
            long[] par;
            synchronized (cola) {
                par = cola.poll();
            }
            if (par == null) break;
            int cx = (int) par[0];
            int cz = (int) par[1];
            if (!generarEnChunk(sl, cx, cz)) {
                int intentos = par.length > 2 ? (int) par[2] : 0;
                if (intentos < MAX_REINTENTOS_COLA) {
                    synchronized (cola) {
                        cola.addLast(new long[]{cx, cz, intentos + 1});
                    }
                }
            }
            hechos++;
        }
        if (cola.isEmpty()) PENDIENTES.remove(sl);
        return hechos;
    }

    /** Vacía toda la cola diferida del nivel (diagnóstico/medición). Devuelve cuántos procesó. */
    public static int procesarTodosPendientes(ServerLevel sl) {
        int total = 0;
        while (true) {
            int n = procesarPendientes(sl, 64);
            total += n;
            if (n == 0) break;
        }
        return total;
    }

    public static boolean generarEnChunk(ServerLevel sl, int cx, int cz) {
        LevelChunk lc = sl.getChunkSource().getChunkNow(cx, cz);
        if (lc == null) return false;
        long t0 = System.nanoTime();
        BlockPos spawn = sl.getSharedSpawnPos();
        boolean garantizada = (spawn.getX() >> 4) == cx && (spawn.getZ() >> 4) == cz;
        int centroX = cx * 16 + 8;
        int centroZ = cz * 16 + 8;
        int sup = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, centroX, centroZ) - 1;
        int minY = sl.getMinBuildHeight();
        if (sup < minY + 3) sup = minY + 4;
        GeneracionVetas.Contexto ctx = new GeneracionVetas.Contexto(
                cx, cz, sl.getSeed(), sup, garantizada, minY,
                garantizada ? spawn.getX() : centroX,
                garantizada ? spawn.getZ() : centroZ);
        List<GeneracionVetas.Veta> vetas = ApiVetas.generar(ctx);
        boolean indicadores = EFConfig.indicadoresSuperficie();
        int puestas = 0;
        for (GeneracionVetas.Veta veta : vetas) {
            if (COLOCADOR.colocar(sl, veta, indicadores)) puestas++;
        }
        long dt = System.nanoTime() - t0;
        nanosGeneracion += dt;
        chunksProcesados++;
        if (puestas > 0) {
            chunksConVeta++;
            vetasColocadas += puestas;
        }
        return puestas > 0;
    }

    // ---- Diagnóstico ----

    public static void reiniciarMetricas() {
        nanosGeneracion = 0;
        chunksProcesados = 0;
        chunksConVeta = 0;
        vetasColocadas = 0;
    }

    public static long nanosGeneracion() { return nanosGeneracion; }
    public static int chunksProcesados() { return chunksProcesados; }
    public static int chunksConVeta() { return chunksConVeta; }
    public static int vetasColocadas() { return vetasColocadas; }
    public static int pendientes(ServerLevel sl) {
        Deque<long[]> q = PENDIENTES.get(sl);
        return q == null ? 0 : q.size();
    }
}
