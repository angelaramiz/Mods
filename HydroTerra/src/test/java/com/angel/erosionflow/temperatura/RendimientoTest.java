package com.angel.erosionflow.temperatura;

import org.junit.Test;

import static org.junit.Assert.*;

/** H3-F10: solo activos en el registro, descarga/carga por chunk y persistencia. */
public class RendimientoTest {

    @Test
    public void descargarChunkSacaDelRegistroActivoYAlCargarRestauraSoloActivos() {
        MapaCalor mapa = new MapaCalor();
        long ahora = 100;
        net.minecraft.core.BlockPos caliente = new net.minecraft.core.BlockPos(5, 64, 5);
        net.minecraft.core.BlockPos caliente2 = new net.minecraft.core.BlockPos(6, 64, 5);
        net.minecraft.core.BlockPos otroChunk = new net.minecraft.core.BlockPos(40, 64, 40);
        mapa.setTemperatura(caliente, 800, ahora, "iron", 1296.0);
        mapa.setTemperatura(caliente2, 900, ahora, "copper", 1296.0);
        mapa.setTemperatura(otroChunk, 700, ahora, "gold", 1296.0);
        assertEquals(3, mapa.tamano());

        net.minecraft.world.level.ChunkPos cp = new net.minecraft.world.level.ChunkPos(0, 0);
        mapa.descargarChunk(cp);
        assertEquals("solo queda el chunk cargado", 1, mapa.tamano());
        assertEquals("los 2 activos del chunk descargado pasan a inactivos", 2, mapa.tamanoInactivas());
        assertTrue(mapa.posicionesEnChunk(cp).isEmpty());
        assertTrue(mapa.contiene(otroChunk));

        // Persistencia: activos e inactivos sobreviven a guardar/cargar
        var tag = mapa.save(new net.minecraft.nbt.CompoundTag());
        MapaCalor cargado = MapaCalor.load(tag);
        assertEquals(1, cargado.tamano());
        assertEquals(2, cargado.tamanoInactivas());
        assertTrue(cargado.contiene(otroChunk));

        // Al cargar el chunk, los aún calientes se restauran; los que ya enfriaron no
        cargado.descargarChunk(cp); // asegurar que están inactivos
        // avanzar mucho tiempo: ambos enfriarían; cargar con tiempo corto restaura
        cargado.cargarChunk(cp, ahora + 10, 1.0);
        assertEquals(3, cargado.tamano());
        assertEquals(0, cargado.tamanoInactivas());
        assertTrue(cargado.contiene(caliente));
        assertTrue(cargado.contiene(caliente2));

        // con tiempo enorme ya están fríos -> no se restauran
        cargado.descargarChunk(cp);
        cargado.cargarChunk(cp, ahora + 10_000_000L, 1.0);
        assertFalse(cargado.contiene(caliente));
        assertFalse(cargado.contiene(caliente2));
        assertEquals(1, cargado.tamano());
        assertEquals(0, cargado.tamanoInactivas());
    }

    @Test
    public void registroActivoSoloContieneCalientesYSeEliminaAlEnfriar() {
        MapaCalor mapa = new MapaCalor();
        long ahora = 0;
        net.minecraft.core.BlockPos frio = new net.minecraft.core.BlockPos(1, 2, 3);
        mapa.setTemperatura(frio, 20, ahora, "iron", 1296.0);
        assertEquals(0, mapa.tamano());
        mapa.setTemperatura(frio, 21, ahora, "iron", 1296.0);
        assertEquals(1, mapa.tamano());
        mapa.eliminarPorClave(frio.asLong());
        assertEquals(0, mapa.tamano());
        mapa.setTemperatura(frio, 600, ahora, "iron", 1296.0);
        mapa.eliminarFrias(ahora + 10_000_000L, 1.0);
        assertEquals("al volver al ambiente sale del registro activo", 0, mapa.tamano());
    }
}
