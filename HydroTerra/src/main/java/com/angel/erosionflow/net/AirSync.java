package com.angel.erosionflow.net;

import com.angel.erosionflow.atmos.AtmosGas;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

/**
 * Niveles de gas alrededor del jugador (servidor → cliente).
 *
 * <p>Solo datos, sin referencias a cliente: esta clase se carga también en
 * servidor dedicado. El manejo en cliente vive en
 * {@code ClientAirCache} (vía {@code DistExecutor} en {@link Net}).</p>
 */
public class AirSync {
    /** Los 7 niveles en orden de {@link AtmosGas#index}. */
    public record Entry(int x, int z, int[] values) {}

    private final List<Entry> entries;

    public AirSync(List<Entry> entries) {
        this.entries = List.copyOf(entries);
    }

    public AirSync(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        List<Entry> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            int x = buf.readVarInt();
            int z = buf.readVarInt();
            int gases = buf.readVarInt();
            int[] v = new int[gases];
            for (int g = 0; v.length == AtmosGas.values().length && g < gases; g++) {
                v[g] = buf.readVarInt();
            }
            list.add(new Entry(x, z, v));
        }
        this.entries = List.copyOf(list);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(entries.size());
        for (Entry e : entries) {
            buf.writeVarInt(e.x());
            buf.writeVarInt(e.z());
            buf.writeVarInt(e.values().length);
            for (int v : e.values()) buf.writeVarInt(v);
        }
    }

    public List<Entry> entries() {
        return entries;
    }
}
