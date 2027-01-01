package com.angel.erosionflow.temperatura;

import org.junit.Test;

import static org.junit.Assert.*;

/** H3-F4: límites, muros y eliminación de activos al enfriarse. */
public class MotorCalorTest {

    @Test
    public void soloMaterialesConAsociacionOSonRelevantes() {
        // prueba pura de los límites de parámetros del motor
        TransferenciaTermica.Parametros p = TransferenciaTermica.Parametros.POR_DEFECTO.seguros();
        assertEquals(3, p.radioRadiacion());
        assertEquals(2, p.saltosConduccion());
        assertEquals(10, p.intervaloTicks());
        assertTrue(p.coeficienteConduccion() > 0 && p.coeficienteConduccion() <= 0.25);
    }

    @Test
    public void mapaCalorEliminaEntradaAlEnfriarseYNoEsRejillaDeChunk() {
        MapaCalor mapa = new MapaCalor();
        long ahora = 100;
        net.minecraft.core.BlockPos p = new net.minecraft.core.BlockPos(5, 70, 5);
        mapa.setTemperatura(p, 300.0, ahora, "iron", 1296.0);
        assertTrue(mapa.contiene(p));
        assertEquals(1, mapa.tamano());
        // entradas en otro chunk no se tocan entre sí
        net.minecraft.core.BlockPos q = new net.minecraft.core.BlockPos(40, 70, 40);
        mapa.setTemperatura(q, 300.0, ahora, "copper", 1296.0);
        assertEquals(2, mapa.tamano());
        assertEquals(1, mapa.posicionesEnChunk(new net.minecraft.world.level.ChunkPos(0, 0)).size());
        // un bloque vecino frío nunca se registra
        mapa.setTemperatura(p.east(), 20.0, ahora, "iron", 1296.0);
        assertFalse(mapa.contiene(p.east()));
        // al enfriarse desaparece del registro activo
        mapa.eliminarFrias(ahora + 10_000_000L, 1.0);
        assertEquals(0, mapa.tamano());
        assertTrue(mapa.posicionesEnChunk(new net.minecraft.world.level.ChunkPos(0, 0)).isEmpty());
    }

    @Test
    public void murosYSaltosDeConduccionAcotados() {
        // la radiación con muro es cero y respeta radio máximo configurable
        assertEquals(0.0, TransferenciaTermica.transferenciaRadiacion(1000, 20, 1, true), 1e-12);
        assertEquals(0.0, TransferenciaTermica.transferenciaRadiacion(1000, 20, 4, false), 1e-12);
        // parámetros: saltos de conducción configurables y saneados
        TransferenciaTermica.Parametros p = new TransferenciaTermica.Parametros(2, 1, 20, 0.001, 0.01, 2500).seguros();
        assertEquals(2, p.radioRadiacion());
        assertEquals(1, p.saltosConduccion());
        assertEquals(20, p.intervaloTicks());
    }
}
