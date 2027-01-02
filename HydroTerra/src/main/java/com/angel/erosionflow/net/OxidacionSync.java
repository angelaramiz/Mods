package com.angel.erosionflow.net;

import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * H3-F20: instantánea de bloques oxidados cercanos a un jugador
 * (servidor → cliente). Solo viajan bloques con oxidación &gt; 0; es un
 * conjunto disperso, nunca una rejilla de chunk.
 */
public class OxidacionSync {

    public static final int MAX_ENTRADAS = 8192;

    public record Entrada(long pos, float oxidacion) {}

    private final List<Entrada> entradas;

    public OxidacionSync(List<Entrada> entradas) {
        this.entradas = List.copyOf(entradas == null ? List.of() : entradas);
    }

    public OxidacionSync(FriendlyByteBuf buf) {
        int n = Math.min(MAX_ENTRADAS, Math.max(0, buf.readVarInt()));
        List<Entrada> lista = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            lista.add(new Entrada(buf.readLong(), buf.readFloat()));
        }
        this.entradas = List.copyOf(lista);
    }

    public void encode(FriendlyByteBuf buf) {
        int n = Math.min(MAX_ENTRADAS, entradas.size());
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            buf.writeLong(entradas.get(i).pos());
            buf.writeFloat(entradas.get(i).oxidacion());
        }
    }

    public List<Entrada> entradas() {
        return entradas;
    }

    /** Mapa posición → % de oxidación para el caché cliente. */
    public Map<Long, Double> mapa() {
        Map<Long, Double> m = new LinkedHashMap<>();
        for (Entrada e : entradas) {
            if (e.oxidacion() > 0.0f) m.put(e.pos(), (double) e.oxidacion());
        }
        return m;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof OxidacionSync x && Objects.equals(entradas, x.entradas);
    }

    @Override
    public int hashCode() {
        return Objects.hash(entradas);
    }
}
