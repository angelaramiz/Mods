package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.materiales.TipoMaterial;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/** H3-F12: escala continua de brillo térmico, nombres, comandos y textos. */
public class BrilloTermicoTest {

    private static final Path LANG = Paths.get("src", "main", "resources", "assets", "erosionflow", "lang");

    private static Material mat(String id) {
        return Materiales.porId(id).orElseThrow();
    }

    @Test
    public void cadaPuntoExactoDeLaTabla() {
        Material hierro = mat("iron");
        double[][] esperado = {
                {400, 122, 16, 8, 0},
                {500, 122, 16, 8, 0},
                {525, 122, 16, 8, 15},
                {550, 156, 24, 13, 31},
                {600, 184, 33, 18, 46},
                {650, 204, 43, 20, 64},
                {700, 220, 55, 23, 82},
                {750, 231, 69, 25, 99},
                {800, 240, 83, 28, 115},
                {850, 247, 99, 32, 130},
                {900, 252, 114, 36, 143},
                {950, 255, 129, 40, 156},
                {1000, 255, 145, 48, 168},
                {1050, 255, 161, 55, 179},
                {1100, 255, 179, 66, 189},
                {1200, 255, 202, 92, 201},
                {1300, 255, 227, 156, 212},
                {1350, 255, 235, 178, 217},
                {1450, 255, 245, 215, 224},
                {1500, 255, 249, 233, 230},
                {1538, 255, 252, 244, 232},
        };
        assertEquals(esperado.length, EscalaBrilloTermico.tabla().size());
        for (double[] e : esperado) {
            var m = EscalaBrilloTermico.muestraEnTabla(e[0]);
            assertEquals("r@" + e[0], (int) e[1], m.r());
            assertEquals("g@" + e[0], (int) e[2], m.g());
            assertEquals("b@" + e[0], (int) e[3], m.b());
            assertEquals("a@" + e[0], (int) e[4], m.alfa());
            var mHierro = EscalaBrilloTermico.muestra(e[0], hierro);
            assertEquals("hierro real@" + e[0], m, mHierro);
        }
    }

    @Test
    public void alfaCeroEnVeinteCuatrocientosYQuinientos() {
        Material hierro = mat("iron");
        Material acero = mat("steel");
        for (double t : new double[]{20, 50, 150, 300, 400, 499.9, 500}) {
            assertEquals("alfa 0 a " + t, 0, EscalaBrilloTermico.muestra(t, hierro).alfa());
            assertEquals("alfa 0 acero a " + t, 0, EscalaBrilloTermico.muestra(t, acero).alfa());
            assertEquals(0, EscalaBrilloTermico.argb(t, hierro));
            assertEquals("sin tinte de ítem a " + t, 0, EscalaBrilloTermico.tinteItemRgb(t, hierro));
        }
    }

    @Test
    public void interpolacionLinealEnPuntosIntermedios() {
        // 575 está a mitad entre 550 (156,24,13,31) y 600 (184,33,18,46)
        var m = EscalaBrilloTermico.muestra(575, mat("iron"));
        assertEquals(170, m.r());
        assertEquals(29, m.g());
        assertEquals(16, m.b());
        assertEquals(39, m.alfa());
        // 1250 entre 1200 (255,202,92,201) y 1300 (255,227,156,212)
        var m2 = EscalaBrilloTermico.muestra(1250, mat("iron"));
        assertEquals(255, m2.r());
        assertEquals(215, m2.g());
        assertEquals(124, m2.b());
        assertEquals(207, m2.alfa());
        // 1538 exacto y más allá limitado a la fusión del hierro
        var m3 = EscalaBrilloTermico.muestra(1538, mat("iron"));
        assertEquals(255, m3.r());
        assertEquals(252, m3.g());
        assertEquals(244, m3.b());
        assertEquals(232, m3.alfa());
        assertEquals(m3, EscalaBrilloTermico.muestra(2000, mat("iron")));
        assertEquals(m3, EscalaBrilloTermico.muestraEnTabla(9999));
    }

    @Test
    public void alfaMonotonoYContinuo() {
        Material hierro = mat("iron");
        int anterior = 0;
        double tempAnterior = 0;
        for (double t = 0; t <= 1600; t += 0.5) {
            int a = EscalaBrilloTermico.muestra(t, hierro).alfa();
            assertTrue("alfa no monótono en " + t, a >= anterior);
            assertTrue("salto grande en " + t + " (" + anterior + "->" + a + ")",
                    a - anterior <= 2);
            anterior = a;
            tempAnterior = t;
        }
        assertTrue(tempAnterior >= 1600);
        // Cruce de 500 y 525 sin escalón
        int a499 = EscalaBrilloTermico.muestra(499.9, hierro).alfa();
        int a501 = EscalaBrilloTermico.muestra(501.0, hierro).alfa();
        assertTrue(a501 - a499 <= 1);
        int a524 = EscalaBrilloTermico.muestra(524.9, hierro).alfa();
        int a525 = EscalaBrilloTermico.muestra(525.0, hierro).alfa();
        assertTrue(Math.abs(a525 - a524) <= 1);
        // Brillo fuerte casi blanco cerca de la fusión
        var cerca = EscalaBrilloTermico.muestra(1500, hierro);
        assertTrue(cerca.alfa() >= 220);
        assertTrue(cerca.r() >= 245 && cerca.g() >= 240 && cerca.b() >= 225);
    }

    @Test
    public void aceroUsaLaTablaReal() {
        Material acero = mat("steel");
        assertTrue(EscalaBrilloTermico.usaTablaReal(acero));
        assertFalse(EscalaBrilloTermico.esEscalado(acero));
        for (double t : new double[]{525, 600, 750, 900, 1100, 1300, 1500}) {
            assertEquals(EscalaBrilloTermico.muestraEnTabla(t),
                    EscalaBrilloTermico.muestra(t, acero));
            assertEquals(EscalaBrilloTermico.tramoEnTabla(t),
                    EscalaBrilloTermico.tramo(t, acero));
        }
        assertEquals(EscalaBrilloTermico.Tramo.ROJO_CEREZA,
                EscalaBrilloTermico.tramo(700, acero));
        assertEquals(EscalaBrilloTermico.Tramo.BLANCO,
                EscalaBrilloTermico.tramo(1510, acero));
        assertEquals(EscalaBrilloTermico.muestra(1538, mat("iron")),
                EscalaBrilloTermico.muestra(1700, acero));
    }

    @Test
    public void otrosMetalesEscalanASuPropiaFusion() {
        Material cobre = mat("copper"); // M=1085 > 700 => S=500
        assertEquals(500.0, EscalaBrilloTermico.inicioEscala(cobre.fusionMaxC()), 1e-9);
        assertEquals(0, EscalaBrilloTermico.muestra(500, cobre).alfa());
        double teqCobre600 = 500.0 + (600.0 - 500.0) / (1085.0 - 500.0) * (1538.0 - 500.0);
        assertEquals(teqCobre600, EscalaBrilloTermico.temperaturaEquivalente(600, cobre), 1e-9);
        assertEquals(EscalaBrilloTermico.muestraEnTabla(teqCobre600),
                EscalaBrilloTermico.muestra(600, cobre));
        assertEquals(EscalaBrilloTermico.Tramo.ROJO_OSCURO,
                EscalaBrilloTermico.tramo(600, cobre));
        assertEquals(0, EscalaBrilloTermico.muestra(500, cobre).alfa());
        assertTrue(EscalaBrilloTermico.muestra(501, cobre).alfa() > 0);
        double umbralCobre = EscalaBrilloTermico.umbralVisible(cobre.fusionMaxC(), true);
        assertEquals(15, EscalaBrilloTermico.muestra(umbralCobre, cobre).alfa());
        assertTrue(EscalaBrilloTermico.muestra(umbralCobre + 0.1, cobre).alfa() >= 15);
        assertEquals(EscalaBrilloTermico.muestraEnTabla(1538),
                EscalaBrilloTermico.muestra(1085, cobre));

        Material aluminio = mat("aluminum"); // M=660 => S=495
        assertEquals(495.0, EscalaBrilloTermico.inicioEscala(aluminio.fusionMaxC()), 1e-9);
        assertEquals(0, EscalaBrilloTermico.muestra(495, aluminio).alfa());
        double teqAl500 = 500.0 + (500.0 - 495.0) / (660.0 - 495.0) * (1538.0 - 500.0);
        assertEquals(EscalaBrilloTermico.muestraEnTabla(teqAl500),
                EscalaBrilloTermico.muestra(500, aluminio));
        assertEquals(EscalaBrilloTermico.Tramo.ROJO_INCIPIENTE,
                EscalaBrilloTermico.tramo(500, aluminio));

        Material estano = mat("tin"); // M=232 => S=174
        assertEquals(174.0, EscalaBrilloTermico.inicioEscala(estano.fusionMaxC()), 1e-9);
        assertEquals(0, EscalaBrilloTermico.muestra(174, estano).alfa());
        assertTrue(EscalaBrilloTermico.muestra(176, estano).alfa() > 0);
        assertEquals(EscalaBrilloTermico.Tramo.CALIENTE,
                EscalaBrilloTermico.tramo(174, estano));

        Material plomo = mat("lead"); // M=327 => S=245.25
        assertEquals(245.25, EscalaBrilloTermico.inicioEscala(plomo.fusionMaxC()), 1e-9);
        assertEquals(0, EscalaBrilloTermico.muestra(245.25, plomo).alfa());
        assertTrue(EscalaBrilloTermico.muestra(250, plomo).alfa() > 0);
        double teqPb = 500.0 + (250.0 - 245.25) / (327.0 - 245.25) * (1538.0 - 500.0);
        assertEquals(EscalaBrilloTermico.muestraEnTabla(teqPb),
                EscalaBrilloTermico.muestra(250, plomo));

        Material zinc = mat("zinc"); // M=420 => S=315
        assertEquals(315.0, EscalaBrilloTermico.inicioEscala(zinc.fusionMaxC()), 1e-9);
        Material oro = mat("gold"); // M=1064 > 700 => S=500
        assertEquals(500.0, EscalaBrilloTermico.inicioEscala(oro.fusionMaxC()), 1e-9);
    }

    @Test
    public void metalesConFusionInvalidaOMuyBajaNoRompen() {
        assertEquals(151.0, EscalaBrilloTermico.inicioEscala(80.0), 1e-9);
        assertEquals(500.0, EscalaBrilloTermico.inicioEscala(0.0), 1e-9);
        assertEquals(500.0, EscalaBrilloTermico.inicioEscala(Double.NaN), 1e-9);
        Material raro = new Material("raro", "Raro", 80, 80, 0.5, 1.0, 1.0,
                TipoMaterial.METAL_ELABORADO, false, false, "prueba");
        assertTrue(EscalaBrilloTermico.esEscalado(raro));
        assertEquals(0, EscalaBrilloTermico.muestra(20, raro).alfa());
        assertEquals(0, EscalaBrilloTermico.muestra(151, raro).alfa());
        assertTrue(Double.isFinite(EscalaBrilloTermico.temperaturaEquivalente(200, raro)));
        assertTrue(EscalaBrilloTermico.argb(200, raro) != 0);
        assertTrue(Double.isFinite(EscalaBrilloTermico.temperaturaEquivalente(Double.NaN, raro)));
        Material invalido = new Material("invalido", "Inválido", 0, 0, 0.5, 1.0, 1.0,
                TipoMaterial.METAL_ELABORADO, false, false, "prueba");
        assertEquals(700.0, EscalaBrilloTermico.temperaturaEquivalente(700, invalido), 1e-9);
    }

    @Test
    public void nombresEnCadaLimite() {
        assertEquals(EscalaBrilloTermico.Tramo.FRIO, EscalaBrilloTermico.tramo(20, null));
        assertEquals(EscalaBrilloTermico.Tramo.FRIO, EscalaBrilloTermico.tramo(50, null));
        assertEquals(EscalaBrilloTermico.Tramo.TIBIO, EscalaBrilloTermico.tramo(50.1, null));
        assertEquals(EscalaBrilloTermico.Tramo.TIBIO, EscalaBrilloTermico.tramo(150, null));
        assertEquals(EscalaBrilloTermico.Tramo.CALIENTE, EscalaBrilloTermico.tramo(150.1, null));
        assertEquals(EscalaBrilloTermico.Tramo.CALIENTE, EscalaBrilloTermico.tramo(524.9, null));
        assertEquals(EscalaBrilloTermico.Tramo.ROJO_INCIPIENTE, EscalaBrilloTermico.tramo(525, null));
        assertEquals(EscalaBrilloTermico.Tramo.ROJO_INCIPIENTE, EscalaBrilloTermico.tramo(549.9, null));
        assertEquals(EscalaBrilloTermico.Tramo.ROJO_OSCURO, EscalaBrilloTermico.tramo(550, null));
        assertEquals(EscalaBrilloTermico.Tramo.ROJO_OSCURO, EscalaBrilloTermico.tramo(699.9, null));
        assertEquals(EscalaBrilloTermico.Tramo.ROJO_CEREZA, EscalaBrilloTermico.tramo(700, null));
        assertEquals(EscalaBrilloTermico.Tramo.ROJO_CEREZA, EscalaBrilloTermico.tramo(799.9, null));
        assertEquals(EscalaBrilloTermico.Tramo.ROJO_CEREZA_VIVO, EscalaBrilloTermico.tramo(800, null));
        assertEquals(EscalaBrilloTermico.Tramo.ROJO_CEREZA_VIVO, EscalaBrilloTermico.tramo(949.9, null));
        assertEquals(EscalaBrilloTermico.Tramo.NARANJA, EscalaBrilloTermico.tramo(950, null));
        assertEquals(EscalaBrilloTermico.Tramo.NARANJA, EscalaBrilloTermico.tramo(1099.9, null));
        assertEquals(EscalaBrilloTermico.Tramo.AMARILLO, EscalaBrilloTermico.tramo(1100, null));
        assertEquals(EscalaBrilloTermico.Tramo.AMARILLO, EscalaBrilloTermico.tramo(1299.9, null));
        assertEquals(EscalaBrilloTermico.Tramo.BLANCO_CALIDO, EscalaBrilloTermico.tramo(1300, null));
        assertEquals(EscalaBrilloTermico.Tramo.BLANCO_CALIDO, EscalaBrilloTermico.tramo(1449.9, null));
        assertEquals(EscalaBrilloTermico.Tramo.BLANCO, EscalaBrilloTermico.tramo(1450, null));
        assertEquals(EscalaBrilloTermico.Tramo.BLANCO, EscalaBrilloTermico.tramo(1538, null));
        assertEquals(EscalaBrilloTermico.Tramo.BLANCO, EscalaBrilloTermico.tramo(3550, null));
        // Mismo comportamiento con hierro real
        Material hierro = mat("iron");
        assertEquals(EscalaBrilloTermico.Tramo.ROJO_INCIPIENTE, EscalaBrilloTermico.tramo(525, hierro));
        assertEquals(EscalaBrilloTermico.Tramo.BLANCO, EscalaBrilloTermico.tramo(1450, hierro));
    }

    @Test
    public void nombresDeMetalEscaladoUsanElMismoTeq() {
        Material cobre = mat("copper");
        assertEquals(EscalaBrilloTermico.Tramo.CALIENTE, EscalaBrilloTermico.tramo(400, cobre));
        assertEquals(EscalaBrilloTermico.Tramo.ROJO_INCIPIENTE, EscalaBrilloTermico.tramo(515, cobre));
        assertEquals(EscalaBrilloTermico.Tramo.ROJO_OSCURO, EscalaBrilloTermico.tramo(600, cobre));
        assertEquals(EscalaBrilloTermico.Tramo.NARANJA, EscalaBrilloTermico.tramo(800, cobre));
        assertEquals(EscalaBrilloTermico.Tramo.BLANCO, EscalaBrilloTermico.tramo(1085, cobre));
        // El tramo coincide con el color que se dibuja a esa temperatura
        double teq = EscalaBrilloTermico.temperaturaEquivalente(800, cobre);
        assertEquals(EscalaBrilloTermico.tramoEnTabla(teq), EscalaBrilloTermico.tramo(800, cobre));
    }

    @Test
    public void lavaYNometalesUsanTemperaturaAbsoluta() {
        assertEquals(EscalaBrilloTermico.Tramo.AMARILLO, EscalaBrilloTermico.tramoAbsoluto(1200));
        assertEquals(EscalaBrilloTermico.Tramo.AMARILLO, EscalaBrilloTermico.tramo(1200, null));
        assertEquals(EscalaBrilloTermico.Tramo.BLANCO_CALIDO, EscalaBrilloTermico.tramoAbsoluto(1300));
        assertEquals(EscalaBrilloTermico.Tramo.BLANCO, EscalaBrilloTermico.tramoAbsoluto(1450));
        assertEquals(EscalaBrilloTermico.Tramo.BLANCO, EscalaBrilloTermico.tramoAbsoluto(1878));
        assertEquals(EscalaBrilloTermico.Tramo.BLANCO, EscalaBrilloTermico.tramoAbsoluto(2000));
        assertEquals(EscalaBrilloTermico.Tramo.AMARILLO, EscalaBrilloTermico.tramoAbsoluto(1200));
        // Fluidos y metales ya líquidos: absoluto aunque el material sea metal elaborado
        var componente = FormatoTemperatura.estadoFundido(1878);
        assertTrue(componente.getContents() instanceof TranslatableContents tc
                && tc.getKey().equals("estado.erosionflow.fundido_color"));
        var linea = FormatoTemperatura.lineaFluido(1200, mat("iron"));
        assertTrue(contieneClave(linea, "estado.erosionflow.fundido_color"));
        assertTrue(contieneClave(linea, "estado.erosionflow.amarillo"));
        // No metales con material (piedra) también absolutos
        assertEquals(EscalaBrilloTermico.Tramo.BLANCO, EscalaBrilloTermico.tramo(1878, mat("stone")));
    }

    @Test
    public void colorDeTextoSigueLaTablaYAclaradoLegible() {
        assertEquals(0x5B8DB8, EscalaBrilloTermico.colorTexto(EscalaBrilloTermico.Tramo.FRIO));
        assertEquals(0x4E9A5B, EscalaBrilloTermico.colorTexto(EscalaBrilloTermico.Tramo.TIBIO));
        assertEquals(0xD9A21B, EscalaBrilloTermico.colorTexto(EscalaBrilloTermico.Tramo.CALIENTE));
        for (var t : EscalaBrilloTermico.Tramo.values()) {
            int rgb = EscalaBrilloTermico.colorTexto(t);
            double lum = (0.2126 * ((rgb >> 16) & 0xFF) + 0.7152 * ((rgb >> 8) & 0xFF)
                    + 0.0722 * (rgb & 0xFF)) / 255.0;
            assertTrue("texto poco legible para " + t + " lum=" + lum, lum >= 0.50);
            assertEquals(0xFF000000 | rgb, EscalaBrilloTermico.colorTextoArgb(t));
        }
        assertNotEquals(0x7A1008, EscalaBrilloTermico.colorTexto(EscalaBrilloTermico.Tramo.ROJO_INCIPIENTE));
        assertNotEquals(0x9C180D, EscalaBrilloTermico.colorTexto(EscalaBrilloTermico.Tramo.ROJO_OSCURO));
    }

    @Test
    public void tinteDeItemYColorDeBloqueCoinciden() {
        Material hierro = mat("iron");
        assertEquals(0, EscalaBrilloTermico.tinteItemRgb(20, hierro));
        assertEquals(0, EscalaBrilloTermico.tinteItemRgb(500, hierro));
        assertEquals(0xCC2B14, EscalaBrilloTermico.tinteItemRgb(650, hierro));
        assertEquals(0xFFF9E9, EscalaBrilloTermico.tinteItemRgb(1500, hierro));
        int argb = EscalaBrilloTermico.argb(650, hierro);
        assertEquals(64, (argb >>> 24) & 0xFF);
        assertEquals(0xCC2B14, argb & 0xFFFFFF);
    }

    @Test
    public void nivelDeLuzCreceConLaTemperatura() {
        Material hierro = mat("iron");
        assertEquals(0, EscalaBrilloTermico.nivelLuz(400, hierro, 8));
        assertEquals(0, EscalaBrilloTermico.nivelLuz(500, hierro, 8));
        assertEquals(0, EscalaBrilloTermico.nivelLuz(1200, hierro, 0));
        int n550 = EscalaBrilloTermico.nivelLuz(550, hierro, 8);
        int n1050 = EscalaBrilloTermico.nivelLuz(1050, hierro, 8);
        int n1538 = EscalaBrilloTermico.nivelLuz(1538, hierro, 8);
        assertTrue(n550 >= 1);
        assertTrue(n1050 > n550);
        assertTrue(n1538 > n1050);
        assertEquals(8, n1538);
        assertTrue(EscalaBrilloTermico.nivelLuz(1538, hierro, 12) <= 12);
    }

    @Test
    public void bloquesFriosNoDejanDatos() {
        MapaCalor mapa = new MapaCalor();
        BlockPos frio = new BlockPos(3, 64, 7);
        mapa.setTemperatura(frio, 20, 100, "iron", 1296.0);
        mapa.setTemperatura(new BlockPos(4, 64, 7), 20.4, 100, "iron", 1296.0);
        assertEquals(0, mapa.tamano());
        assertFalse(mapa.contiene(frio));
        assertEquals("", CalorMetal.capaPara(20, mat("iron")));
        assertEquals("", CalorMetal.capaPara(400, mat("iron")));
        assertEquals("", CalorMetal.capaPara(500, mat("iron")));
        assertNotEquals("", CalorMetal.capaPara(525, mat("iron")));
    }

    @Test
    public void capaUnica32x32BlancaYCalorMetalActualizado() throws Exception {
        String ref = CalorMetal.CAPA_UNIFORME;
        assertEquals("erosionflow:textures/block/metal_overlay_brillo.png", ref);
        Path png = Paths.get("src/main/resources/assets/erosionflow")
                .resolve(ref.substring(ref.indexOf(':') + 1));
        assertTrue(Files.exists(png));
        var img = javax.imageio.ImageIO.read(png.toFile());
        assertNotNull(img);
        assertEquals(32, img.getWidth());
        assertEquals(32, img.getHeight());
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 32; x++) {
                assertEquals("blanco uniforme en " + x + "," + y, 0xFFFFFFFF, img.getRGB(x, y));
            }
        }
        assertTrue(CalorMetal.esBloqueMetal("erosionflow:copper_frame"));
        assertTrue(CalorMetal.esItemMetal("minecraft:iron_ingot"));
        assertTrue(CalorMetal.esItemMetal("erosionflow:steel_plate"));
        assertTrue(CalorMetal.esItemMetal("minecraft:gold_block"));
        assertFalse(CalorMetal.esItemMetal("minecraft:iron_ore"));
        assertFalse(CalorMetal.esItemMetal("erosionflow:iron_powder"));
    }

    @Test
    public void clavesDeIdiomaNuevasYEsMxIdenticoAEsEs() throws Exception {
        byte[] es = Files.readAllBytes(LANG.resolve("es_es.json"));
        byte[] mx = Files.readAllBytes(LANG.resolve("es_mx.json"));
        assertArrayEquals("es_mx.json idéntico a es_es.json", es, mx);
        JsonObject en = JsonParser.parseString(Files.readString(LANG.resolve("en_us.json"),
                StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject esObj = JsonParser.parseString(new String(es, StandardCharsets.UTF_8)).getAsJsonObject();
        String[][] nombres = {
                {"rojo_incipiente", "rojo incipiente", "incipient red"},
                {"rojo_oscuro", "rojo oscuro", "dark red"},
                {"rojo_cereza", "rojo cereza", "cherry red"},
                {"rojo_cereza_vivo", "rojo cereza vivo", "bright cherry red"},
                {"naranja", "naranja", "orange"},
                {"amarillo", "amarillo", "yellow"},
                {"blanco_calido", "blanco cálido", "warm white"},
                {"blanco", "blanco", "white"},
        };
        for (String[] n : nombres) {
            String k = "estado.erosionflow." + n[0];
            assertTrue("falta " + k + " en es_es", esObj.has(k));
            assertTrue("falta " + k + " en en_us", en.has(k));
            assertEquals("nombre es_es " + k, n[1], esObj.get(k).getAsString());
            assertEquals("nombre en_us " + k, n[2], en.get(k).getAsString());
            assertFalse(en.get(k).getAsString().isBlank());
        }
        for (String k : new String[]{"estado.erosionflow.fundido_color",
                "estado.erosionflow.al_rojo", "estado.erosionflow.fundido",
                "comando.erosionflow.lava", "comando.erosionflow.mano",
                "comando.erosionflow.bloque", "tooltip.erosionflow.temperatura",
                "jade.erosionflow.fluido"}) {
            assertTrue("falta " + k + " en es_es", esObj.has(k));
            assertTrue("falta " + k + " en en_us", en.has(k));
            assertFalse(esObj.get(k).getAsString().isBlank());
        }
    }

    private static void recolectar(Component c, List<TranslatableContents> out) {
        if (c.getContents() instanceof TranslatableContents tc) {
            out.add(tc);
            for (Object arg : tc.getArgs()) {
                if (arg instanceof Component comp) recolectar(comp, out);
            }
        }
        for (Component sibling : c.getSiblings()) recolectar(sibling, out);
    }

    private static List<TranslatableContents> traducciones(Component c) {
        List<TranslatableContents> out = new ArrayList<>();
        recolectar(c, out);
        return out;
    }

    private static boolean contieneClave(Component c, String clave) {
        return traducciones(c).stream().anyMatch(t -> t.getKey().equals(clave));
    }

    @Test
    public void comandosDevuelvenComponentesTraduciblesConNombresNuevos() {
        var lava63 = ComandosTermicos.componenteLava(63);
        assertTrue(contieneClave(lava63, "comando.erosionflow.lava"));
        assertTrue(contieneClave(lava63, "estado.erosionflow.amarillo"));
        assertTrue(traducciones(lava63).stream().noneMatch(t -> t.getKey().contains("al_rojo")));
        assertTrue(traducciones(lava63).stream().noneMatch(t -> t.getKey().contains("red-hot")));

        var lavaBedrock = ComandosTermicos.componenteLava(-64);
        assertTrue(contieneClave(lavaBedrock, "estado.erosionflow.blanco"));

        var manoVacia = ComandosTermicos.componenteItem(Component.literal("Acero"), 1100, "");
        assertTrue(contieneClave(manoVacia, "comando.erosionflow.mano"));
        assertTrue(contieneClave(manoVacia, "estado.erosionflow.amarillo"));

        var manoAcero = ComandosTermicos.componenteItem(Component.literal("Lingote de acero"),
                700, "erosionflow:steel_ingot");
        assertTrue(contieneClave(manoAcero, "estado.erosionflow.rojo_cereza"));

        var manoCobre = ComandosTermicos.componenteItem(Component.literal("Lingote de cobre"),
                700, "minecraft:copper_ingot");
        assertTrue(contieneClave(manoCobre, "estado.erosionflow.rojo_cereza_vivo"));

        var bloque = ComandosTermicos.componenteBloque(new BlockPos(0, 63, 0),
                Component.translatable("block.minecraft.lava"), 1200, "minecraft:lava");
        assertTrue(contieneClave(bloque, "comando.erosionflow.bloque"));
        assertTrue(contieneClave(bloque, "estado.erosionflow.amarillo"));

        var bloqueFundido = ComandosTermicos.componenteBloque(new BlockPos(0, 63, 0),
                Component.literal("Hierro fundido"), 1878, "erosionflow:molten_iron");
        assertTrue(contieneClave(bloqueFundido, "estado.erosionflow.fundido_color"));
        assertTrue(contieneClave(bloqueFundido, "estado.erosionflow.blanco"));

        // Línea de tooltip/Jade para lava a 1,878 y 2,000 °C
        assertTrue(contieneClave(FormatoTemperatura.linea(1878, null), "estado.erosionflow.blanco"));
        assertTrue(contieneClave(FormatoTemperatura.linea(2000, null), "estado.erosionflow.blanco"));
        assertTrue(contieneClave(FormatoTemperatura.linea(1200, null), "estado.erosionflow.amarillo"));
    }

    @Test
    public void configuracionDeLuzOpcionalDesactivadaPorDefecto() {
        assertEquals(Boolean.FALSE, EFConfig.BRILLO_LUZ_MUNDO.getDefault());
        assertEquals(8, ((Integer) EFConfig.BRILLO_LUZ_MUNDO_MAX.getDefault()).intValue());
        assertFalse(EFConfig.luzMetalActiva());
        assertEquals(8, EFConfig.luzMetalMax());
    }
}
