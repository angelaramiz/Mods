package com.angel.erosionflow.edad;

import net.minecraft.nbt.CompoundTag;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Registro puro de la era por jugador (H18-F1). Sin clases de mundo:
 * se prueba en JUnit y lo persiste {@link ErasJugador}.
 */
public final class RegistroEras {
    public static final String TAG = "ErasJugador";

    private final Map<UUID, Era> porJugador = new LinkedHashMap<>();

    public Era era(UUID jugador) {
        if (jugador == null) return Era.PIEDRA;
        return porJugador.getOrDefault(jugador, Era.PIEDRA);
    }

    /** Fija la era (comando de operador); admite bajar de era a propósito. */
    public void fijar(UUID jugador, Era era) {
        if (jugador == null || era == null) return;
        if (era == Era.PIEDRA) porJugador.remove(jugador);
        else porJugador.put(jugador, era);
    }

    /**
     * Desbloquea una era solo si es posterior a la actual (nunca retrocede).
     * Devuelve {@code true} si la era cambió.
     */
    public boolean desbloquear(UUID jugador, Era nueva) {
        if (jugador == null || nueva == null) return false;
        Era actual = era(jugador);
        if (nueva.ordinal() <= actual.ordinal()) return false;
        fijar(jugador, nueva);
        return true;
    }

    /** El jugador obtuvo su primer cobre del horno de arcilla: desbloquea la Edad del Cobre. */
    public boolean cobreDeHorno(UUID jugador) {
        if (era(jugador).esAlMenos(Era.COBRE)) return false;
        return desbloquear(jugador, Era.COBRE);
    }

    public boolean puedeFabricar(UUID jugador, Era minima) {
        return minima == null || era(jugador).esAlMenos(minima);
    }

    public Map<UUID, Era> mapa() {
        return Collections.unmodifiableMap(porJugador);
    }

    public int tamano() {
        return porJugador.size();
    }

    public CompoundTag guardar() {
        CompoundTag tag = new CompoundTag();
        for (Map.Entry<UUID, Era> e : porJugador.entrySet()) {
            tag.putString(e.getKey().toString(), e.getValue().id());
        }
        return tag;
    }

    public static RegistroEras cargar(CompoundTag tag) {
        RegistroEras r = new RegistroEras();
        if (tag == null) return r;
        for (String clave : tag.getAllKeys()) {
            try {
                UUID id = UUID.fromString(clave);
                Era era = Era.porId(tag.getString(clave));
                if (era != Era.PIEDRA) r.fijar(id, era);
            } catch (IllegalArgumentException ignorada) {
                // uuid corrupto: se ignora la entrada
            }
        }
        return r;
    }
}
