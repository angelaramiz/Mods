package com.angel.erosionflow.net;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Instantánea de bloques activos calientes cerca de un jugador (servidor →
 * cliente, H3-F2/F5). Solo viajan las entradas activas del mapa disperso;
 * los bloques fríos no tienen datos ni se envían.
 */
public class HeatSync {

    public static final int MAX_ENTRADAS = 8192;

    public record Entrada(long pos, float tempC) {}

    private final List<Entrada> entradas;

    public HeatSync(List<Entrada> entradas) {
        this.entradas = List.copyOf(entradas == null ? List.of() : entradas);
    }

    public HeatSync(FriendlyByteBuf buf) {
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
            buf.writeFloat(entradas.get(i).tempC());
        }
    }

    public List<Entrada> entradas() {
        return entradas;
    }

    /** Mapa posición → temperatura para el caché cliente. */
    public Map<Long, Double> mapa() {
        Map<Long, Double> m = new LinkedHashMap<>();
        for (Entrada e : entradas) {
            if (e.tempC() > 20.5f) m.put(e.pos(), (double) e.tempC());
        }
        return m;
    }

    public BlockPos pos(int i) {
        return BlockPos.of(entradas.get(i).pos());
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof HeatSync h && Objects.equals(entradas, h.entradas);
    }

    @Override
    public int hashCode() {
        return Objects.hash(entradas);
    }
}
