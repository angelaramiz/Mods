package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.ErosionFlow;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Medición ligera de TPS y ms/tick del servidor para H3-F10. */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MetricasServidor {
    private MetricasServidor() {}

    private static final int VENTANA = 100;
    private static final long[] MSPT = new long[VENTANA];
    private static final double[] INTERVALOS = new double[VENTANA];
    private static int idxMspt = 0, nMspt = 0, idxInt = 0, nInt = 0;
    private static long inicioTickNanos = 0;
    private static long inicioTickAnteriorNanos = 0;

    private static boolean midiendo = false;
    private static int ticksTranscurridos = 0;
    private static int ticksObjetivo = 0;
    private static long sumaMs = 0;
    private static long maxMs = 0;
    private static double minTps = 20.0;
    private static double sumaTps = 0;
    private static int nTps = 0;
    private static MinecraftServer servidorMedicion;

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            long nano = System.nanoTime();
            inicioTickNanos = nano;
            if (inicioTickAnteriorNanos > 0) {
                double intervaloMs = (nano - inicioTickAnteriorNanos) / 1_000_000.0;
                if (intervaloMs > 0 && intervaloMs < 10000) {
                    INTERVALOS[idxInt] = intervaloMs;
                    idxInt = (idxInt + 1) % VENTANA;
                    nInt = Math.min(VENTANA, nInt + 1);
                }
            }
            inicioTickAnteriorNanos = nano;
            return;
        }
        long durMs = inicioTickNanos == 0 ? 0 : Math.max(0, (System.nanoTime() - inicioTickNanos) / 1_000_000L);
        MSPT[idxMspt] = durMs;
        idxMspt = (idxMspt + 1) % VENTANA;
        nMspt = Math.min(VENTANA, nMspt + 1);
        if (midiendo) {
            ticksTranscurridos++;
            sumaMs += durMs;
            if (durMs > maxMs) maxMs = durMs;
            double tps = tpsActual();
            sumaTps += tps;
            if (tps < minTps) minTps = tps;
            nTps++;
            if (ticksTranscurridos >= ticksObjetivo) {
                finalizarMedicion();
            }
        }
    }

    public static double msptPromedio() {
        if (nMspt == 0) return 0;
        long suma = 0;
        for (int i = 0; i < nMspt; i++) suma += MSPT[i];
        return suma / (double) nMspt;
    }

    public static long msptMaxReciente() {
        long max = 0;
        for (int i = 0; i < nMspt; i++) if (MSPT[i] > max) max = MSPT[i];
        return max;
    }

    public static double tpsActual() {
        if (nInt == 0) return 20.0;
        double suma = 0;
        for (int i = 0; i < nInt; i++) suma += INTERVALOS[i];
        double prom = suma / nInt;
        if (prom <= 0) return 20.0;
        return Math.min(20.0, 1000.0 / prom);
    }

    public static boolean midiendo() {
        return midiendo;
    }

    public static void iniciarMedicion(MinecraftServer server, int segundos) {
        servidorMedicion = server;
        midiendo = true;
        ticksTranscurridos = 0;
        ticksObjetivo = Math.max(20, segundos * 20);
        sumaMs = 0; maxMs = 0; minTps = 20.0; sumaTps = 0; nTps = 0;
        // H6-F4: métricas por tramo (línea base vs carga) para ambos motores.
        MotorCalor.reiniciarMetricas();
        com.angel.erosionflow.atmos.AtmosphereTicker.reiniciarMetricas();
    }

    private static void finalizarMedicion() {
        midiendo = false;
        double promedioTps = nTps == 0 ? tpsActual() : sumaTps / nTps;
        double promedioMs = ticksTranscurridos == 0 ? msptPromedio()
                : sumaMs / (double) ticksTranscurridos;
        long activos = 0;
        long msMotor = 0;
        long ultimoPaso = 0;
        long contaminados = 0;
        long emisores = 0;
        if (servidorMedicion != null) {
            for (ServerLevel sl : servidorMedicion.getAllLevels()) {
                activos += MapaCalor.get(sl).tamano();
                var atm = com.angel.erosionflow.atmos.AtmosphereStorage.existing(sl);
                if (atm != null) contaminados += atm.totalChunks();
                emisores += com.angel.erosionflow.atmos.RegistroEmisores.totalActivos(sl);
            }
            msMotor = MotorCalor.msAcumulados();
            ultimoPaso = MotorCalor.msUltimoPaso();
        }
        final String linea = String.format(java.util.Locale.ROOT,
                "ErosionFlow medición %ds: TPS prom %.2f (mín %.2f), MSPT prom %.2f ms (máx %d ms), bloques activos %d, motor térmico ms acum %d (último paso %d ms), chunks contaminados %d, emisores activos %d, motor contaminación ms acum %.3f (último paso %.3f ms, %d pasos, chunks procesados %d, omitidos %d)",
                ticksObjetivo / 20, promedioTps, minTps, promedioMs, maxMs, activos, msMotor, ultimoPaso,
                contaminados, emisores,
                com.angel.erosionflow.atmos.AtmosphereTicker.msAcumulados(),
                com.angel.erosionflow.atmos.AtmosphereTicker.msUltimoPaso(),
                com.angel.erosionflow.atmos.AtmosphereTicker.pasosEjecutados(),
                com.angel.erosionflow.atmos.AtmosphereTicker.chunksProcesados(),
                com.angel.erosionflow.atmos.AtmosphereTicker.chunksOmitidos());
        ErosionFlow.LOGGER.info("{}", linea);
        if (servidorMedicion != null) {
            Component comp = Component.literal(linea);
            for (ServerPlayer p : servidorMedicion.getPlayerList().getPlayers()) {
                p.sendSystemMessage(comp);
            }
        }
    }
}
