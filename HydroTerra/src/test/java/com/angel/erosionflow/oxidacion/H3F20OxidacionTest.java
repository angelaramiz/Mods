package com.angel.erosionflow.oxidacion;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.materiales.OxidacionMaterial;
import com.angel.erosionflow.recipe.LimpiezaMetalRecipe;
import com.angel.erosionflow.temperatura.MapaCalor;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedContents;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.Assert.*;

/**
 * H3-F20 «Oxidación en caliente (cascarilla)»: ley parabólica, umbrales por
 * material, aire/agua, conservación exacta de masa, persistencia NBT,
 * tooltip localizado y texturas 32×32 de la costra.
 */
public class H3F20OxidacionTest extends BootstrapTest {

    private static Material mat(String id) {
        return Materiales.tablaActiva().porId(id).orElseThrow();
    }

    private static final double FRAC = 0.03;

    @Test
    public void tablaDeMaterialesTieneUmbralVelocidadYColor() {
        Material hierro = mat("iron");
        assertNotNull(hierro.oxidacion());
        assertTrue("hierro apreciable sobre ~570 °C", hierro.oxidacion().umbralC() >= 550
                && hierro.oxidacion().umbralC() <= 600);
        assertTrue(hierro.oxidacion().velocidad() > 0);
        assertEquals(0x2F3740, hierro.oxidacion().color());
        Material cobre = mat("copper");
        assertTrue("cobre se ennegrece sobre ~300 °C",
                cobre.oxidacion().umbralC() >= 280 && cobre.oxidacion().umbralC() <= 330);
        assertTrue(cobre.oxidacion().velocidad() > 0);
        assertEquals(0x141416, cobre.oxidacion().color());
        // Más lento que el cobre para bronce/latón.
        assertTrue(mat("bronze").oxidacion().velocidad() < cobre.oxidacion().velocidad());
        assertTrue(mat("brass").oxidacion().velocidad() < cobre.oxidacion().velocidad());
        // Estaño/zinc: capa gris/blanca.
        assertTrue(mat("tin").oxidacion().color() > 0xB0B0B0);
        assertTrue(mat("zinc").oxidacion().color() > 0xB0B0B0);
        // Aluminio casi nula; plata prácticamente no; oro nunca.
        assertTrue(mat("aluminum").oxidacion().velocidad() < 0.001);
        assertTrue(mat("silver").oxidacion().velocidad() < mat("aluminum").oxidacion().velocidad());
        assertEquals(0.0, mat("gold").oxidacion().velocidad(), 0.0);
        assertNotNull(mat("gold").oxidacion());
        // No metales sin oxidación.
        assertFalse(mat("stone").oxidacion().configurada());
        assertEquals(0.0, Oxidacion.factorTemperatura(mat("iron"), 500.0), 1e-12);
    }

    @Test
    public void hierroA1200OxidaMasRapidoQueA700YA500NoOxida() {
        Material hierro = mat("iron");
        double a1200 = Oxidacion.avanzarAlAire(0.0, hierro, 1200.0, 1.0);
        double a700 = Oxidacion.avanzarAlAire(0.0, hierro, 700.0, 1.0);
        double a500 = Oxidacion.avanzarAlAire(0.0, hierro, 500.0, 10.0);
        assertTrue("1200 °C oxida más que 700 °C: " + a1200 + " vs " + a700, a1200 > a700);
        assertTrue("700 °C oxida apreciablemente", a700 > 0.0);
        assertEquals("a 500 °C no oxida", 0.0, a500, 0.0);
        // La ley es parabólica: x² crece linealmente con el tiempo.
        double t1 = Oxidacion.avanzarAlAire(0.0, hierro, 1200.0, 1.0) / 100.0;
        double t2 = Oxidacion.avanzarAlAire(0.0, hierro, 1200.0, 2.0) / 100.0;
        assertEquals("x²(2t) = 2·x²(t)", 2.0 * t1 * t1, t2 * t2, 1e-9);
    }

    @Test
    public void oroNuncaOxidaYAguaOTapadoNoOxida() {
        Material oro = mat("gold");
        double ox = 0.0;
        for (int i = 0; i < 600; i++) ox = Oxidacion.avanzar(ox, oro, 2000.0, 1.0, true, false);
        assertEquals("oro nunca oxida", 0.0, ox, 0.0);
        // Oxidación normal bajo agua: no avanza.
        Material hierro = mat("iron");
        assertEquals(12.0, Oxidacion.avanzar(12.0, hierro, 1300.0, 5.0, true, true), 0.0);
        // Tapado (sin aire): no avanza aunque esté muy caliente.
        assertEquals(12.0, Oxidacion.avanzar(12.0, hierro, 1300.0, 5.0, false, false), 0.0);
        // Bajo agua se enfría rápido (tau * 0.03): el bloque en agua queda más frío.
        long ahora = 100L;
        BlockPos pAire = new BlockPos(1, 64, 1);
        BlockPos pAgua = new BlockPos(2, 64, 1);
        MapaCalor mapa = new MapaCalor();
        mapa.setTemperatura(pAire, 1200.0, ahora, "iron", 1296.0);
        mapa.setTemperatura(pAgua, 1200.0, ahora, "iron", 1296.0);
        MapaCalor.Entrada ea = mapa.entradas().get(pAire.asLong());
        MapaCalor.Entrada ew = mapa.entradas().get(pAgua.asLong());
        ew.enAgua = true;
        long despues = ahora + 200;
        double tAire = MapaCalor.temperaturaActual(ea, despues, 1.0);
        double tAgua = MapaCalor.temperaturaActual(ew, despues, 1.0);
        assertTrue("agua enfría mucho más rápido: " + tAgua + " vs " + tAire, tAgua < tAire);
    }

    @Test
    public void cobreEstañoOxidanYAceroNunca() {
        Material cobre = mat("copper");
        double oxC = Oxidacion.avanzarAlAire(0.0, cobre, 900.0, 2.0);
        assertTrue("cobre > 300 °C oxida", oxC > 0.0);
        assertEquals(0.0, Oxidacion.avanzarAlAire(0.0, cobre, 250.0, 10.0), 0.0);
        assertTrue(Oxidacion.avanzarAlAire(0.0, mat("tin"), 350.0, 1.0) > 0.0);
        assertTrue(Oxidacion.avanzarAlAire(0.0, mat("zinc"), 400.0, 1.0) > 0.0);
        assertTrue(Oxidacion.avanzarAlAire(0.0, mat("aluminum"), 650.0, 10.0) < 5.0);
        assertTrue(Oxidacion.avanzarAlAire(0.0, mat("silver"), 900.0, 10.0) < 5.0);
    }

    @Test
    public void perdidaDeMasaProporcionalYConservacionAlLimpiar() {
        // Bloque: 1296 mB; 3 % a 100 % = 39 mB (redondeo exacto a mB/ítems).
        assertEquals(39, Oxidacion.perdidaMaximaMb(1296.0, FRAC));
        assertEquals(39, Oxidacion.perdidaTotalMb(1296.0, 0, 100.0, FRAC));
        assertEquals(19, Oxidacion.perdidaTotalMb(1296.0, 0, 50.0, FRAC));
        assertEquals(0, Oxidacion.perdidaTotalMb(1296.0, 0, 0.0, FRAC));
        // Configurable: con 1 % son 13 mB.
        assertEquals(13, Oxidacion.perdidaTotalMb(1296.0, 0, 100.0, 0.01));
        // Lingote 144 mB: ~3 % = 4 mB.
        assertEquals(4, Oxidacion.perdidaTotalMb(144.0, 0, 100.0, FRAC));

        // Conservación exacta al limpiar un bloque a 50 %.
        OxidacionMundo mundo = new OxidacionMundo();
        BlockPos pos = new BlockPos(4, 64, 4);
        int perdida = Oxidacion.perdidaTotalMb(1296.0, 0, 50.0, FRAC);
        mundo.actualizar(pos, 50.0, 1296.0, FRAC);
        assertEquals(perdida, mundo.perdidaMb(pos));
        int cascarilla = mundo.limpiar(pos);
        assertEquals("cascarilla = masa perdida", perdida, cascarilla);
        assertEquals("bloque limpio sin oxidación", 0.0, mundo.oxidacion(pos), 0.0);
        assertEquals("déficit conservado en el bloque", perdida, mundo.perdidaMb(pos));
        double masaRestante = Oxidacion.masaRestanteMb(1296.0, perdida);
        assertEquals("masa restante + cascarilla = masa inicial",
                1296.0, masaRestante + cascarilla * Oxidacion.MB_POR_CASCARILLA, 1e-9);

        // Segundo ciclo: parte de la masa restante; nunca crea masa.
        double ox2 = 100.0;
        int total2 = Oxidacion.perdidaTotalMb(1296.0, perdida, ox2, FRAC);
        assertTrue(total2 > perdida);
        assertTrue("la pérdida acumulada nunca supera el bloque", total2 < 1296);
        int cascarilla2 = mundo.limpiar(pos); // aún 0 de oxidación en mapa real:
        assertEquals(0, cascarilla2);
        mundo.actualizar(pos, ox2, 1296.0, FRAC);
        assertEquals(total2, mundo.perdidaMb(pos));
        int ciclo2 = mundo.limpiar(pos);
        assertEquals(total2 - perdida, ciclo2);
        assertEquals("masa restante + cascarillas de ambos ciclos = total",
                1296.0,
                Oxidacion.masaRestanteMb(1296.0, total2) + (cascarilla + ciclo2) * 1.0, 1e-9);

        // Cascarillas por metal.
        assertEquals("erosionflow:cascarilla_hierro", Oxidacion.cascarillaItemId("iron"));
        assertEquals("erosionflow:cascarilla_hierro", Oxidacion.cascarillaItemId("steel"));
        assertEquals("erosionflow:oxido_cobre", Oxidacion.cascarillaItemId("copper"));
        assertEquals("erosionflow:oxido_cobre", Oxidacion.cascarillaItemId("bronze"));
        assertEquals("erosionflow:cascarilla_metal", Oxidacion.cascarillaItemId("tin"));
        assertEquals("", Oxidacion.cascarillaItemId("gold"));
    }

    @Test
    public void persistenciaNbtDeOxidacionDeBloquesEItems() {
        OxidacionMundo mundo = new OxidacionMundo();
        BlockPos p1 = new BlockPos(10, 64, -3);
        BlockPos p2 = new BlockPos(11, 64, -3);
        mundo.actualizar(p1, 62.5, 1296.0, FRAC);
        // p2 limpio nunca se guarda (datos solo de bloques con oxidación/déficit).
        mundo.actualizar(p2, 0.0, 1296.0, FRAC);
        assertEquals(1, mundo.tamano());
        CompoundTag tag = mundo.save(new CompoundTag());
        OxidacionMundo cargado = OxidacionMundo.load(tag);
        assertEquals(1, cargado.tamano());
        assertEquals(62.5, cargado.oxidacion(p1), 1e-9);
        assertEquals(Oxidacion.perdidaTotalMb(1296.0, 0, 62.5, FRAC), cargado.perdidaMb(p1));
        assertFalse("bloque limpio no tiene datos", cargado.tieneDatos(p2));

        // Ítem: oxidación y déficit sobreviven a guardar/cargar.
        ItemStack lingote = new ItemStack(Items.IRON_INGOT);
        OxidacionNbt.escribirConPerdida(lingote, 75.0, 0, FRAC);
        assertTrue(OxidacionNbt.tieneOxidacion(lingote));
        assertEquals(75.0, OxidacionNbt.oxidacion(lingote), 1e-9);
        assertEquals(Oxidacion.perdidaTotalMb(144.0, 0, 75.0, FRAC), OxidacionNbt.perdidaMb(lingote));
        ItemStack copia = ItemStack.of(lingote.save(new CompoundTag()));
        assertEquals(75.0, OxidacionNbt.oxidacion(copia), 1e-9);
        int cascarilla = OxidacionNbt.limpiarItem(copia);
        assertEquals(Oxidacion.perdidaTotalMb(144.0, 0, 75.0, FRAC), cascarilla);
        assertEquals(0.0, OxidacionNbt.oxidacion(copia), 0.0);
        assertTrue("el déficit del ítem limpio se conserva", OxidacionNbt.perdidaMb(copia) > 0);
    }

    @Test
    public void recursosH3F20LocalizacionRecetasYTexturas32() throws Exception {
        Path raiz = Paths.get("src", "main", "resources");
        // Textura de costra 32x32 y texturas de ítems nuevos 32x32.
        for (String ruta : new String[]{
                "assets/erosionflow/textures/block/metal_oxido.png",
                "assets/erosionflow/textures/item/cascarilla_hierro.png",
                "assets/erosionflow/textures/item/oxido_cobre.png",
                "assets/erosionflow/textures/item/cascarilla_metal.png",
                "assets/erosionflow/textures/item/lima.png"}) {
            Path png = raiz.resolve(ruta);
            assertTrue("falta textura " + ruta, Files.exists(png));
            BufferedImage img = ImageIO.read(png.toFile());
            assertNotNull(img);
            assertEquals(ruta, 32, img.getWidth());
            assertEquals(ruta, 32, img.getHeight());
        }
        // Modelos de ítems.
        for (String id : new String[]{"cascarilla_hierro", "oxido_cobre", "cascarilla_metal", "lima"}) {
            assertTrue(Files.exists(raiz.resolve("assets/erosionflow/models/item/" + id + ".json")));
        }
        // Recetas: limpieza en mesa, lima y cascarilla de hierro al horno.
        assertTrue(Files.exists(raiz.resolve("data/erosionflow/recipes/limpiar_metal_oxidado.json")));
        assertTrue(Files.exists(raiz.resolve("data/erosionflow/recipes/lima.json")));
        Path horno = raiz.resolve("data/erosionflow/recipes/cascarilla_hierro_horno.json");
        assertTrue(Files.exists(horno));
        var receta = JsonParser.parseString(Files.readString(horno, StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals("minecraft:smelting", receta.get("type").getAsString());
        assertEquals("minecraft:iron_nugget", receta.get("result").getAsString());
        // Localización: es_mx = es_es, con tooltip/Jade de oxidación.
        byte[] es = Files.readAllBytes(raiz.resolve("assets/erosionflow/lang/es_es.json"));
        byte[] mx = Files.readAllBytes(raiz.resolve("assets/erosionflow/lang/es_mx.json"));
        assertArrayEquals("es_mx = es_es", es, mx);
        for (String lang : new String[]{"en_us", "es_es"}) {
            var json = JsonParser.parseString(Files.readString(
                    raiz.resolve("assets/erosionflow/lang/" + lang + ".json"),
                    StandardCharsets.UTF_8)).getAsJsonObject();
            for (String clave : new String[]{
                    "tooltip.erosionflow.oxidacion", "jade.erosionflow.oxidacion",
                    "item.erosionflow.cascarilla_hierro", "item.erosionflow.oxido_cobre",
                    "item.erosionflow.cascarilla_metal", "item.erosionflow.lima"}) {
                assertTrue("falta " + clave + " en " + lang, json.has(clave));
                assertFalse(json.get(clave).getAsString().isBlank());
            }
            assertTrue(json.get("tooltip.erosionflow.oxidacion").getAsString().contains("%s"));
            assertTrue(json.get("tooltip.erosionflow.oxidacion").getAsString().contains("%%"));
        }
        var esJson = JsonParser.parseString(Files.readString(
                raiz.resolve("assets/erosionflow/lang/es_es.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        assertTrue(esJson.get("tooltip.erosionflow.oxidacion").getAsString()
                .startsWith("Oxidación: %s %%"));
    }

    @Test
    public void recetaDeMesaLimpiaMetalOxidadoConHerramientaSimple() {
        ItemStack oxidado = new ItemStack(Items.IRON_INGOT);
        OxidacionNbt.escribirConPerdida(oxidado, 100.0, 0, FRAC);
        assertTrue(OxidacionNbt.tieneOxidacion(oxidado));
        InvPrueba inv = new InvPrueba(2);
        inv.setItem(0, oxidado);
        inv.setItem(1, new ItemStack(Items.IRON_PICKAXE));
        LimpiezaMetalRecipe receta = new LimpiezaMetalRecipe(
                new ResourceLocation("erosionflow", "limpiar_metal_oxidado"));
        assertTrue("acepta metal oxidado + herramienta", receta.matches(inv, null));
        ItemStack resultado = receta.assemble(inv, RegistryAccess.EMPTY);
        assertEquals(0.0, OxidacionNbt.oxidacion(resultado), 0.0);
        assertTrue("el ítem limpio conserva el déficit", OxidacionNbt.perdidaMb(resultado) > 0);
        NonNullList<ItemStack> restos = receta.getRemainingItems(inv);
        assertTrue("la herramienta no se consume en la mesa",
                restos.get(1).is(Items.IRON_PICKAXE));
        // Metal limpio no entra en la receta.
        inv.setItem(0, new ItemStack(Items.IRON_INGOT));
        assertFalse(receta.matches(inv, null));
        // Herramienta sola tampoco.
        inv.setItem(0, ItemStack.EMPTY);
        assertFalse(receta.matches(inv, null));
    }

    /** Contenedor mínimo de crafting para probar la receta sin abrir una mesa. */
    private static final class InvPrueba implements CraftingContainer {
        private final ItemStack[] items;
        InvPrueba(int n) { items = new ItemStack[n]; Arrays.fill(items, ItemStack.EMPTY); }
        @Override public int getWidth() { return items.length; }
        @Override public int getHeight() { return 1; }
        @Override public List<ItemStack> getItems() { return List.of(items); }
        @Override public int getContainerSize() { return items.length; }
        @Override public boolean isEmpty() { for (ItemStack s : items) if (!s.isEmpty()) return false; return true; }
        @Override public ItemStack getItem(int i) { return items[i]; }
        @Override public ItemStack removeItem(int i, int n) {
            ItemStack s = items[i]; if (s.isEmpty()) return ItemStack.EMPTY;
            ItemStack out = s.copyWithCount(Math.min(n, s.getCount()));
            s.shrink(out.getCount()); if (s.isEmpty()) items[i] = ItemStack.EMPTY;
            return out;
        }
        @Override public ItemStack removeItemNoUpdate(int i) { ItemStack s = items[i]; items[i] = ItemStack.EMPTY; return s; }
        @Override public void setItem(int i, ItemStack s) { items[i] = s; }
        @Override public void setChanged() {}
        @Override public boolean stillValid(Player p) { return true; }
        @Override public void clearContent() { Arrays.fill(items, ItemStack.EMPTY); }
        @Override public void fillStackedContents(StackedContents contents) {}
    }
}
