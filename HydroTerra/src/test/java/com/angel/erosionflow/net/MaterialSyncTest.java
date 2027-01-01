package com.angel.erosionflow.net;

import com.angel.erosionflow.materiales.CargadorMateriales;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.materiales.TablaMateriales;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.After;
import org.junit.Test;

import java.util.Optional;

import static org.junit.Assert.*;

/** H1-F4: la tabla de materiales viaja completa al cliente por MaterialSync. */
public class MaterialSyncTest {

    @After
    public void restaurar() {
        Materiales.reiniciarActiva();
    }

    @Test
    public void roundtripConservaLaTablaCompleta() {
        MaterialSync original = new MaterialSync(Materiales.jsonActivo());

        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        original.encode(buf);
        MaterialSync decodificado = new MaterialSync(buf);

        assertEquals(original.json(), decodificado.json());
        assertEquals(original, decodificado);
        Optional<TablaMateriales> tabla = CargadorMateriales.deserializar(decodificado.json());
        assertTrue("el JSON recibido debe ser una tabla válida", tabla.isPresent());
        assertEquals(Materiales.tablaActiva(), tabla.get());
        assertEquals(16, tabla.get().tamano());
        assertEquals(1538.0, tabla.get().porId("iron").orElseThrow().fusionC(), 0.0);
    }

    @Test
    public void roundtripConTablaVacia() {
        MaterialSync original = new MaterialSync("");
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        original.encode(buf);
        MaterialSync decodificado = new MaterialSync(buf);
        assertEquals("{}", decodificado.json());
    }

    @Test
    public void roundtripConTablaAjustada() {
        String json = CargadorMateriales.serializar(Materiales.tablaPorDefecto())
                .replace("\"puntoFusionC\":1538.0", "\"puntoFusionC\":1666.0")
                .replace("\"puntoFusionMaxC\":1538.0", "\"puntoFusionMaxC\":1666.0");
        MaterialSync original = new MaterialSync(json);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        original.encode(buf);
        MaterialSync decodificado = new MaterialSync(buf);
        Optional<TablaMateriales> tabla = CargadorMateriales.deserializar(decodificado.json());
        assertTrue(tabla.isPresent());
        assertEquals(1666.0, tabla.get().porId("iron").orElseThrow().fusionC(), 0.0);
    }
}
