package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.net.HeatSync;
import com.angel.erosionflow.net.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Reenvía a cada jugador las temperaturas de los bloques activos cercanos
 * (H3-F2 para Jade y H3-F5 para la capa visual). Solo recorre el mapa
 * disperso de activos, nunca el mundo entero; no fuerza carga de chunks.
 */
public final class SincronizacionCalor {

    public static final int RADIO_BLOQUES = 64;
    public static final int INTERVALO_TICKS = 20;

    private SincronizacionCalor() {}

    public static void enviar(ServerLevel sl, long ahora) {
        if (sl.players().isEmpty()) return;
        MapaCalor mapa = MapaCalor.get(sl);
        double vel = com.angel.erosionflow.config.EFConfig.velocidadTermica();
        List<BlockPos> activos = mapa.tamano() == 0 ? List.of()
                : new ArrayList<>(mapa.posicionesActivas());
        for (ServerPlayer player : sl.players()) {
            Vec3 centro = player.position();
            List<HeatSync.Entrada> lista = new ArrayList<>();
            for (BlockPos pos : activos) {
                double dx = pos.getX() + 0.5 - centro.x;
                double dy = pos.getY() + 0.5 - centro.y;
                double dz = pos.getZ() + 0.5 - centro.z;
                if (dx * dx + dz * dz > (double) RADIO_BLOQUES * RADIO_BLOQUES
                        || Math.abs(dy) > 48.0) {
                    continue;
                }
                double t = mapa.getTemperatura(pos, ahora, vel);
                if (t > ModeloTemperatura.AMBIENTE_C + 0.5) {
                    lista.add(new HeatSync.Entrada(pos.asLong(), (float) t));
                }
            }
            for (Map.Entry<BlockPos, Double> fm : FundidosActivos.temperaturas(sl).entrySet()) {
                BlockPos pos = fm.getKey();
                double dx = pos.getX() + 0.5 - centro.x;
                double dy = pos.getY() + 0.5 - centro.y;
                double dz = pos.getZ() + 0.5 - centro.z;
                if (dx * dx + dz * dz > (double) RADIO_BLOQUES * RADIO_BLOQUES
                        || Math.abs(dy) > 48.0) continue;
                if (fm.getValue() > ModeloTemperatura.AMBIENTE_C + 0.5) {
                    lista.add(new HeatSync.Entrada(pos.asLong(), fm.getValue().floatValue()));
                }
            }
            Net.sendCalor(player, new HeatSync(lista));
            // H3-F15: cuenta en pepitas + temperatura para el modelo 3×3×9.
            List<com.angel.erosionflow.net.MetalSync.Entrada> celdas = new ArrayList<>();
            for (FundidosActivos.CeldaVista c : FundidosActivos.vista(sl)) {
                BlockPos pos = c.pos();
                double dx = pos.getX() + 0.5 - centro.x;
                double dy = pos.getY() + 0.5 - centro.y;
                double dz = pos.getZ() + 0.5 - centro.z;
                if (dx * dx + dz * dz > (double) RADIO_BLOQUES * RADIO_BLOQUES
                        || Math.abs(dy) > 48.0) continue;
                celdas.add(new com.angel.erosionflow.net.MetalSync.Entrada(
                        pos.asLong(), c.pepitas(), (float) c.tempC()));
            }
            Net.sendMetal(player, new com.angel.erosionflow.net.MetalSync(celdas));
            // H3-F20: oxidación de bloques cercanos (dispersa: solo oxidados > 0).
            List<com.angel.erosionflow.net.OxidacionSync.Entrada> oxLista = new ArrayList<>();
            var oxMapa = com.angel.erosionflow.oxidacion.OxidacionMundo.get(sl).entradas();
            if (!oxMapa.isEmpty()) {
                for (Map.Entry<Long, com.angel.erosionflow.oxidacion.OxidacionMundo.Dato> oe : oxMapa.entrySet()) {
                    var od = oe.getValue();
                    if (od == null || od.oxidacion <= 0.01) continue;
                    BlockPos pos = BlockPos.of(oe.getKey());
                    double dx = pos.getX() + 0.5 - centro.x;
                    double dy = pos.getY() + 0.5 - centro.y;
                    double dz = pos.getZ() + 0.5 - centro.z;
                    if (dx * dx + dz * dz > (double) RADIO_BLOQUES * RADIO_BLOQUES
                            || Math.abs(dy) > 48.0) continue;
                    oxLista.add(new com.angel.erosionflow.net.OxidacionSync.Entrada(
                            oe.getKey(), (float) od.oxidacion));
                }
            }
            Net.sendOxidacion(player, new com.angel.erosionflow.net.OxidacionSync(oxLista));
        }
    }
}
