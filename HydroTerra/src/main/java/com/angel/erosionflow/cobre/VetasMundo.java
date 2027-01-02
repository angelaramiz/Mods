package com.angel.erosionflow.cobre;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.OreMineralBlock;
import com.angel.erosionflow.config.EFConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Puente entre {@link ApiVetas} y el mundo real (H18-F4, H1-F6 ronda 1):
 * genera las vetas una sola vez al cargar un chunk NUEVO
 * ({@code ChunkEvent.Load.isNewChunk}), nunca en chunks ya generados ni al
 * extraer mineral. En el mismo procesado barre las menas vanilla del chunk
 * nuevo (features y vetas por ruido de 1.18) si {@code eliminarMenasVanilla}.
 * La colocación se difiere al tick siguiente (cola ligera, 2 chunks/tick) para
 * no mutar ni consultar chunks durante su carga. La cola distingue "chunk aún
 * no disponible" (reintenta con límite) de "sin veta" (hecho, no reintenta).
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VetasMundo {
    private VetasMundo() {}

    /** Resultado de procesar un chunk en la cola diferida. */
    public enum EstadoChunk {
        /** El chunk aún no existe o no está FULL: reintentar más tarde. */
        NO_DISPONIBLE,
        /** Chunk procesado y sin ninguna veta completa: hecho, no reintentar. */
        SIN_VETA,
        /** Chunk procesado con al menos una veta completa colocada. */
        CON_VETA,
        /** Barrido incremental de menas vanilla en curso (no es reintento de cola). */
        EN_PROGRESO
    }

    private static final Map<ServerLevel, Deque<long[]>> PENDIENTES =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ServerLevel, Set<Long>> ENCOLADOS =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ServerLevel, Map<Long, TareaScrub>> LIMPIANDO =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ServerLevel, Set<Long>> DIFERIDOS =
            Collections.synchronizedMap(new WeakHashMap<>());
    /** Presupuesto de barrido vanilla por tick (ns) en modo normal y en medición. */
    private static final long PRESUPUESTO_SCRUB_NS = 10_000_000L;
    private static final long PRESUPUESTO_SCRUB_SUAVE_NS = 1_500_000L;
    private static final int MAX_CHUNKS_COLA_POR_TICK = 1;
    /** Filtro de medición: solo estos chunks entran a la cola mientras está activo. */
    private static volatile Set<Long> FILTRO = null;
    private static volatile boolean RITMO_SUAVE = false;

    private static final class TareaScrub {
        final int cx, cz;
        int[] secciones;
        int secPos, bloquePos, quitadas;
        TareaScrub(int cx, int cz, int[] secciones) {
            this.cx = cx; this.cz = cz; this.secciones = secciones;
        }
    }
    private static final ColocadorVetas COLOCADOR = ColocadorMinecraft.INSTANCIA;
    /** Límite de reintentos solo cuando el chunk aún no está FULL/disponible. */
    public static final int MAX_REINTENTOS_COLA = 1200;

    // Métricas de diagnóstico para la medición real (no datos de mundo).
    private static volatile long nanosLimpieza;
    private static volatile long nanosVetas;
    private static volatile long nanosGeneracion;
    private static volatile int chunksProcesados;
    private static volatile int chunksConVeta;
    private static volatile int chunksSinVeta;
    private static volatile int vetasColocadas;
    private static volatile int vetasIncompletas;
    private static volatile int celdasColocadas;
    private static volatile int indicadoresColocados;
    private static volatile int menasVanillaRetiradas;
    private static volatile int reintentosCola;
    private static volatile int fallosNoDisponibles;

    @SubscribeEvent
    public static void alCargarChunk(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!(event.getChunk() instanceof LevelChunk lc)) return;
        if (!EFConfig.vetasActivas() && !EFConfig.eliminarMenasVanilla()) return;
        if (!GeneracionVetas.debeGenerar(event.isNewChunk())) return;
        Deque<long[]> cola = PENDIENTES.computeIfAbsent(sl, k -> new ArrayDeque<>());
        Set<Long> vistos = ENCOLADOS.computeIfAbsent(sl, k -> new HashSet<>());
        int cx = lc.getPos().x;
        int cz = lc.getPos().z;
        long clave = claveChunk(cx, cz);
        Set<Long> filtro = FILTRO;
        if (filtro != null && !filtro.contains(clave)) {
            DIFERIDOS.computeIfAbsent(sl, k -> Collections.synchronizedSet(new HashSet<>())).add(clave);
            return;
        }
        synchronized (cola) {
            if (vistos.add(clave)) cola.add(new long[]{cx, cz, 0});
        }
    }

    /**
     * Activa el filtro de medición/carga: solo los chunks objetivo entran a la
     * cola; los demás chunks nuevos se difieren y se reencolan al terminar.
     * Activa también el ritmo suave (menos presupuesto por tick) para no bajar
     * de 20 TPS durante la medición.
     */
    public static void iniciarFiltro(ServerLevel sl, Set<Long> clavesObjetivo) {
        Set<Long> copia = new HashSet<>(clavesObjetivo);
        FILTRO = copia;
        RITMO_SUAVE = true;
        Deque<long[]> cola = PENDIENTES.get(sl);
        Set<Long> vistos = ENCOLADOS.get(sl);
        Set<Long> def = DIFERIDOS.computeIfAbsent(sl,
                k -> Collections.synchronizedSet(new HashSet<>()));
        if (cola != null) {
            synchronized (cola) {
                Deque<long[]> quedan = new ArrayDeque<>();
                long[] par;
                while ((par = cola.poll()) != null) {
                    int cx = (int) par[0], cz = (int) par[1];
                    long clave = claveChunk(cx, cz);
                    if (copia.contains(clave) && !(par.length > 2 && par[2] > 0)) {
                        quedan.add(par);
                    } else {
                        def.add(clave);
                        if (vistos != null) vistos.remove(clave);
                    }
                }
                cola.addAll(quedan);
            }
        }
    }

    /** Desactiva el filtro y devuelve a la cola normal los chunks diferidos. */
    public static void terminarFiltro(ServerLevel sl) {
        FILTRO = null;
        RITMO_SUAVE = false;
        Set<Long> def = DIFERIDOS.remove(sl);
        if (def == null || def.isEmpty()) return;
        Deque<long[]> cola = PENDIENTES.computeIfAbsent(sl, k -> new ArrayDeque<>());
        Set<Long> vistos = ENCOLADOS.computeIfAbsent(sl, k -> new HashSet<>());
        synchronized (cola) {
            for (long clave : def) {
                if (vistos.add(clave)) {
                    int cx = (int) (clave >> 32);
                    int cz = (int) clave;
                    cola.add(new long[]{cx, cz, 0});
                }
            }
        }
    }

    @SubscribeEvent
    public static void alTickNivel(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel sl)) return;
        if (!EFConfig.vetasActivas() && !EFConfig.eliminarMenasVanilla()) {
            PENDIENTES.remove(sl);
            ENCOLADOS.remove(sl);
            return;
        }
        procesarPendientes(sl, MAX_CHUNKS_COLA_POR_TICK,
                RITMO_SUAVE ? PRESUPUESTO_SCRUB_SUAVE_NS : PRESUPUESTO_SCRUB_NS);
    }

    /** Reintenta solo si el chunk aún no estaba disponible; "sin veta" es hecho. */
    public static boolean debeReintentar(EstadoChunk estado) {
        return estado == EstadoChunk.NO_DISPONIBLE;
    }

    /** Decisión pura de reencolado para pruebas sin mundo. */
    public static boolean decidirReencolado(EstadoChunk estado, int intentos, int maxIntentos) {
        return debeReintentar(estado) && intentos < maxIntentos;
    }

    /** Procesa hasta {@code max} entradas de la cola diferida. Devuelve cuántas procesó. */
    public static int procesarPendientes(ServerLevel sl, int max) {
        return procesarPendientes(sl, max,
                RITMO_SUAVE ? PRESUPUESTO_SCRUB_SUAVE_NS : PRESUPUESTO_SCRUB_NS);
    }

    private static int procesarPendientes(ServerLevel sl, int max, long presupuestoNs) {
        Deque<long[]> cola = PENDIENTES.get(sl);
        if (cola == null) return 0;
        Set<Long> vistos = ENCOLADOS.get(sl);
        int hechos = 0;
        long limite = System.nanoTime() + presupuestoNs;
        while (hechos < max) {
            long[] par;
            synchronized (cola) {
                par = cola.poll();
            }
            if (par == null) break;
            int cx = (int) par[0];
            int cz = (int) par[1];
            int intentos = par.length > 2 ? (int) par[2] : 0;
            EstadoChunk estado = generarEnChunk(sl, cx, cz, limite);
            long clave = claveChunk(cx, cz);
            if (estado == EstadoChunk.EN_PROGRESO) {
                // Continúa el barrido en el próximo tick; no es un reintento de cola.
                synchronized (cola) {
                    cola.addLast(par);
                }
                break;
            }
            if (decidirReencolado(estado, intentos, MAX_REINTENTOS_COLA)) {
                reintentosCola++;
                synchronized (cola) {
                    cola.addLast(new long[]{cx, cz, intentos + 1});
                }
            } else {
                if (estado == EstadoChunk.NO_DISPONIBLE) fallosNoDisponibles++;
                if (vistos != null) vistos.remove(clave);
            }
            hechos++;
        }
        synchronized (cola) {
            if (cola.isEmpty()) {
                PENDIENTES.remove(sl);
                ENCOLADOS.remove(sl);
            }
        }
        return hechos;
    }

    /** Vacía toda la cola diferida del nivel (diagnóstico/medición). Devuelve cuántas procesó. */
    public static int procesarTodosPendientes(ServerLevel sl) {
        int total = 0;
        while (true) {
            int n = procesarPendientes(sl, 64);
            total += n;
            if (n == 0) break;
        }
        return total;
    }

    public static EstadoChunk generarEnChunk(ServerLevel sl, int cx, int cz) {
        return generarEnChunk(sl, cx, cz, Long.MAX_VALUE);
    }

    private static EstadoChunk generarEnChunk(ServerLevel sl, int cx, int cz, long deadlineNanos) {
        LevelChunk lc = sl.getChunkSource().getChunkNow(cx, cz);
        if (lc == null || !lc.getStatus().isOrAfter(ChunkStatus.FULL)) {
            return EstadoChunk.NO_DISPONIBLE;
        }
        if (EFConfig.eliminarMenasVanilla()) {
            if (!limpiarPaso(sl, lc, cx, cz, deadlineNanos)) {
                return EstadoChunk.EN_PROGRESO;
            }
        } else {
            Map<Long, TareaScrub> tareas = LIMPIANDO.get(sl);
            if (tareas != null) tareas.remove(claveChunk(cx, cz));
        }
        long t1 = System.nanoTime();

        BlockPos spawn = sl.getSharedSpawnPos();
        boolean garantizada = (spawn.getX() >> 4) == cx && (spawn.getZ() >> 4) == cz;
        int centroX = cx * 16 + 8;
        int centroZ = cz * 16 + 8;
        int sup = alturaSuelo(sl, centroX, centroZ);
        int minY = sl.getMinBuildHeight();
        GeneracionVetas.Contexto ctx = new GeneracionVetas.Contexto(
                cx, cz, sl.getSeed(), sup, garantizada, minY,
                garantizada ? spawn.getX() : centroX,
                garantizada ? spawn.getZ() : centroZ,
                garantizada ? spawn.getY() : sup + 1);
        List<GeneracionVetas.Veta> vetas = EFConfig.vetasActivas()
                ? ApiVetas.generar(ctx) : List.of();
        boolean indicadores = EFConfig.indicadoresSuperficie();
        int completas = 0, incompletas = 0, celdas = 0, indPuestos = 0;
        for (GeneracionVetas.Veta veta : vetas) {
            ResultadoColocacion res = COLOCADOR.colocar(sl, veta);
            celdas += res.celdasColocadas();
            if (res.completo()) {
                completas++;
                if (indicadores) {
                    indPuestos += COLOCADOR.colocarIndicadores(sl, veta, res);
                }
            } else if (res.celdasTotales() > 0) {
                incompletas++;
            }
        }
        boolean extraGarantia = false;
        if (garantizada && EFConfig.vetasActivas()) {
            if (!hayCobreCerca(sl, spawn, 8.0)) {
                extraGarantia = colocarCobreGarantizado(sl, spawn, indicadores);
            }
        }
        long t2 = System.nanoTime();

        nanosVetas += (t2 - t1);
        nanosGeneracion = nanosLimpieza + nanosVetas;
        indicadoresColocados += indPuestos;
        chunksProcesados++;
        vetasColocadas += completas;
        vetasIncompletas += incompletas;
        celdasColocadas += celdas;
        if (completas > 0 || extraGarantia) chunksConVeta++;
        else chunksSinVeta++;
        return (completas > 0 || extraGarantia) ? EstadoChunk.CON_VETA : EstadoChunk.SIN_VETA;
    }

    /**
     * Respaldo de garantía del cobre junto al spawn: comprueba el bloque real
     * colocado y, si no hay ninguna mena de cobre a ≤8 bloques 3D del punto de
     * aparición, coloca una veta completa nueva en el mismo chunk (o adyacente
     * si el mismo no admite sitio), verificando de nuevo el bloque real.
     */
    private static boolean colocarCobreGarantizado(ServerLevel sl, BlockPos spawn, boolean indicadores) {
        int scx = spawn.getX() >> 4, scz = spawn.getZ() >> 4;
        int[][] orden = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1},
                {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        int minY = sl.getMinBuildHeight();
        for (int[] off : orden) {
            int cx = scx + off[0], cz = scz + off[1];
            LevelChunk lc = sl.getChunkSource().getChunkNow(cx, cz);
            if (lc == null || !lc.getStatus().isOrAfter(ChunkStatus.FULL)) continue;
            int cxMa = Math.max(cx * 16 + 2, Math.min(cx * 16 + 13, spawn.getX()));
            int czMa = Math.max(cz * 16 + 2, Math.min(cz * 16 + 13, spawn.getZ()));
            int sup = alturaSuelo(sl, cxMa, czMa);
            GeneracionVetas.Contexto ctx = new GeneracionVetas.Contexto(
                    cx, cz, sl.getSeed(), sup, true, minY,
                    spawn.getX(), spawn.getZ(), spawn.getY());
            for (int intento = 0; intento < 3; intento++) {
                GeneracionVetas.Veta v = GeneracionVetas.vetaCobreEnfocada(ctx);
                if (v == null) break;
                ResultadoColocacion res = COLOCADOR.colocar(sl, v);
                celdasColocadas += res.celdasColocadas();
                if (res.completo()) {
                    vetasColocadas++;
                    if (indicadores) indicadoresColocados += COLOCADOR.colocarIndicadores(sl, v, res);
                    if (hayCobreCerca(sl, spawn, 8.0)) return true;
                }
            }
        }
        return false;
    }

    /** ¿Hay alguna mena de cobre real (malaquita/cobre nativo) a ≤radio 3D del spawn? */
    public static boolean hayCobreCerca(ServerLevel sl, BlockPos spawn, double radio) {
        int r = (int) Math.ceil(radio);
        int minY = sl.getMinBuildHeight();
        int maxY = sl.getMaxBuildHeight() - 1;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = -r; dy <= r; dy++) {
                    double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (d > radio) continue;
                    int y = spawn.getY() + dy;
                    if (y < minY || y > maxY) continue;
                    BlockPos p = new BlockPos(spawn.getX() + dx, y, spawn.getZ() + dz);
                    if (!sl.isLoaded(p)) continue;
                    BlockState st = sl.getBlockState(p);
                    if (st.getBlock() instanceof OreMineralBlock ore) {
                        Rocas.Mineral m = ore.mineral();
                        if (m == Rocas.Mineral.MALAQUITA || m == Rocas.Mineral.COBRE_NATIVO) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    /**
     * Barrido incremental de menas vanilla del chunk (features de bioma y
     * vetas por ruido de 1.18: deepslate/stone iron, copper, diamond, coal,
     * etc. y bloques crudos). Avanza con presupuesto por tick y guarda la
     * posición de la sección/bloque para continuar el tick siguiente. Devuelve
     * true cuando el chunk ya está limpio.
     */
    private static boolean limpiarPaso(ServerLevel sl, LevelChunk lc, int cx, int cz,
                                       long deadlineNanos) {
        long t0 = System.nanoTime();
        Map<Long, TareaScrub> tareas = LIMPIANDO.computeIfAbsent(sl, k -> new java.util.HashMap<>());
        long clave = claveChunk(cx, cz);
        TareaScrub t = tareas.get(clave);
        if (t == null) {
            LevelChunkSection[] secciones = lc.getSections();
            java.util.List<Integer> pend = new java.util.ArrayList<>();
            for (int i = 0; i < secciones.length; i++) {
                LevelChunkSection sec = secciones[i];
                if (sec == null || sec.hasOnlyAir()) continue;
                if (sec.maybeHas(st -> ModificadorMenasVanilla.esBloqueMenaVanilla(idBloque(st)))) {
                    pend.add(i);
                }
            }
            int[] idxs = new int[pend.size()];
            for (int i = 0; i < idxs.length; i++) idxs[i] = pend.get(i);
            t = new TareaScrub(cx, cz, idxs);
            tareas.put(clave, t);
        }
        int baseX = cx << 4;
        int baseZ = cz << 4;
        LevelChunkSection[] secciones = lc.getSections();
        while (t.secPos < t.secciones.length) {
            if (System.nanoTime() >= deadlineNanos) break;
            int si = t.secciones[t.secPos];
            LevelChunkSection sec = secciones[si];
            int baseY = sl.getSectionYFromSectionIndex(si) << 4;
            while (t.bloquePos < 4096) {
                if ((t.bloquePos & 255) == 0 && System.nanoTime() >= deadlineNanos) break;
                int bp = t.bloquePos++;
                int ly = bp >> 8;
                int lx = (bp >> 4) & 15;
                int lz = bp & 15;
                BlockState st = sec.getBlockState(lx, ly, lz);
                if (!ModificadorMenasVanilla.esBloqueMenaVanilla(idBloque(st))) continue;
                int y = baseY + ly;
                BlockState rep = y < 0 ? Blocks.DEEPSLATE.defaultBlockState()
                        : Blocks.STONE.defaultBlockState();
                BlockPos pos = new BlockPos(baseX + lx, y, baseZ + lz);
                if (sl.setBlock(pos, rep, 2)) t.quitadas++;
            }
            if (t.bloquePos >= 4096) {
                t.secPos++;
                t.bloquePos = 0;
            } else {
                break;
            }
        }
        nanosLimpieza += System.nanoTime() - t0;
        menasVanillaRetiradas += t.quitadas;
        t.quitadas = 0;
        // Si quedaron secciones o el presupuesto se agotó a mitad, sigue pendiente.
        boolean listo = t.secPos >= t.secciones.length;
        // Comprobación final: si el presupuesto se agotó justo al acabar la última sección, listo.
        if (listo) {
            tareas.remove(clave);
            if (tareas.isEmpty()) LIMPIANDO.remove(sl);
        }
        return listo;
    }

    private static String idBloque(BlockState st) {
        var key = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(st.getBlock());
        return key == null ? "" : key.toString();
    }

    /** Superficie sólida real (ignora agua) para colocar las vetas bajo tierra. */
    public static int alturaSuelo(ServerLevel sl, int x, int z) {
        int sup = sl.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
        int minY = sl.getMinBuildHeight();
        if (sup < minY + 3) sup = minY + 4;
        return sup;
    }

    private static long claveChunk(int cx, int cz) {
        return ((long) cx << 32) ^ (cz & 0xffffffffL);
    }

    // ---- Diagnóstico ----

    public static void reiniciarMetricas() {
        nanosLimpieza = 0;
        nanosVetas = 0;
        nanosGeneracion = 0;
        chunksProcesados = 0;
        chunksConVeta = 0;
        chunksSinVeta = 0;
        vetasColocadas = 0;
        vetasIncompletas = 0;
        celdasColocadas = 0;
        indicadoresColocados = 0;
        menasVanillaRetiradas = 0;
        reintentosCola = 0;
        fallosNoDisponibles = 0;
    }

    public static long nanosGeneracion() { return nanosGeneracion; }
    public static long nanosVetas() { return nanosVetas; }
    public static long nanosLimpieza() { return nanosLimpieza; }
    public static int chunksProcesados() { return chunksProcesados; }
    public static int chunksConVeta() { return chunksConVeta; }
    public static int chunksSinVeta() { return chunksSinVeta; }
    public static int vetasColocadas() { return vetasColocadas; }
    public static int vetasIncompletas() { return vetasIncompletas; }
    public static int celdasColocadas() { return celdasColocadas; }
    public static int indicadoresColocados() { return indicadoresColocados; }
    public static int menasVanillaRetiradas() { return menasVanillaRetiradas; }
    public static int reintentosCola() { return reintentosCola; }
    public static int fallosNoDisponibles() { return fallosNoDisponibles; }

    public static int pendientes(ServerLevel sl) {
        Deque<long[]> q = PENDIENTES.get(sl);
        if (q == null) return 0;
        synchronized (q) {
            return q.size();
        }
    }
}
