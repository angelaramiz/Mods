package com.angel.erosionflow.atmos;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import org.junit.Test;

import static org.junit.Assert.*;

/** H6-F1: registro activo de emisores (sin duplicar, se limpia por chunk). */
public class RegistroEmisoresTest {

    @Test
    public void registrar_esIdempotenteYNoDuplicaUnaQuema() {
        var reg = new RegistroEmisores.RegistroActivos();
        ChunkPos chunk = new ChunkPos(2, -3);
        BlockPos pos = new BlockPos(35, 100, -40);
        assertTrue(reg.registrar(chunk, pos));
        assertFalse("registrar dos veces no duplica el emisor", reg.registrar(chunk, pos));
        assertEquals(1, reg.total());
        assertEquals(1, reg.chunksConActivos());
        assertEquals(1, reg.activosEnChunk(chunk).size());
        assertTrue(reg.tieneActivos(chunk));
        assertTrue(reg.contiene(chunk, pos));
    }

    @Test
    public void retirar_apagadoDejaDeProcesarse() {
        var reg = new RegistroEmisores.RegistroActivos();
        ChunkPos chunk = new ChunkPos(0, 0);
        BlockPos pos = new BlockPos(1, 64, 1);
        reg.registrar(chunk, pos);
        assertTrue(reg.retirar(chunk, pos));
        assertFalse(reg.retirar(chunk, pos));
        assertEquals(0, reg.total());
        assertFalse(reg.tieneActivos(chunk));
        assertEquals(0, reg.chunksConActivos());
    }

    @Test
    public void limpiarChunk_alDescargarElChunk() {
        var reg = new RegistroEmisores.RegistroActivos();
        ChunkPos a = new ChunkPos(1, 1);
        ChunkPos b = new ChunkPos(1, 2);
        reg.registrar(a, new BlockPos(16, 64, 16));
        reg.registrar(a, new BlockPos(17, 64, 16));
        reg.registrar(b, new BlockPos(16, 64, 32));
        assertEquals(2, reg.limpiarChunk(a));
        assertEquals(0, reg.activosEnChunk(a).size());
        assertEquals(1, reg.total());
        assertEquals(1, reg.chunksConActivos());
        assertTrue(reg.tieneActivos(b));
    }
}
