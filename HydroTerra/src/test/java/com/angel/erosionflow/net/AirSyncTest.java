package com.angel.erosionflow.net;

import net.minecraft.network.FriendlyByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

public class AirSyncTest {

    @Test
    public void roundtrip_conservaEntradas() {
        // H6-F1: 9 gases (se añaden CO y polvo al final).
        int[] a = {500, 0, 0, 42, 0, 0, 7, 12, 30};
        int[] b = {0, 0, 0, 9000, 0, 0, 0, 0, 0};
        AirSync original = new AirSync(List.of(
                new AirSync.Entry(3, -7, a),
                new AirSync.Entry(0, 0, b)));

        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        original.encode(buf);
        AirSync decoded = new AirSync(buf);

        assertEquals(original.entries().size(), decoded.entries().size());
        assertArrayEquals(a, decoded.entries().get(0).values());
        assertArrayEquals(b, decoded.entries().get(1).values());
        assertEquals(3, decoded.entries().get(0).x());
        assertEquals(-7, decoded.entries().get(0).z());
    }

    @Test
    public void decode_paqueteLegadoDe7Gases_rellenaCeros() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeVarInt(1);
        buf.writeVarInt(2);
        buf.writeVarInt(3);
        buf.writeVarInt(7);
        for (int v : new int[]{100, 0, 0, 50, 0, 0, 9}) buf.writeVarInt(v);
        AirSync decoded = new AirSync(buf);
        int[] v = decoded.entries().get(0).values();
        assertEquals(9, v.length);
        assertEquals(100, v[0]);
        assertEquals(50, v[3]);
        assertEquals(9, v[6]);
        assertEquals(0, v[7]);
        assertEquals(0, v[8]);
    }

    @Test
    public void roundtrip_vacio() {
        AirSync original = new AirSync(List.of());

        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        original.encode(buf);

        assertTrue(new AirSync(buf).entries().isEmpty());
    }
}
