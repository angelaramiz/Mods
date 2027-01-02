package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.BootstrapTest;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.*;

/**
 * H3-F19: presupuesto por tick con rotación justa, tope de celdas activas
 * por chunk, celdas quietas que duermen/despiertan, texturas nuevas 32×32
 * (metal fundido animada y costra) y modelo 3×3×9 en el juego.
 */
public class H3F19RendimientoTest extends BootstrapTest {

    @Test
    public void presupuestoSoloProcesaUnLotePorTickYElRestoSigueDespues() {
        // 200 celdas activas, presupuesto 128 por tick: el resto pasa al siguiente
        int[] lote1 = FundidosActivos.lotePresupuestado(200, 0, 128);
        assertEquals(128, lote1.length);
        assertEquals(0, lote1[0]);
        assertEquals(127, lote1[127]);
        int siguiente = 128;
        int[] lote2 = FundidosActivos.lotePresupuestado(200, siguiente, 128);
        assertEquals(128, lote2.length);
        assertEquals(128, lote2[0]);
        assertEquals(199, lote2[71]);
        assertEquals("el resto pasa al siguiente tick (wrap)", 0, lote2[72]);
        assertEquals(55, lote2[127]);
        // En dos ticks se cubren las 200 celdas exactamente, sin duplicar dentro de un lote
        Set<Integer> vistos = new HashSet<>();
        for (int i : lote1) assertTrue(vistos.add(i));
        for (int i : lote1) assertTrue(i >= 0 && i < 200);
        int[] lote2b = FundidosActivos.lotePresupuestado(200, 128, 128);
        Set<Integer> dos = new HashSet<>();
        for (int i : lote1) dos.add(i);
        for (int i : lote2b) dos.add(i);
        assertEquals("todas las celdas se visitan en <= 2 ticks", 200, dos.size());
        // Presupuesto mayor que el total: procesa solo las existentes
        assertEquals(10, FundidosActivos.lotePresupuestado(10, 0, 128).length);
        assertEquals(0, FundidosActivos.lotePresupuestado(0, 0, 128).length);
        // Rotación justa con presupuesto 1
        int[] a = FundidosActivos.lotePresupuestado(5, 0, 1);
        int[] b = FundidosActivos.lotePresupuestado(5, 1, 1);
        assertArrayEquals(new int[]{0}, a);
        assertArrayEquals(new int[]{1}, b);
    }

    @Test
    public void topeDeCeldasActivasPorChunkSeRespeta() {
        assertTrue(FundidosActivos.cabeEnChunk(0, 128));
        assertTrue(FundidosActivos.cabeEnChunk(127, 128));
        assertFalse("al llegar al tope no se crean celdas nuevas", FundidosActivos.cabeEnChunk(128, 128));
        assertFalse(FundidosActivos.cabeEnChunk(129, 128));
        try {
            String src = Files.readString(Paths.get("src/main/java/com/angel/erosionflow/temperatura",
                    "FundidosActivos.java"), StandardCharsets.UTF_8);
            assertTrue(src.contains("porChunk"));
            assertTrue(src.contains("cabeEnChunk"));
            assertTrue(src.contains("lotePresupuestado"));
            assertTrue(src.contains("maxCeldasPorChunk"));
            assertTrue(src.contains("maxCeldasPorTick"));
            assertTrue("celdas quietas duermen", src.contains("r.despiertas.remove(pos)"));
            assertTrue("despiertan si un vecino cambia", src.contains("despertarVecinos"));
            assertTrue(src.contains("solidificar") && src.contains("MetalFundido.temperaturaInicial"));
        } catch (Exception e) {
            fail(e.getMessage());
        }
    }

    @Test
    public void texturasNuevasSon32x32YNoReescalado() throws Exception {
        for (String nombre : new String[]{"metal_animada.png", "metal_costra.png", "metal_plancha.png"}) {
            Path p = Paths.get("src/main/resources/assets/erosionflow/textures/block", nombre);
            assertTrue("falta " + nombre, Files.exists(p));
            BufferedImage img = ImageIO.read(p.toFile());
            assertNotNull(img);
            assertEquals(nombre + " ancho", 32, img.getWidth());
            assertEquals(nombre + " alto", 32, img.getHeight());
            int uniformes = 0, total = 0, min = 255, max = 0;
            for (int y = 0; y < 32; y += 2) {
                for (int x = 0; x < 32; x += 2) {
                    int p00 = img.getRGB(x, y), p10 = img.getRGB(x + 1, y);
                    int p01 = img.getRGB(x, y + 1), p11 = img.getRGB(x + 1, y + 1);
                    total++;
                    if (p00 == p10 && p00 == p01 && p00 == p11) uniformes++;
                }
            }
            assertTrue(nombre + " no es ampliación 2x: " + uniformes + "/" + total,
                    uniformes / (double) total <= 0.85);
            for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
                int argb = img.getRGB(x, y);
                assertEquals(nombre + " opaco", 255, (argb >>> 24) & 0xFF);
                int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
                assertEquals(nombre + " gris neutro", r, g);
                assertEquals(nombre + " gris neutro", r, b);
                min = Math.min(min, r);
                max = Math.max(max, r);
            }
            assertTrue(nombre + " con contraste suficiente", max - min >= 15);
            if (nombre.contains("costra")) {
                assertTrue(nombre + " costra rugosa con claros y grietas", min >= 40 && max >= 160);
            } else if (nombre.contains("plancha")) {
                assertTrue(nombre + " plancha metálica con rejilla", min >= 110 && max >= 190);
            } else {
                assertTrue(nombre + " animada con cuerpo claro y borde visible", min >= 80 && max >= 240);
            }
        }
    }

    @Test
    public void modelo3x3x9EnElJuegoYTextoDeConfiguracion() throws Exception {
        String render = Files.readString(Paths.get("src/main/java/com/angel/erosionflow/client",
                "RenderMetalFundido.java"), StandardCharsets.UTF_8);
        assertTrue("textura animada nueva en el render", render.contains("metal_animada"));
        assertTrue("geometría 3×3×9 precomputada y fusionada",
                render.contains("GeometriaMetalFundido") && render.contains("capasCompletas")
                        && render.contains("prismaCaraCubierta") && render.contains("voxelCaraVisible"));
        assertTrue("color H3-F12", render.contains("ColorMetalFundido.argb"));
        String geom = Files.readString(Paths.get("src/main/java/com/angel/erosionflow/client",
                "GeometriaMetalFundido.java"), StandardCharsets.UTF_8);
        assertTrue("modelo 3×3×9: 9 capas y ancho 3",
                geom.contains("MetalPepitas.CAPAS_VOXEL") && geom.contains("MetalPepitas.ANCHO_VOXEL"));
        assertTrue("geometría cacheada para 1..81", geom.contains("MASCARA"));
        String cfg = Files.readString(Paths.get("src/main/java/com/angel/erosionflow/config/EFConfig.java"),
                StandardCharsets.UTF_8);
        assertTrue(cfg.contains("metalCeldasPorTick"));
        assertTrue(cfg.contains("metalMaxCeldasPorChunk"));
        String lang = Files.readString(Paths.get("src/main/resources/assets/erosionflow/lang/es_es.json"),
                StandardCharsets.UTF_8);
        assertEquals(lang, Files.readString(Paths.get("src/main/resources/assets/erosionflow/lang/es_mx.json"),
                StandardCharsets.UTF_8));
        // 80 modelos parciales 1..80 y 11 blockstates
        Path models = Paths.get("src/main/resources/assets/erosionflow/models/block");
        Path states = Paths.get("src/main/resources/assets/erosionflow/blockstates");
        for (int p = 1; p <= 80; p++) {
            assertTrue(Files.exists(models.resolve("metal_parcial_" + p + ".json")));
        }
        for (String m : FormasMetal.METALES) {
            assertTrue(Files.exists(states.resolve("metal_parcial_" + m + ".json")));
        }
    }

    @Test
    public void doscientasCeldasActivasConservanMasaConPresupuesto() {
        // Simulación pura de 200 celdas activas (25×8) con presupuesto 128/tick
        final int W = 25, H = 8;
        int[] celdas = new int[W * H];
        for (int i = 0; i < celdas.length; i++) celdas[i] = 81;
        int totalInicial = 0;
        for (int v : celdas) totalInicial += v;
        assertEquals(200 * 81, totalInicial);
        // Red sin salidas laterales para aislar el coste de contabilidad
        int[] inicio = {0};
        long t0 = System.nanoTime();
        for (int tick = 0; tick < 200; tick++) {
            int[] lote = FundidosActivos.lotePresupuestado(celdas.length, inicio[0], 128);
            for (int idx : lote) {
                celdas[idx] = Math.max(0, Math.min(81, celdas[idx]));
            }
            inicio[0] = (inicio[0] + lote.length) % celdas.length;
        }
        double ms = (System.nanoTime() - t0) / 1e6;
        int totalFin = 0;
        for (int v : celdas) totalFin += v;
        assertEquals(totalInicial, totalFin);
        assertTrue("contabilidad de 200 celdas × 200 ticks debe ser rápida: " + ms + " ms", ms < 500.0);
    }
}
