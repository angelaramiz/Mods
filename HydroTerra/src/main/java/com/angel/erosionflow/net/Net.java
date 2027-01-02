package com.angel.erosionflow.net;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.atmos.AtmosphereStorage;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Canal de red. Tres mensajes (servidor → cliente): {@link AirSync} (aire),
 * {@link PanelSync} (panel del controlador, en vivo) y {@link MaterialSync}
 * (tabla de materiales del datapack, H1-F4).
 *
 * <p>El handler de cliente usa {@code DistExecutor} para que esta clase sea
 * segura en servidor dedicado (las lambdas cliente nunca se enlazan allí).</p>
 */
public class Net {
    private static final String PROTOCOL = "8";
    /** Cada cuántos ticks se sincroniza el aire a cada jugador (5 s). */
    public static final int GAS_SYNC_INTERVAL = 100;
    /** Radio de chunks sincronizados alrededor del jugador (7x7). */
    public static final int SYNC_RADIUS = 3;
    /** Cada cuántos ticks se reempuja el panel abierto (1 s). */
    public static final int PANEL_SYNC_INTERVAL = 20;

    private static SimpleChannel channel;

    public static void init() {
        channel = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(ErosionFlow.MODID, "main"),
                () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);
        channel.registerMessage(0, AirSync.class, AirSync::encode, AirSync::new,
                Net::handleAir, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.registerMessage(1, PanelSync.class, PanelSync::encode, PanelSync::new,
                Net::handlePanel, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.registerMessage(2, MaterialSync.class, MaterialSync::encode, MaterialSync::new,
                Net::handleMaterial, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.registerMessage(3, HeatSync.class, HeatSync::encode, HeatSync::new,
                Net::handleHeat, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.registerMessage(4, EfectosSync.class, EfectosSync::encode, EfectosSync::new,
                Net::handleEfectos, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.registerMessage(5, EraSync.class, EraSync::encode, EraSync::new,
                Net::handleEra, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.registerMessage(6, MetalSync.class, MetalSync::encode, MetalSync::new,
                Net::handleMetal, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        channel.registerMessage(7, OxidacionSync.class, OxidacionSync::encode, OxidacionSync::new,
                Net::handleOxidacion, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    private static void handleMaterial(MaterialSync msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.angel.erosionflow.client.ClientMaterialCache.update(msg.json())));
        ctx.get().setPacketHandled(true);
    }

    /** Envía la tabla de materiales activa a un jugador concreto (H1-F4). */
    public static void sendMateriales(ServerPlayer player, MaterialSync msg) {
        if (channel == null || player == null) return;
        channel.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }

    private static void handleHeat(HeatSync msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.angel.erosionflow.client.ClientCalorCache.reemplazar(msg.mapa())));
        ctx.get().setPacketHandled(true);
    }

    /** Envía el estado de los bloques activos cercanos al jugador (H3-F2/F5). */
    public static void sendCalor(ServerPlayer player, HeatSync msg) {
        if (channel == null || player == null) return;
        channel.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }

    private static void handleMetal(MetalSync msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            Map<Long, int[]> pepitas = new HashMap<>();
            Map<Long, Double> temps = new HashMap<>();
            for (MetalSync.Entrada e : msg.entradas()) {
                pepitas.put(e.pos(), new int[]{e.pepitas()});
                temps.put(e.pos(), (double) e.tempC());
            }
            com.angel.erosionflow.client.ClientMetalCache.reemplazar(pepitas, temps);
        }));
        ctx.get().setPacketHandled(true);
    }

    /** Envía la cuenta y temperatura de las celdas fundidas activas. */
    public static void sendMetal(ServerPlayer player, MetalSync msg) {
        if (channel == null || player == null) return;
        channel.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }

    private static void handleOxidacion(OxidacionSync msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.angel.erosionflow.client.ClientOxidacionCache.reemplazar(msg.mapa())));
        ctx.get().setPacketHandled(true);
    }

    /** H3-F20: envía la oxidación de los bloques cercanos al jugador. */
    public static void sendOxidacion(ServerPlayer player, OxidacionSync msg) {
        if (channel == null || player == null) return;
        channel.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }

    private static void handleEfectos(EfectosSync msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.angel.erosionflow.client.EfectosCliente.update(msg)));
        ctx.get().setPacketHandled(true);
    }

    /** Envía al jugador la configuración visual de efectos (H6-F4). */
    public static void sendEfectos(ServerPlayer player) {
        if (channel == null || player == null) return;
        channel.send(PacketDistributor.PLAYER.with(() -> player),
                EfectosSync.desde(com.angel.erosionflow.atmos.Efectos.actual()));
    }

    private static void handleEra(EraSync msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.angel.erosionflow.client.ClientEraCache.update(msg.era())));
        ctx.get().setPacketHandled(true);
    }

    public static void sendEra(ServerPlayer player, com.angel.erosionflow.edad.Era era) {
        if (channel == null || player == null) return;
        channel.send(PacketDistributor.PLAYER.with(() -> player), new EraSync(era));
    }

    private static void handleAir(AirSync msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.angel.erosionflow.client.ClientAirCache.update(msg)));
        ctx.get().setPacketHandled(true);
    }

    private static void handlePanel(PanelSync msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.angel.erosionflow.client.PanelClient.update(msg)));
        ctx.get().setPacketHandled(true);
    }

    /** Reempuja el snapshot del panel a quien lo tiene abierto. */
    public static void sendPanel(ServerPlayer player, int containerId,
                                 net.minecraft.nbt.CompoundTag data) {
        channel.send(PacketDistributor.PLAYER.with(() -> player),
                new PanelSync(containerId, data));
    }

    /** Último estado enviado a cada jugador por chunk (H6-F2: solo cambios). */
    private static final Map<UUID, Map<Long, int[]>> ULTIMO_ENVIO = new ConcurrentHashMap<>();

    public static void limpiarJugador(UUID id) {
        ULTIMO_ENVIO.remove(id);
    }

    /**
     * Envía a cada jugador solo los chunks contaminados cercanos cuyo nivel
     * cambió de forma relevante desde el último envío (reutiliza
     * ClientAirCache en el cliente). Si un chunk queda limpio se envía una
     * entrada en ceros para apagar la niebla de inmediato.
     */
    public static void syncAir(ServerLevel level) {
        if (channel == null) return;
        for (ServerPlayer player : level.players()) {
            ChunkPos center = player.chunkPosition();
            Map<Long, int[]> antes = ULTIMO_ENVIO.computeIfAbsent(player.getUUID(), k -> new HashMap<>());
            List<AirSync.Entry> entries = new ArrayList<>();
            for (int dx = -SYNC_RADIUS; dx <= SYNC_RADIUS; dx++) {
                for (int dz = -SYNC_RADIUS; dz <= SYNC_RADIUS; dz++) {
                    ChunkPos cp = new ChunkPos(center.x + dx, center.z + dz);
                    int[] v = AtmosphereStorage.peek(level, cp);
                    boolean contaminado = com.angel.erosionflow.atmos.SincronizacionAire.contaminado(v);
                    int[] previo = antes.get(cp.toLong());
                    if (!com.angel.erosionflow.atmos.SincronizacionAire.cambioRelevante(previo, v)) continue;
                    if (contaminado) {
                        entries.add(new AirSync.Entry(cp.x, cp.z, v));
                        antes.put(cp.toLong(), v.clone());
                    } else if (previo != null) {
                        entries.add(new AirSync.Entry(cp.x, cp.z, new int[v.length]));
                        antes.remove(cp.toLong());
                    }
                }
            }
            if (!entries.isEmpty()) {
                channel.send(PacketDistributor.PLAYER.with(() -> player), new AirSync(entries));
            }
        }
    }
}
