package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.Assert.*;

/** H3-F5: estados visuales, capa emisiva y daño por rango de temperatura. */
public class CalorMetalTest {

    private static final Path TEXTURAS = Paths.get("src", "main", "resources", "assets", "erosionflow", "textures", "block");

    @Test
    public void capasEmisivasExistenYSon32x32() throws Exception {
        String ref = CalorMetal.CAPA_UNIFORME;
        String ruta = ref.substring(ref.indexOf(':') + 1);
        Path png = Paths.get("src", "main", "resources", "assets", "erosionflow").resolve(ruta);
        assertTrue("falta capa emisiva " + png, Files.exists(png));
        var img = ImageIO.read(png.toFile());
        assertNotNull(img);
        assertEquals(32, img.getWidth());
        assertEquals(32, img.getHeight());
        assertEquals("frío no lleva capa (no crea datos en bloques fríos)",
                "", CalorMetal.capaParaEstado(EstadoTermico.FRIO));
        Material hierro = Materiales.porId("iron").orElseThrow();
        // H3-F12: una sola capa continua; antes de 500 °C no hay brillo
        assertEquals("", CalorMetal.capaPara(100, hierro));
        assertEquals("", CalorMetal.capaPara(300, hierro));
        assertEquals("", CalorMetal.capaPara(500, hierro));
        assertEquals(CalorMetal.CAPA_UNIFORME, CalorMetal.capaPara(550, hierro));
        assertEquals(CalorMetal.CAPA_UNIFORME, CalorMetal.capaPara(1120, hierro));
        assertEquals(CalorMetal.CAPA_UNIFORME, CalorMetal.capaPara(1500, hierro));
        assertTrue(CalorMetal.esBloqueMetal("erosionflow:copper_frame"));
    }

    @Test
    public void bloquesDeMetalAsociadosEnH1() {
        assertTrue(CalorMetal.esBloqueMetal("minecraft:iron_block"));
        assertTrue(CalorMetal.esBloqueMetal("minecraft:copper_block"));
        assertTrue(CalorMetal.esBloqueMetal("minecraft:gold_block"));
        assertTrue(CalorMetal.esBloqueMetal("erosionflow:tin_block"));
        assertTrue(CalorMetal.esBloqueMetal("erosionflow:bronze_block"));
        assertFalse(CalorMetal.esBloqueMetal("minecraft:iron_ingot"));
        assertFalse(CalorMetal.esBloqueMetal("erosionflow:iron_powder"));
        assertFalse(CalorMetal.esBloqueMetal("minecraft:stone"));
    }

    @Test
    public void danioCrecientePorTemperaturaSinDanoAMenosDe50() {
        Material hierro = Materiales.porId("iron").orElseThrow();
        assertEquals(0.0, CalorMetal.danioPorIntervalo(20, hierro, false, false), 1e-9);
        assertEquals(0.0, CalorMetal.danioPorIntervalo(50, hierro, false, false), 1e-9);
        double tibio = CalorMetal.danioPorIntervalo(100, hierro, false, false);
        double caliente = CalorMetal.danioPorIntervalo(300, hierro, false, false);
        double rojo = CalorMetal.danioPorIntervalo(1120, hierro, false, false);
        double fundido = CalorMetal.danioPorIntervalo(1600, hierro, false, false);
        assertTrue(tibio > 0);
        assertTrue(caliente > tibio);
        assertTrue(rojo > caliente);
        assertTrue(fundido > rojo);
        assertEquals(1.0, tibio, 1e-9);
        assertEquals(2.0, caliente, 1e-9);
        assertEquals(4.0, rojo, 1e-9);
        assertEquals(6.0, fundido, 1e-9);
    }

    @Test
    public void creativoOInmuneAlFuegoNoRecibenDano() {
        Material hierro = Materiales.porId("iron").orElseThrow();
        assertEquals(0.0, CalorMetal.danioPorIntervalo(1500, hierro, true, false), 1e-9);
        assertEquals(0.0, CalorMetal.danioPorIntervalo(1500, hierro, false, true), 1e-9);
        assertEquals(0.0, CalorMetal.danioPorIntervalo(1500, hierro, true, true), 1e-9);
    }

    @Test
    public void bloqueDeMetalJuntoALavaSeCalientaYVuelveAFrioAlQuitarLava() {
        // simulación pura con el mapa disperso: 1200 -> estado al rojo; al enfriarse vuelve a frío y se elimina
        Material hierro = Materiales.porId("iron").orElseThrow();
        MapaCalor mapa = new MapaCalor();
        net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(1, 64, 1);
        mapa.setTemperatura(pos, 1200, 10, "iron", 1296.0);
        double t = mapa.getTemperatura(pos, 10, 1.0);
        assertEquals(EstadoTermico.AL_ROJO, ModeloTemperatura.estado(t, hierro));
        assertNotEquals("", CalorMetal.capaPara(t, hierro));
        // sin la lava, se enfría de forma analítica hasta el ambiente y sale del registro
        mapa.eliminarFrias(10 + 10_000_000L, 1.0);
        assertEquals(0, mapa.tamano());
        double frio = mapa.getTemperatura(pos, 10 + 10_000_000L, 1.0);
        assertEquals(EstadoTermico.FRIO, ModeloTemperatura.estado(frio, hierro));
        assertEquals("", CalorMetal.capaPara(frio, hierro));
    }
}
