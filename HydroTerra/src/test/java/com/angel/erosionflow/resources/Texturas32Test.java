package com.angel.erosionflow.resources;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * H3-F0: desde esta fase todas las texturas de ítems y bloques de ErosionFlow
 * son pixel art real de 32x32 (no una ampliación nearest-neighbor 16→32).
 * También comprueba que los modelos y blockstates del mod no apunten a
 * texturas o modelos inexistentes (nada de cuadros morados y negros).
 */
public class Texturas32Test {

    private static final Path ASSETS = Paths.get("src", "main", "resources", "assets", "erosionflow");
    private static final Path TEXTURES = ASSETS.resolve("textures");

    private static List<Path> pngs(String carpeta) throws IOException {
        List<Path> out = new ArrayList<>();
        Path dir = TEXTURES.resolve(carpeta);
        assertTrue("falta la carpeta " + dir, Files.isDirectory(dir));
        try (var s = Files.list(dir)) {
            for (Path p : s.filter(x -> x.toString().endsWith(".png")).sorted().toList()) {
                out.add(p);
            }
        }
        return out;
    }

    @Test
    public void todasLasTexturasDeItemsYBloquesMiden32x32() throws IOException {
        List<Path> todas = new ArrayList<>();
        todas.addAll(pngs("item"));
        todas.addAll(pngs("block"));
        assertFalse("sin texturas", todas.isEmpty());
        for (Path png : todas) {
            BufferedImage img = ImageIO.read(png.toFile());
            assertNotNull("PNG ilegible: " + png, img);
            assertEquals(png.getFileName() + " debe medir 32 px de ancho", 32, img.getWidth());
            assertEquals(png.getFileName() + " debe medir 32 px de alto", 32, img.getHeight());
        }
    }

    @Test
    public void ningunaTexturaEsSoloUnaAmpliacionNearestNeighbor() throws IOException {
        List<Path> todas = new ArrayList<>();
        todas.addAll(pngs("item"));
        todas.addAll(pngs("block"));
        for (Path png : todas) {
            // H3-F12: capa térmica uniforme blanca 32x32 a propósito (se tiñe por vértice).
            if (png.getFileName().toString().equals("metal_overlay_brillo.png")) continue;
            BufferedImage img = ImageIO.read(png.toFile());
            int uniformes = 0;
            int total = 0;
            for (int y = 0; y < 32; y += 2) {
                for (int x = 0; x < 32; x += 2) {
                    int p00 = img.getRGB(x, y), p10 = img.getRGB(x + 1, y);
                    int p01 = img.getRGB(x, y + 1), p11 = img.getRGB(x + 1, y + 1);
                    boolean transparente = ((p00 >>> 24) == 0) && ((p10 >>> 24) == 0)
                            && ((p01 >>> 24) == 0) && ((p11 >>> 24) == 0);
                    if (transparente) continue;
                    total++;
                    if (p00 == p10 && p00 == p01 && p00 == p11) uniformes++;
                }
            }
            if (total == 0) continue;
            double ratio = uniformes / (double) total;
            assertTrue(png.getFileName() + " parece un reescalado 2x (celdas 2x2 uniformes: "
                    + uniformes + "/" + total + ")", ratio <= 0.85);
        }
    }

    private static boolean texturaExiste(String ref) {
        int sep = ref.indexOf(':');
        String ns = sep < 0 ? "minecraft" : ref.substring(0, sep);
        if (!ns.equals("erosionflow")) return true; // texturas vanilla permitidas
        String ruta = sep < 0 ? ref : ref.substring(sep + 1);
        return Files.exists(TEXTURES.resolve(ruta + ".png"));
    }

    private static void revisarModelo(Path json, JsonObject obj) {
        if (obj.has("textures") && obj.get("textures").isJsonObject()) {
            for (var e : obj.getAsJsonObject("textures").entrySet()) {
                String ref = e.getValue().getAsString();
                assertTrue(json.getFileName() + " refiere textura inexistente: " + ref,
                        texturaExiste(ref));
            }
        }
        if (obj.has("parent") && obj.get("parent").isJsonPrimitive()) {
            String parent = obj.get("parent").getAsString();
            if (parent.startsWith("erosionflow:")) {
                Path padre = ASSETS.resolve("models").resolve(
                        parent.substring("erosionflow:".length()) + ".json");
                assertTrue(json.getFileName() + " tiene parent inexistente: " + parent,
                        Files.exists(padre));
            }
        }
    }

    @Test
    public void modelosYBlockstatesApuntanARecursosExistentes() throws IOException {
        for (String sub : List.of("item", "block")) {
            Path dir = ASSETS.resolve("models").resolve(sub);
            assertTrue("falta " + dir, Files.isDirectory(dir));
            try (var s = Files.list(dir)) {
                for (Path json : s.filter(x -> x.toString().endsWith(".json")).toList()) {
                    JsonObject obj = JsonParser.parseString(
                            Files.readString(json, StandardCharsets.UTF_8)).getAsJsonObject();
                    revisarModelo(json, obj);
                }
            }
        }
        Path states = ASSETS.resolve("blockstates");
        assertTrue("falta " + states, Files.isDirectory(states));
        try (var s = Files.list(states)) {
            for (Path json : s.filter(x -> x.toString().endsWith(".json")).toList()) {
                JsonObject obj = JsonParser.parseString(
                        Files.readString(json, StandardCharsets.UTF_8)).getAsJsonObject();
                JsonObject variants = obj.has("variants") ? obj.getAsJsonObject("variants") : null;
                if (variants != null) {
                    for (var e : variants.entrySet()) {
                        JsonElement v = e.getValue();
                        List<JsonObject> partes = new ArrayList<>();
                        if (v.isJsonObject()) {
                            if (v.getAsJsonObject().has("model")) partes.add(v.getAsJsonObject());
                            else {
                                for (var x : v.getAsJsonObject().entrySet()) {
                                    if (x.getValue().isJsonObject()
                                            && x.getValue().getAsJsonObject().has("model")) {
                                        partes.add(x.getValue().getAsJsonObject());
                                    }
                                }
                            }
                        }
                        for (JsonObject parte : partes) {
                            String model = parte.get("model").getAsString();
                            if (model.startsWith("erosionflow:")) {
                                Path m = ASSETS.resolve("models").resolve(
                                        model.substring("erosionflow:".length()) + ".json");
                                assertTrue(json.getFileName() + " apunta a modelo inexistente: " + model,
                                        Files.exists(m));
                            }
                        }
                    }
                }
                if (obj.has("multipart")) {
                    for (JsonElement el : obj.getAsJsonArray("multipart")) {
                        if (el.isJsonObject() && el.getAsJsonObject().has("apply")
                                && el.getAsJsonObject().get("apply").isJsonObject()
                                && el.getAsJsonObject().getAsJsonObject("apply").has("model")) {
                            String model = el.getAsJsonObject().getAsJsonObject("apply")
                                    .get("model").getAsString();
                            if (model.startsWith("erosionflow:")) {
                                Path m = ASSETS.resolve("models").resolve(
                                        model.substring("erosionflow:".length()) + ".json");
                                assertTrue(json.getFileName() + " apunta a modelo inexistente: " + model,
                                        Files.exists(m));
                            }
                        }
                    }
                }
            }
        }
    }
}
