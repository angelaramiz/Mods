package com.angel.erosionflow.net;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.Test;

import static org.junit.Assert.*;

public class PanelSyncTest {

    @Test
    public void roundtrip_conservaIdYDatos() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Formed", true);
        tag.putInt("Tier", 2);
        tag.putString("Module", "erosionflow:scaffold_washer");
        PanelSync original = new PanelSync(7, tag);

        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        original.encode(buf);
        PanelSync decoded = new PanelSync(buf);

        assertEquals(7, decoded.containerId());
        assertTrue(decoded.data().getBoolean("Formed"));
        assertEquals(2, decoded.data().getInt("Tier"));
        assertEquals("erosionflow:scaffold_washer", decoded.data().getString("Module"));
    }

    @Test
    public void copia_defensiva() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Tier", 1);
        PanelSync msg = new PanelSync(3, tag);
        tag.putInt("Tier", 9);
        assertEquals(1, msg.data().getInt("Tier"));
    }
}
