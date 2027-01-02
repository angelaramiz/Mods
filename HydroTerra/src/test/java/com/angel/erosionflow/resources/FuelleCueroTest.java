package com.angel.erosionflow.resources;

import com.angel.erosionflow.BootstrapTest;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.Assert.*;

/** H3-F12c: fuelle con cuero real (pliegues horizontales, cuña, bisagra, latón). */
public class FuelleCueroTest extends BootstrapTest {

    private static final Path ASSETS = Paths.get("src", "main", "resources", "assets", "erosionflow");

    private static JsonObject modelo(String n) throws Exception {
        return JsonParser.parseString(Files.readString(
                ASSETS.resolve("models/block/" + n + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static boolean usaTextura(JsonObject el, String tex) {
        for (var f : el.getAsJsonObject("faces").entrySet()) {
            if (tex.equals(f.getValue().getAsJsonObject().get("texture").getAsString())) return true;
        }
        return false;
    }

    private static double prom(JsonArray a, int i) {
        double s = 0;
        for (var e : a) s += e.getAsJsonArray().get(i).getAsDouble();
        return s / a.size();
    }

    private static double[] promedio(BufferedImage img) {
        double r = 0, g = 0, b = 0;
        int n = img.getWidth() * img.getHeight();
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int p = img.getRGB(x, y);
                r += (p >> 16) & 0xFF; g += (p >> 8) & 0xFF; b += p & 0xFF;
            }
        }
        return new double[]{r / n, g / n, b / n};
    }

    @Test
    public void cueroOscuroRojizoDistintoDeLaMaderaYDelLatón() throws Exception {
        BufferedImage madera = ImageIO.read(ASSETS.resolve("textures/block/bellows.png").toFile());
        BufferedImage cuero = ImageIO.read(ASSETS.resolve("textures/block/bellows_leather.png").toFile());
        BufferedImage laton = ImageIO.read(ASSETS.resolve("textures/block/bellows_brass.png").toFile());
        double[] w = promedio(madera), l = promedio(cuero), br = promedio(laton);
        double lumW = 0.2126 * w[0] + 0.7152 * w[1] + 0.0722 * w[2];
        double lumL = 0.2126 * l[0] + 0.7152 * l[1] + 0.0722 * l[2];
        assertTrue("cuero claramente más oscuro que la madera: " + lumL + " vs " + lumW, lumL < lumW * 0.75);
        assertTrue("cuero rojizo: r dominante", l[0] > l[1] * 1.4 && l[0] > l[2] * 1.6);
        assertTrue("madera cálida más clara y amarillenta", w[1] > l[1] * 1.5);
        assertTrue("latón dorado brillante", br[0] > 160 && br[1] > 120 && br[2] < 110);
        // El cuero tiene sombreado de pliegue: crestas claras y valles oscuros en la misma columna.
        int claro = 0, oscuro = 255;
        for (int x = 2; x < 32; x += 5) {
            for (int y = 0; y < 8; y++) {
                int p = cuero.getRGB(x, y);
                int lum = (((p >> 16) & 0xFF) + ((p >> 8) & 0xFF) + (p & 0xFF)) / 3;
                claro = Math.max(claro, lum);
                oscuro = Math.min(oscuro, lum);
            }
        }
        assertTrue("cresta clara vs valle oscuro: " + claro + "/" + oscuro, claro >= 110 && oscuro <= 30);
    }

    @Test
    public void plieguesHorizontalesEnAcordeonNoCilindrosVerticales() throws Exception {
        for (String nombre : new String[]{"bellows", "bellows_activo"}) {
            JsonObject m = modelo(nombre);
            int cuero = 0, maxtopes = 0;
            double maxAlto = 0;
            for (var e : m.getAsJsonArray("elements")) {
                JsonObject el = e.getAsJsonObject();
                if (!usaTextura(el, "#leather")) continue;
                cuero++;
                JsonArray from = el.getAsJsonArray("from");
                JsonArray to = el.getAsJsonArray("to");
                double alto = to.get(1).getAsDouble() - from.get(1).getAsDouble();
                double ancho = to.get(0).getAsDouble() - from.get(0).getAsDouble();
                double fondo = to.get(2).getAsDouble() - from.get(2).getAsDouble();
                maxAlto = Math.max(maxAlto, alto);
                // pliegues horizontales: cada banda es más ancha que alta, nunca columna vertical
                assertTrue(nombre + " pliegue ancho>alto: " + ancho + " vs " + alto, ancho > alto * 1.8);
                assertTrue(nombre + " pliegue con fondo: " + fondo, fondo > 0.5);
            }
            maxtopes = cuero;
            assertTrue(nombre + " 4 pliegues x 8 rebanadas: " + maxtopes, maxtopes >= 32);
            assertTrue(nombre + " ningún pliegue alto: " + maxAlto, maxAlto <= 2.2);
            // 8 rebanadas z; 4 capas Y por rebanada
            java.util.Set<Integer> zs = new java.util.HashSet<>();
            java.util.Map<Integer, Integer> porZ = new java.util.HashMap<>();
            for (var e : m.getAsJsonArray("elements")) {
                JsonObject el = e.getAsJsonObject();
                if (!usaTextura(el, "#leather")) continue;
                int z = (int) Math.round(el.getAsJsonArray("from").get(2).getAsDouble() * 10);
                porZ.merge(z, 1, Integer::sum);
                zs.add(z);
            }
            assertEquals(nombre + " 8 rebanadas z", 8, zs.size());
            for (var c : porZ.values()) {
                assertEquals(nombre + " 4 pliegues horizontales por rebanada", 4, (int) c);
            }
        }
    }

    @Test
    public void tablasEnCunaEnPeraMasAnchasAtrasConHuecoDeTobera() throws Exception {
        JsonObject m = modelo("bellows");
        double[] anchos = new double[8];
        int[] cuenta = new int[8];
        double minZ = 99, maxZ = -1;
        for (var e : m.getAsJsonArray("elements")) {
            JsonObject el = e.getAsJsonObject();
            if (!usaTextura(el, "#wood")) continue;
            JsonArray from = el.getAsJsonArray("from"), to = el.getAsJsonArray("to");
            // excluir mango (z>=13.3 y alto>0.8)
            if (from.get(1).getAsDouble() > 8.0) continue;
            // tabla superior o inferior: grosor <=0.9
            if (to.get(1).getAsDouble() - from.get(1).getAsDouble() > 0.95) continue;
            int idx = -1;
            double z0 = from.get(2).getAsDouble();
            double[] bordes = {4.4, 5.8, 7.2, 8.6, 10.0, 11.4, 12.8, 14.2, 15.6};
            for (int i = 0; i < 8; i++) if (Math.abs(z0 - bordes[i]) < 0.05) idx = i;
            if (idx < 0) continue;
            anchos[idx] += to.get(0).getAsDouble() - from.get(0).getAsDouble();
            cuenta[idx]++;
            minZ = Math.min(minZ, z0);
            maxZ = Math.max(maxZ, to.get(2).getAsDouble());
        }
        for (int i = 0; i < 8; i++) assertEquals("tabla superior e inferior en rebanada " + i, 2, cuenta[i]);
        double a = anchos[0] / 2, b = anchos[7] / 2;
        assertTrue("más ancha atrás (" + a + " -> " + b + ")", b > a * 1.7);
        assertTrue("cuña de pera continúa creciendo hasta ~13-14", anchos[6] / 2 >= anchos[4] / 2);
        assertEquals(4.4, minZ, 1e-6);
        assertEquals(15.6, maxZ, 1e-6);
        // Tobera de hierro/cobre saliendo de la punta hacia z=0.
        boolean tobera = false;
        for (var e : m.getAsJsonArray("elements")) {
            JsonObject el = e.getAsJsonObject();
            if (usaTextura(el, "#nozzle")) {
                JsonArray from = el.getAsJsonArray("from");
                if (from.get(2).getAsDouble() == 0.0) tobera = true;
            }
        }
        assertTrue("tobera en la punta z=0", tobera);
    }

    @Test
    public void tapaApoyadaSobreElCueroYBisagraVisible() throws Exception {
        JsonObject reposo = modelo("bellows");
        double s = Math.sin(Math.toRadians(-22.5));
        // Para cada rebanada z, la parte superior del cuero toca la cara inferior de la tapa
        // (y = 7.65 - (z - 4.6) * sin(-22.5); se usa el borde z1 de la rebanada, sin hueco).
        double[] bordes = {4.4, 5.8, 7.2, 8.6, 10.0, 11.4, 12.8, 14.2, 15.6};
        double[] maxTop = new double[8];
        for (var e : reposo.getAsJsonArray("elements")) {
            JsonObject el = e.getAsJsonObject();
            if (!usaTextura(el, "#leather")) continue;
            double z0 = el.getAsJsonArray("from").get(2).getAsDouble();
            double top = el.getAsJsonArray("to").get(1).getAsDouble();
            for (int i = 0; i < 8; i++) {
                if (Math.abs(z0 - bordes[i]) < 0.05) maxTop[i] = Math.max(maxTop[i], top);
            }
        }
        for (int i = 0; i < 8; i++) {
            double yTapadeAbajoEnBordeTrasero = 7.65 - (bordes[i + 1] - 4.6) * s;
            assertTrue("rebanada " + i + " cuero toca tapa: " + maxTop[i] + " vs " + yTapadeAbajoEnBordeTrasero,
                    maxTop[i] >= yTapadeAbajoEnBordeTrasero - 0.06);
            assertTrue("rebanada " + i + " sin atravesar la tapa: " + maxTop[i] + " vs " + yTapadeAbajoEnBordeTrasero,
                    maxTop[i] <= yTapadeAbajoEnBordeTrasero + 0.45);
        }
        // Bisagra de latón en el extremo de la tobera (z~4.6, y~7.65).
        int laton = 0, bisagra = 0;
        for (var e : reposo.getAsJsonArray("elements")) {
            JsonObject el = e.getAsJsonObject();
            if (!usaTextura(el, "#brass")) continue;
            laton++;
            JsonArray from = el.getAsJsonArray("from"), to = el.getAsJsonArray("to");
            if (from.get(2).getAsDouble() < 4.3 && from.get(2).getAsDouble() > 4.0
                    && from.get(1).getAsDouble() > 7.2 && to.get(1).getAsDouble() < 8.2
                    && to.get(0).getAsDouble() - from.get(0).getAsDouble() >= 1.6) bisagra++;
        }
        assertTrue("clavos y bisagra de latón: " + laton, laton >= 15);
        assertTrue("bisagra visible: " + bisagra, bisagra >= 3);
        // El mango va en la tapa superior y rota con ella en reposo.
        boolean mangoRota = false;
        for (var e : reposo.getAsJsonArray("elements")) {
            JsonObject el = e.getAsJsonObject();
            if (usaTextura(el, "#wood") && el.has("rotation")
                    && el.getAsJsonArray("from").get(1).getAsDouble() >= 8.4) mangoRota = true;
        }
        assertTrue("mango unido a la tabla superior", mangoRota);
    }

    @Test
    public void poseActivaBajaLaTapaYComprimeLosPliegues() throws Exception {
        JsonObject reposo = modelo("bellows");
        JsonObject activo = modelo("bellows_activo");
        // En reposo la tapa trasera está levantada (-22.5°); activa queda horizontal (0°).
        double altoCueroReposo = 0, altoCueroActivo = 0;
        double topeReposo = 0, topeActivo = 0;
        for (var e : reposo.getAsJsonArray("elements")) {
            JsonObject el = e.getAsJsonObject();
            if (usaTextura(el, "#leather")) topeReposo = Math.max(topeReposo,
                    el.getAsJsonArray("to").get(1).getAsDouble());
        }
        for (var e : activo.getAsJsonArray("elements")) {
            JsonObject el = e.getAsJsonObject();
            assertFalse("pose activa sin rotaciones", el.has("rotation"));
            if (usaTextura(el, "#leather")) topeActivo = Math.max(topeActivo,
                    el.getAsJsonArray("to").get(1).getAsDouble());
        }
        assertTrue("tapa baja y el cuero se comprime: " + topeReposo + " -> " + topeActivo,
                topeReposo - topeActivo >= 2.0);
        assertEquals("tope activo pegado a tapa horizontal 7.65+", 7.65, topeActivo, 0.12);
        // Blockstate 4 orientaciones x activo x compresion; ítem mismo modelo.
        JsonObject variants = JsonParser.parseString(Files.readString(
                ASSETS.resolve("blockstates/bellows.json"), StandardCharsets.UTF_8))
                .getAsJsonObject().getAsJsonObject("variants");
        assertEquals(16, variants.size());
        JsonObject item = JsonParser.parseString(Files.readString(
                ASSETS.resolve("models/item/bellows.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals("erosionflow:block/bellows", item.get("parent").getAsString());
    }
}
