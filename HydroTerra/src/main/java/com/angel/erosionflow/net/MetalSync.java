package com.angel.erosionflow.net;

import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

/**
 * H3-F15: instantánea servidor → cliente de las celdas activas de metal
 * fundido cercanas: cuenta en pepitas (1..81) y temperatura para dibujar el
 * modelo 3×3×9 y su brillo H3-F12/F14. Solo viajan celdas activas.
 */
public class MetalSync {
    public static final int MAX_ENTRADAS = 4096;

    public record Entrada(long pos, int pepitas, float tempC) {}

    private final List<Entrada> entradas;

    public MetalSync(List<Entrada> entradas) {
        this.entradas = List.copyOf(entradas == null ? List.of() : entradas);
    }

    public MetalSync(FriendlyByteBuf buf) {
        int n = Math.min(MAX_ENTRADAS, Math.max(0, buf.readVarInt()));
        List<Entrada> lista = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            lista.add(new Entrada(buf.readLong(), buf.readVarInt(), buf.readFloat()));
        }
        this.entradas = List.copyOf(lista);
    }

    public void encode(FriendlyByteBuf buf) {
        int n = Math.min(MAX_ENTRADAS, entradas.size());
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            Entrada e = entradas.get(i);
            buf.writeLong(e.pos());
            buf.writeVarInt(Math.max(0, Math.min(81, e.pepitas())));
            buf.writeFloat(e.tempC());
        }
    }

    public List<Entrada> entradas() {
        return entradas;
    }
}
