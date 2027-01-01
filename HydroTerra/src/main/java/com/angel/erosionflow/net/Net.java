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
import java.util.List;
import java.util.Optional;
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
    private static final String PROTOCOL = "6";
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

    /** Envía a cada jugador los niveles no nulos de su vecindad. */
    public static void syncAir(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            ChunkPos center = player.chunkPosition();
            List<AirSync.Entry> entries = new ArrayList<>();
            for (int dx = -SYNC_RADIUS; dx <= SYNC_RADIUS; dx++) {
                for (int dz = -SYNC_RADIUS; dz <= SYNC_RADIUS; dz++) {
                    ChunkPos cp = new ChunkPos(center.x + dx, center.z + dz);
                    int[] v = AtmosphereStorage.peek(level, cp);
                    int sum = 0;
                    for (int g : v) sum += g;
                    if (sum > 0) {
                        entries.add(new AirSync.Entry(cp.x, cp.z, v));
                    }
                }
            }
            if (!entries.isEmpty()) {
                channel.send(PacketDistributor.PLAYER.with(() -> player), new AirSync(entries));
            }
        }
    }
}
