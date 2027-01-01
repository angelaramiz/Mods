package com.angel.erosionflow.edad;

import com.angel.erosionflow.net.Net;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.UUID;

/**
 * Persistencia por mundo de la era de cada jugador (H18-F1): solo se guarda
 * la era, en {@code erosionflow_eras} del mundo principal, y se sincroniza
 * con el cliente mediante {@code EraSync}.
 */
public final class ErasJugador extends SavedData {
    public static final String NOMBRE = "erosionflow_eras";

    private final RegistroEras registro;

    private ErasJugador(RegistroEras registro) {
        this.registro = registro;
    }

    public ErasJugador() {
        this(new RegistroEras());
    }

    public static ErasJugador get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(
                ErasJugador::cargar, ErasJugador::new, NOMBRE);
    }

    private static ErasJugador cargar(CompoundTag tag) {
        return new ErasJugador(RegistroEras.cargar(tag.getCompound(RegistroEras.TAG)));
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.put(RegistroEras.TAG, registro.guardar());
        return tag;
    }

    public RegistroEras registro() {
        return registro;
    }

    public static Era eraDe(ServerPlayer player) {
        if (player == null) return Era.PIEDRA;
        return get(player.serverLevel()).registro.era(player.getUUID());
    }

    public static boolean desbloquear(ServerPlayer player, Era nueva) {
        if (player == null || nueva == null) return false;
        ErasJugador datos = get(player.serverLevel());
        boolean cambio = datos.registro.desbloquear(player.getUUID(), nueva);
        if (cambio) {
            datos.setDirty();
            Net.sendEra(player, datos.registro.era(player.getUUID()));
            player.displayClientMessage(Component.translatable(
                    "mensaje.erosionflow.era_desbloqueada",
                    Component.translatable(nueva.translationKey())), false);
        }
        return cambio;
    }

    /** Primer cobre obtenido del horno de arcilla: desbloquea la Edad del Cobre. */
    public static boolean registrarCobreDeHorno(ServerPlayer player) {
        if (player == null) return false;
        ErasJugador datos = get(player.serverLevel());
        boolean cambio = datos.registro.cobreDeHorno(player.getUUID());
        if (cambio) {
            datos.setDirty();
            Net.sendEra(player, datos.registro.era(player.getUUID()));
            player.displayClientMessage(Component.translatable(
                    "mensaje.erosionflow.era_desbloqueada",
                    Component.translatable(Era.COBRE.translationKey())), false);
        }
        return cambio;
    }

    public static void fijar(ServerPlayer player, Era era) {
        if (player == null || era == null) return;
        ErasJugador datos = get(player.serverLevel());
        datos.registro.fijar(player.getUUID(), era);
        datos.setDirty();
        Net.sendEra(player, era);
    }

    public static boolean puedeFabricar(ServerPlayer player, Era minima) {
        return minima == null || eraDe(player).esAlMenos(minima);
    }

    public static Era eraDe(UUID uuid, ServerLevel level) {
        return get(level).registro.era(uuid);
    }

    public static void sincronizar(ServerPlayer player) {
        if (player == null) return;
        Net.sendEra(player, eraDe(player));
    }
}
