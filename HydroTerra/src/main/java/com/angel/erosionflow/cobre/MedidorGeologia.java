package com.angel.erosionflow.cobre;

import com.angel.erosionflow.ErosionFlow;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Medición de geología incremental y asíncrona (H1-F6 ronda 1): no bloquea el
 * hilo del servidor con {@code getChunk} síncrono. Solicita los chunks nuevos
 * por forceload (1 chunk/tick mientras la cola de tareas del generador no está
 * saturada), espera a que el servidor los genere en sus hilos de trabajo y
 * mide la latencia forceload→FULL, la colocación diferida de vetas y el
 * TPS/MSPT observados en cada tick. Informa avance periódicamente.
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MedidorGeologia {
    private MedidorGeologia() {}

    private enum Fase { PREP, SOLICITANDO, FINALIZANDO, ASENTANDO }
    private enum Modo { MEDIR, CARGAR }

    private static final class Trabajo {
        final ServerLevel sl;
        final CommandSourceStack fuente;
        final List<int[]> porSolicitar = new ArrayList<>();
        final Map<Long, long[]> enEspera = new LinkedHashMap<>();
        final Set<Long> forzados = new LinkedHashSet<>();
        final List<Long> latencias = new ArrayList<>();
        final int existentes;
        final int totalObjetivo;
        final Modo modo;
        Fase fase = Fase.PREP;
        int ticks, ticksFase, solicitados, completados, muestrasMspt, ticksColaVacia;
        int ticksAsentamiento, ticksActivos, muestrasActivo;
        long inicioNanos, tickInicial;
        double sumaMspt, maxMspt, sumaMsptActivo, maxMsptActivo;

        Trabajo(ServerLevel sl, CommandSourceStack fuente, List<int[]> nuevos, int existentes,
                Modo modo) {
            this.sl = sl;
            this.fuente = fuente;
            this.porSolicitar.addAll(nuevos);
            this.existentes = existentes;
            this.totalObjetivo = nuevos.size();
            this.modo = modo;
        }
    }

    private static final Map<ServerLevel, Trabajo> TRABAJOS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private static final int TICKS_MAX = 12000;
    private static final int MAX_TAREAS_PENDIENTES = 24;
    private static final int MAX_ASENTAMIENTO = 2400;
    private static final double MSPT_OBJETIVO = 9.9;
    /** Chunks en generación simultánea (limita carga de worldgen para no bajar TPS). */
    private static final int MAX_EN_VUELO = 1;

    public static boolean activo(ServerLevel sl) {
        return TRABAJOS.containsKey(sl);
    }

    public static int iniciar(ServerLevel sl, CommandSourceStack fuente, int cx0, int cz0, int lado) {
        if (TRABAJOS.containsKey(sl)) {
            envia(fuente, "Ya hay una medición de geología en curso; espera a que termine.");
            return 0;
        }
        List<int[]> nuevos = new ArrayList<>();
        int existentes = 0;
        for (int dx = 0; dx < lado; dx++) {
            for (int dz = 0; dz < lado; dz++) {
                int cx = cx0 + dx, cz = cz0 + dz;
                LevelChunk lc = sl.getChunkSource().getChunkNow(cx, cz);
                if (lc != null && lc.getStatus().isOrAfter(ChunkStatus.FULL)) {
                    existentes++;
                } else {
                    nuevos.add(new int[]{cx, cz});
                }
            }
        }
        if (nuevos.isEmpty()) {
            envia(fuente, "No hay chunks nuevos que medir (todos existían: " + existentes + ").");
            return 0;
        }
        Trabajo t = new Trabajo(sl, fuente, nuevos, existentes, Modo.MEDIR);
        Set<Long> claves = new HashSet<>();
        for (int[] c : nuevos) claves.add(claveChunk(c[0], c[1]));
        VetasMundo.reiniciarMetricas();
        VetasMundo.iniciarFiltro(sl, claves);
        t.inicioNanos = System.nanoTime();
        t.tickInicial = sl.getServer().getTickCount();
        t.fase = Fase.SOLICITANDO;
        t.ticksFase = 0;
        TRABAJOS.put(sl, t);
        envia(fuente, String.format(Locale.ROOT,
                "Medición geología asíncrona iniciada: %d chunks nuevos (existían=%d), lado=%d · presupuesto 1 ticket/tick · avance cada 200 ticks",
                nuevos.size(), existentes, lado));
        return 1;
    }

    /** Carga incremental de un área (tickets transitorios FORCED sin getChunk síncrono). */
    public static int iniciarCarga(ServerLevel sl, CommandSourceStack fuente, int cx0, int cz0, int lado) {
        if (TRABAJOS.containsKey(sl)) {
            envia(fuente, "Ya hay una carga/medición de geología en curso; espera a que termine.");
            return 0;
        }
        List<int[]> todos = new ArrayList<>();
        int existentes = 0;
        for (int dx = 0; dx < lado; dx++) {
            for (int dz = 0; dz < lado; dz++) {
                int cx = cx0 + dx, cz = cz0 + dz;
                LevelChunk lc = sl.getChunkSource().getChunkNow(cx, cz);
                if (lc != null && lc.getStatus().isOrAfter(ChunkStatus.FULL)) existentes++;
                todos.add(new int[]{cx, cz});
            }
        }
        Trabajo t = new Trabajo(sl, fuente, todos, existentes, Modo.CARGAR);
        Set<Long> claves = new HashSet<>();
        for (int[] c : todos) claves.add(claveChunk(c[0], c[1]));
        VetasMundo.reiniciarMetricas();
        VetasMundo.iniciarFiltro(sl, claves);
        t.inicioNanos = System.nanoTime();
        t.tickInicial = sl.getServer().getTickCount();
        t.fase = Fase.SOLICITANDO;
        t.ticksFase = 0;
        TRABAJOS.put(sl, t);
        envia(fuente, String.format(Locale.ROOT,
                "Carga geología asíncrona iniciada: %d chunks (%d ya FULL · existentes=%d) · 1 ticket FORCED/tick",
                todos.size(), existentes, existentes));
        return 1;
    }

    /** Libera los tickets transitorios de un área cargada con {@code geologia cargar}. */
    public static int liberarArea(ServerLevel sl, int cx0, int cz0, int lado) {
        int n = 0;
        for (int dx = 0; dx < lado; dx++) {
            for (int dz = 0; dz < lado; dz++) {
                int cx = cx0 + dx, cz = cz0 + dz;
                ChunkPos pos = new ChunkPos(cx, cz);
                sl.getChunkSource().removeRegionTicket(TicketType.FORCED, pos, 0, pos);
                n++;
            }
        }
        return n;
    }

    @SubscribeEvent
    public static void alTickNivel(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel sl)) return;
        Trabajo t = TRABAJOS.get(sl);
        if (t == null) return;
        t.ticks++;
        t.ticksFase++;
        try {
            switch (t.fase) {
                case SOLICITANDO -> {
                    muestrearMspt(t);
                    if (!t.porSolicitar.isEmpty()
                            && (t.solicitados - t.completados) < MAX_EN_VUELO
                            && sl.getChunkSource().getPendingTasksCount() < MAX_TAREAS_PENDIENTES) {
                        int[] c = t.porSolicitar.remove(t.porSolicitar.size() - 1);
                        int cx = c[0], cz = c[1];
                        ChunkPos cpos = new ChunkPos(cx, cz);
                        sl.getChunkSource().addRegionTicket(TicketType.FORCED, cpos, 0, cpos);
                        long clave = claveChunk(cx, cz);
                        t.forzados.add(clave);
                        t.enEspera.put(clave, new long[]{cx, cz, System.nanoTime()});
                        t.solicitados++;
                    }
                    var it = t.enEspera.entrySet().iterator();
                    while (it.hasNext()) {
                        var e = it.next();
                        int cx = (int) e.getValue()[0], cz = (int) e.getValue()[1];
                        LevelChunk lc = sl.getChunkSource().getChunkNow(cx, cz);
                        if (lc != null && lc.getStatus().isOrAfter(ChunkStatus.FULL)) {
                            t.latencias.add(System.nanoTime() - e.getValue()[2]);
                            t.completados++;
                            it.remove();
                        }
                    }
                    if (t.ticksFase > 0 && t.ticksFase % 200 == 0) {
                        envia(t.fuente, String.format(Locale.ROOT,
                                "Medición geología: avance %d/%d chunks FULL · solicitados=%d · cola vetas=%d · MSPT medio=%.2f",
                                t.completados, t.totalObjetivo, t.solicitados,
                                VetasMundo.pendientes(sl), t.muestrasMspt == 0 ? 0.0 : t.sumaMspt / t.muestrasMspt));
                    }
                    if (t.porSolicitar.isEmpty() && t.enEspera.isEmpty()) {
                        t.fase = Fase.FINALIZANDO;
                        t.ticksFase = 0;
                    } else if (t.ticks > TICKS_MAX) {
                        finalizar(t, true);
                    }
                }
                case FINALIZANDO -> {
                    muestrearMspt(t);
                    if ((VetasMundo.pendientes(sl) == 0 && t.ticksFase >= 10) || t.ticks > TICKS_MAX) {
                        if (t.modo == Modo.MEDIR && t.ticks <= TICKS_MAX) {
                            // Ventana de asentamiento: sigue observando TPS/MSPT
                            // (sin trabajo extra) hasta que el promedio quede <10 ms.
                            t.ticksActivos = t.ticks;
                            t.sumaMsptActivo = t.sumaMspt;
                            t.maxMsptActivo = t.maxMspt;
                            t.muestrasActivo = t.muestrasMspt;
                            t.ticksAsentamiento = 0;
                            t.fase = Fase.ASENTANDO;
                            envia(t.fuente, String.format(Locale.ROOT,
                                    "Medición geología: chunks procesados; ventana de asentamiento TPS/MSPT (objetivo medio < %.1f ms, máx %d ticks)",
                                    MSPT_OBJETIVO, MAX_ASENTAMIENTO));
                        } else {
                            finalizar(t, t.ticks > TICKS_MAX || t.completados < t.totalObjetivo);
                        }
                    }
                }
                case ASENTANDO -> {
                    muestrearMspt(t);
                    t.ticksAsentamiento++;
                    double medio = t.muestrasMspt == 0 ? 0 : t.sumaMspt / t.muestrasMspt;
                    boolean listo = t.ticksAsentamiento >= 100 && medio <= MSPT_OBJETIVO;
                    if (listo || t.ticksAsentamiento >= MAX_ASENTAMIENTO || t.ticks > TICKS_MAX) {
                        finalizar(t, t.completados < t.totalObjetivo || t.ticks > TICKS_MAX);
                    }
                }
            }
        } catch (RuntimeException ex) {
            envia(t.fuente, "Medición geología interrumpida por error: " + ex);
            finalizar(t, true);
        }
    }

    private static void muestrearMspt(Trabajo t) {
        // tickTimes[] guarda la duración real del último tick completado (ns).
        long[] tiempos = t.sl.getServer().tickTimes;
        int idx = Math.floorMod(t.sl.getServer().getTickCount() - 1, tiempos.length);
        if (idx >= 0 && idx < tiempos.length && tiempos[idx] > 0) {
            double mspt = tiempos[idx] / 1e6;
            t.sumaMspt += mspt;
            t.maxMspt = Math.max(t.maxMspt, mspt);
            t.muestrasMspt++;
        }
    }

    private static void finalizar(Trabajo t, boolean parcial) {
        ServerLevel sl = t.sl;
        TRABAJOS.remove(sl);
        long now = System.nanoTime();
        long elapsedNs = t.inicioNanos > 0 ? Math.max(1, now - t.inicioNanos) : 1;
        long ticksTranscurridos = t.inicioNanos > 0
                ? Math.max(1, sl.getServer().getTickCount() - t.tickInicial) : 1;
        double tps = Math.min(20.0, ticksTranscurridos * 1000.0 / (elapsedNs / 1_000_000.0));
        List<Long> orden = new ArrayList<>(t.latencias);
        Collections.sort(orden);
        double media = 0, mediana = 0, p95 = 0, min = 0, max = 0;
        if (!orden.isEmpty()) {
            for (long v : orden) media += v;
            media = media / orden.size() / 1e6;
            mediana = orden.get(orden.size() / 2) / 1e6;
            p95 = orden.get(Math.min(orden.size() - 1,
                    (int) Math.ceil(orden.size() * 0.95) - 1)) / 1e6;
            min = orden.get(0) / 1e6;
            max = orden.get(orden.size() - 1) / 1e6;
        }
        double msptMedio = t.muestrasMspt == 0 ? 0 : t.sumaMspt / t.muestrasMspt;
        double colocMs = VetasMundo.nanosVetas() / 1e6;
        double limpMs = VetasMundo.nanosLimpieza() / 1e6;
        int proc = VetasMundo.chunksProcesados();
        String marca = t.modo == Modo.MEDIR ? "Medición geología" : "Carga geología";
        envia(t.fuente, String.format(Locale.ROOT,
                "%s %s: chunks nuevos/FULL=%d (existían=%d, solicitados=%d, FULL=%d) · latencia ticket→FULL ms [media %.3f · mediana %.3f · p95 %.3f · min %.3f · max %.3f] (incluye cola de generación; NO es CPU pura de vetas)",
                marca, parcial ? "PARCIAL (timeout)" : "terminada", proc, t.existentes,
                t.solicitados, t.completados, media, mediana, p95, min, max));
        if (t.modo == Modo.MEDIR) {
            envia(t.fuente, String.format(Locale.ROOT,
                    "Vetas: chunks con veta=%d · sin veta=%d · intentos cola=%d (reintentos no-disponible=%d, fallos=%d) · colocación total %.3f ms (%.4f ms/chunk procesado) · limpieza vanilla %.3f ms (%d menas retiradas) · vetas completas=%d incompletas=%d · celdas=%d indicadores=%d",
                    VetasMundo.chunksConVeta(), VetasMundo.chunksSinVeta(),
                    proc + VetasMundo.reintentosCola() + VetasMundo.fallosNoDisponibles(),
                    VetasMundo.reintentosCola(), VetasMundo.fallosNoDisponibles(),
                    colocMs, proc == 0 ? 0.0 : colocMs / proc,
                    limpMs, VetasMundo.menasVanillaRetiradas(),
                    VetasMundo.vetasColocadas(), VetasMundo.vetasIncompletas(),
                    VetasMundo.celdasColocadas(), VetasMundo.indicadoresColocados()));
        }
        if (t.modo == Modo.MEDIR && t.ticksAsentamiento > 0) {
            double activoMedio = t.muestrasActivo == 0 ? 0 : t.sumaMsptActivo / t.muestrasActivo;
            envia(t.fuente, String.format(Locale.ROOT,
                    "Rendimiento durante la medición: ticks=%d (activo=%d, asentamiento=%d) · TPS observado=%.3f · MSPT medio ventana=%.2f ms · MSPT medio activo=%.2f ms · MSPT máx activo=%.2f ms · MSPT máx=%.2f ms · muestras=%d · cola vetas=%d",
                    ticksTranscurridos, t.ticksActivos, t.ticksAsentamiento, tps,
                    msptMedio, activoMedio, t.maxMsptActivo, t.maxMspt,
                    t.muestrasMspt, VetasMundo.pendientes(sl)));
        } else {
            envia(t.fuente, String.format(Locale.ROOT,
                    "Rendimiento durante %s: ticks=%d · TPS observado=%.3f · MSPT medio=%.2f ms · MSPT máx=%.2f ms · muestras=%d · cola vetas=%d",
                    t.modo == Modo.MEDIR ? "la medición" : "la carga",
                    ticksTranscurridos, tps, msptMedio, t.maxMspt, t.muestrasMspt,
                    VetasMundo.pendientes(sl)));
        }
        // Devuelve a la cola normal los chunks diferidos (vecinos/spawn) y
        // desactiva el ritmo suave tras capturar las métricas.
        VetasMundo.terminarFiltro(sl);
        // Libera los tickets transitorios solo en medición; la carga los retiene hasta 'liberar'.
        if (t.modo == Modo.MEDIR) {
            for (long key : t.forzados) {
                int cx = (int) (key >> 32);
                int cz = (int) key;
                ChunkPos pos = new ChunkPos(cx, cz);
                sl.getChunkSource().removeRegionTicket(TicketType.FORCED, pos, 0, pos);
            }
        }
    }

    private static long claveChunk(int cx, int cz) {
        return ((long) cx << 32) ^ (cz & 0xffffffffL);
    }

    private static void envia(CommandSourceStack src, String texto) {
        ErosionFlow.LOGGER.info("[geologia] {}", texto);
        if (src != null) src.sendSuccess(() -> Component.literal(texto), false);
    }
}
