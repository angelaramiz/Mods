package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.*;

/** H3-F2: estados frío/tibio/caliente/al rojo/fundido, umbrales y claves. */
public class EstadoTermicoTest {

    private static Material mat(String id) {
        return Materiales.porId(id).orElseThrow();
    }

    @Test
    public void umbralesGenerales() {
        Material hierro = mat("iron");
        assertEquals(EstadoTermico.FRIO, ModeloTemperatura.estado(20, hierro));
        assertEquals(EstadoTermico.FRIO, ModeloTemperatura.estado(50, hierro));
        assertEquals(EstadoTermico.TIBIO, ModeloTemperatura.estado(50.1, hierro));
        assertEquals(EstadoTermico.TIBIO, ModeloTemperatura.estado(150, hierro));
        assertEquals(EstadoTermico.CALIENTE, ModeloTemperatura.estado(150.1, hierro));
        assertEquals(EstadoTermico.CALIENTE, ModeloTemperatura.estado(524.9, hierro));
        assertEquals(EstadoTermico.AL_ROJO, ModeloTemperatura.estado(525, hierro));
        assertEquals(EstadoTermico.AL_ROJO, ModeloTemperatura.estado(1537.9, hierro));
        assertEquals(EstadoTermico.FUNDIDO, ModeloTemperatura.estado(1538, hierro));
        assertEquals(EstadoTermico.FUNDIDO, ModeloTemperatura.estado(2000, hierro));
        // sin material también hay estados coherentes (sin punto de fusión conocido)
        assertEquals(EstadoTermico.AL_ROJO, ModeloTemperatura.estado(1120));
        assertEquals(EstadoTermico.AL_ROJO, ModeloTemperatura.estado(3550));
    }

    @Test
    public void metalesDeBajoPuntoDeFusionAjustanElRojo() {
        Material estaño = mat("tin");
        Material plomo = mat("lead");
        Material zinc = mat("zinc");
        assertTrue("estaño funde a 232: rojo antes de 232",
                ModeloTemperatura.umbralRojo(estaño) < 232 && ModeloTemperatura.umbralRojo(estaño) > 150);
        assertEquals(174.0, ModeloTemperatura.umbralRojo(estaño), 1e-6);
        assertEquals(EstadoTermico.CALIENTE, ModeloTemperatura.estado(173, estaño));
        assertEquals(EstadoTermico.AL_ROJO, ModeloTemperatura.estado(174, estaño));
        assertEquals(EstadoTermico.AL_ROJO, ModeloTemperatura.estado(231, estaño));
        assertEquals(EstadoTermico.FUNDIDO, ModeloTemperatura.estado(232, estaño));

        assertTrue(ModeloTemperatura.umbralRojo(plomo) < 327);
        assertEquals(EstadoTermico.AL_ROJO, ModeloTemperatura.estado(300, plomo));
        assertEquals(EstadoTermico.FUNDIDO, ModeloTemperatura.estado(327, plomo));

        assertTrue(ModeloTemperatura.umbralRojo(zinc) < 420);
        assertEquals(EstadoTermico.FUNDIDO, ModeloTemperatura.estado(420, zinc));
        // cobre: rojo genérico 525 y fundido 1085
        Material cobre = mat("copper");
        assertEquals(525.0, ModeloTemperatura.umbralRojo(cobre), 1e-6);
        assertEquals(EstadoTermico.AL_ROJO, ModeloTemperatura.estado(1084, cobre));
        assertEquals(EstadoTermico.FUNDIDO, ModeloTemperatura.estado(1085, cobre));
    }

    @Test
    public void aleacionesConRangoSeFundenAlCompletarElMaximo() {
        Material acero = mat("steel"); // 1370-1510
        assertEquals(EstadoTermico.AL_ROJO, ModeloTemperatura.estado(1509.9, acero));
        assertEquals(EstadoTermico.FUNDIDO, ModeloTemperatura.estado(1510, acero));
        Material bronce = mat("bronze"); // 913-1040
        assertEquals(EstadoTermico.AL_ROJO, ModeloTemperatura.estado(1000, bronce));
        assertEquals(EstadoTermico.FUNDIDO, ModeloTemperatura.estado(1040, bronce));
    }

    @Test
    public void clavesDeTraduccionUnicasYCadaEstadoTieneColor() {
        Set<String> claves = new HashSet<>();
        Set<Integer> colores = new HashSet<>();
        for (EstadoTermico e : EstadoTermico.values()) {
            assertTrue("clave duplicada " + e, claves.add(e.translationKey()));
            assertTrue(e.translationKey().startsWith("estado.erosionflow."));
            assertTrue("color duplicado " + e, colores.add(e.color()));
            assertEquals(e, EstadoTermico.porIndice(e.indice()));
        }
        assertEquals(5, claves.size());
        assertEquals(EstadoTermico.FRIO, EstadoTermico.porIndice(-1));
        assertEquals(EstadoTermico.FRIO, EstadoTermico.porIndice(99));
    }

    @Test
    public void formateoConMilesYLineaSugerida() {
        assertEquals("1,120", ModeloTemperatura.formatearCelsius(1120.0));
        assertEquals("20", ModeloTemperatura.formatearCelsius(20.4));
        assertEquals("1,500", ModeloTemperatura.formatearCelsius(1500));
        // la construcción de Component no necesita traducciones cargadas
        var linea = FormatoTemperatura.linea(1120, mat("iron"));
        assertNotNull(linea);
        assertEquals(EstadoTermico.AL_ROJO, ModeloTemperatura.estado(1120, mat("iron")));
    }
}
