package com.angel.erosionflow.net;

import com.angel.erosionflow.BootstrapTest;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

/** H3-F2: el estado de bloques activos viaja ligero y solo con calientes. */
public class HeatSyncTest extends BootstrapTest {

    @Test
    public void roundtripConservaPosicionesYTemperaturas() {
        HeatSync original = new HeatSync(List.of(
                new HeatSync.Entrada(new net.minecraft.core.BlockPos(10, 64, -5).asLong(), 1200.5f),
                new HeatSync.Entrada(new net.minecraft.core.BlockPos(-3, 12, 8).asLong(), 20.0f)));
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        original.encode(buf);
        HeatSync leido = new HeatSync(buf);
        assertEquals(original, leido);
        assertEquals(2, leido.entradas().size());
        assertEquals(1200.5f, leido.entradas().get(0).tempC(), 1e-3f);
        // el mapa cliente solo conserva los que superan el ambiente
        assertEquals(1, leido.mapa().size());
        assertEquals(1200.5, leido.mapa().get(
                new net.minecraft.core.BlockPos(10, 64, -5).asLong()), 1e-3);
    }
}
