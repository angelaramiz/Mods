package com.angel.erosionflow.resources;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.blocks.BellowsBlock;
import com.angel.erosionflow.blocks.EFBlocks;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.*;

/** H3-F12b: modelo, texturas, orientación y estados del fuelle rediseñado. */
public class FuelleVisualTest extends BootstrapTest {

    private static final Path ASSETS = Paths.get("src", "main", "resources", "assets", "erosionflow");

    private static JsonObject leer(Path p) throws Exception {
        return JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    public void blockstateCubreCuatroOrientacionesYEstadosDeCompresion() throws Exception {
        JsonObject variants = leer(ASSETS.resolve("blockstates/bellows.json")).getAsJsonObject("variants");
        assertEquals("4 orientaciones x activo x compresion", 16, variants.size());
        int[] yEsperado = {0, 90, 180, 270};
        String[] caras = {"north", "east", "south", "west"};
        for (int i = 0; i < caras.length; i++) {
            for (boolean activo : new boolean[]{false, true}) {
                for (boolean comp : new boolean[]{false, true}) {
                    String key = "facing=" + caras[i] + ",activo=" + activo + ",compresion=" + comp;
                    assertTrue("falta variante " + key, variants.has(key));
                    JsonObject v = variants.getAsJsonObject(key);
                    assertEquals("giro de " + key, yEsperado[i], v.get("y").getAsInt());
                    String esperado = (activo && comp)
                            ? "erosionflow:block/bellows_activo"
                            : "erosionflow:block/bellows";
                    assertEquals("modelo de " + key, esperado, v.get("model").getAsString());
                }
            }
        }
    }

    @Test
    public void modeloLeeComoFuelleDeForjaConTablasCueroPlegadoYMetal() throws Exception {
        JsonObject reposo = leer(ASSETS.resolve("models/block/bellows.json"));
        JsonObject activo = leer(ASSETS.resolve("models/block/bellows_activo.json"));
        for (JsonObject modelo : new JsonObject[]{reposo, activo}) {
            JsonObject tex = modelo.getAsJsonObject("textures");
            assertEquals("erosionflow:block/bellows", tex.get("wood").getAsString());
            assertEquals("erosionflow:block/bellows_leather", tex.get("leather").getAsString());
            assertEquals("erosionflow:block/bellows_nozzle", tex.get("nozzle").getAsString());
            int wood = 0, leather = 0, nozzle = 0;
            var elements = modelo.getAsJsonArray("elements");
            assertTrue("modelo con geometria propia", elements.size() >= 12);
            for (var el : elements) {
                JsonObject faces = el.getAsJsonObject().getAsJsonObject("faces");
                Set<String> usadas = new HashSet<>();
                for (var f : faces.entrySet()) {
                    usadas.add(f.getValue().getAsJsonObject().get("texture").getAsString());
                }
                if (usadas.contains("#wood")) wood++;
                if (usadas.contains("#leather")) leather++;
                if (usadas.contains("#nozzle")) nozzle++;
            }
            assertTrue("dos tablas + cartelas + mango: " + wood, wood >= 5);
            assertTrue("nucleo + forro + 4 pliegues: " + leather, leather >= 6);
            assertTrue("tobera + tubo + collar: " + nozzle, nozzle >= 3);
        }
        // La pose activa comprime la tapa y el mango (angulo distinto al reposo).
        String txtReposo = reposo.toString();
        String txtActivo = activo.toString();
        assertNotEquals(txtReposo, txtActivo);
        assertTrue(txtReposo.contains("\"angle\":-22.5"));
        assertFalse("la tapa comprimida queda horizontal", txtActivo.contains("\"rotation\""));
        // la boquilla llega al borde z=0 para quedar pegada a la cara del horno
        assertTrue(txtReposo.contains("\"from\":[6.2,3.9,0.0]"));
    }

    @Test
    public void itemUsaElMismoModeloYSeVeEnGuiYManos() throws Exception {
        JsonObject item = leer(ASSETS.resolve("models/item/bellows.json"));
        assertEquals("erosionflow:block/bellows", item.get("parent").getAsString());
        JsonObject display = item.getAsJsonObject("display");
        for (String k : new String[]{"gui", "firstperson_righthand", "thirdperson_righthand"}) {
            assertTrue("falta display " + k, display.has(k));
        }
    }

    @Test
    public void texturasNuevasDelFuelleMiden32x32() throws Exception {
        int[] n = new int[3];
        for (String nombre : new String[]{"bellows.png", "bellows_leather.png", "bellows_nozzle.png"}) {
            var img = ImageIO.read(ASSETS.resolve("textures/block/" + nombre).toFile());
            assertNotNull(nombre, img);
            assertEquals(32, img.getWidth());
            assertEquals(32, img.getHeight());
            n[0] += img.getRGB(5, 9) != img.getRGB(20, 24) ? 1 : 0;
        }
        assertEquals("las 3 texturas deben ser dibujo propio no uniforme", 3, n[0]);
    }

    @Test
    public void fuelleDeclaraEstadosYNoUsaEntidadNiNbt() throws Exception {
        assertNotNull(BellowsBlock.class.getField("FACING"));
        assertNotNull(BellowsBlock.class.getField("ACTIVO"));
        assertNotNull(BellowsBlock.class.getField("COMPRESION"));
        assertFalse("sin entidad de bloque (nada de NBT extra)",
                net.minecraft.world.level.block.BaseEntityBlock.class.isAssignableFrom(BellowsBlock.class));
        for (var m : BellowsBlock.class.getDeclaredMethods()) {
            assertNotEquals("newBlockEntity", m.getName());
        }
        // El bloque conserva las propiedades sin oclusión de H6-F0.
        assertNotNull(EFBlocks.bellowsProperties());
    }
}
