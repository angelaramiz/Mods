package com.angel.erosionflow;

import com.angel.erosionflow.blocks.MoldBlock;
import com.angel.erosionflow.cobre.AtributosHerramientas;
import com.angel.erosionflow.cobre.AtributosHerramientas.Metal;
import com.angel.erosionflow.cobre.AtributosHerramientas.Tipo;
import com.angel.erosionflow.cobre.ColadaLogica;
import com.angel.erosionflow.cobre.FiloHerramienta;
import com.angel.erosionflow.items.HerramientasCobre;
import com.angel.erosionflow.temperatura.VentanaForja;
import com.angel.erosionflow.materiales.Materiales;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.*;

/** H18-F2: colada abierta, herramientas de cobre vs bronce, filo y fabricación manual. */
public class EdadCobreF2Test extends BootstrapTest {

    @Test
    public void coladaConservaMbYSolidificaAlEnfriar() {
        double cap = MoldBlock.Tipo.LINGOTE.capacidadMb();
        assertEquals(144.0, cap, 1e-9);
        assertEquals(144.0, MoldBlock.Tipo.BARRA.capacidadMb(), 1e-9);
        // de 216 mB de la fuente se vierten 144 y quedan 72 en la fuente
        ColadaLogica.Vertido v = ColadaLogica.verter(0, cap, 216.0, "", "copper");
        assertTrue(v.aceptado());
        assertEquals(144.0, v.mBVertido(), 1e-9);
        assertEquals(72.0, v.mBRestoFuente(), 1e-9);
        assertEquals(216.0, v.mBVertido() + v.mBRestoFuente(), 1e-9);
        assertTrue(ColadaLogica.lleno(144.0, cap));
        // molde lleno rechaza más vertido
        assertFalse(ColadaLogica.verter(144.0, cap, 72.0, "copper", "copper").aceptado());
        // mezcla de metal distinto rechazada
        assertFalse(ColadaLogica.verter(0, cap, 144.0, "copper", "tin").aceptado());
        // vertido parcial no solidifica como pieza completa
        assertFalse(ColadaLogica.lleno(72.0, cap));
        ColadaLogica.Vertido v2 = ColadaLogica.verter(72.0, cap, 72.0, "copper", "copper");
        assertTrue(v2.aceptado());
        assertEquals(72.0, v2.mBVertido(), 1e-9);
        assertEquals(0.0, v2.mBRestoFuente(), 1e-9);
        // solidificación con la tabla H1 (cobre 1,085 °C)
        double fusion = Materiales.tablaActiva().porId("copper").orElseThrow().fusionC();
        assertTrue(ColadaLogica.solidifica(20, fusion));
        assertTrue(ColadaLogica.solidifica(1084.9, fusion));
        assertFalse(ColadaLogica.solidifica(1085.0, fusion));
        // piezas resultantes
        assertEquals("erosionflow:copper_bar", ColadaLogica.itemResultante(MoldBlock.Tipo.BARRA, "copper"));
        assertEquals("minecraft:copper_ingot", ColadaLogica.itemResultante(MoldBlock.Tipo.LINGOTE, "copper"));
        assertEquals("erosionflow:copper_plate", ColadaLogica.itemResultante(MoldBlock.Tipo.LAMINA, "copper"));
        assertEquals("minecraft:copper_block", ColadaLogica.itemResultante(MoldBlock.Tipo.BLOQUE, "copper"));
        assertEquals("erosionflow:bronze_ingot", ColadaLogica.itemResultante(MoldBlock.Tipo.BARRA, "bronze"));
    }

    @Test
    public void cobreEsMasBlandoQueBronceEnTodasLasHerramientas() {
        for (Tipo tipo : Tipo.values()) {
            assertTrue("cobre debe ser más blando que bronce en " + tipo,
                    AtributosHerramientas.cobreMasBlandoQueBronce(tipo));
            AtributosHerramientas.Atributos c = AtributosHerramientas.cobre(tipo);
            AtributosHerramientas.Atributos b = AtributosHerramientas.bronce(tipo);
            assertTrue(c.durabilidad() < b.durabilidad());
            assertTrue(c.velocidad() < b.velocidad());
            assertTrue(c.danio() < b.danio());
            assertTrue(c.nivel() <= b.nivel());
        }
        // los tiers reales siguen los mismos atributos
        assertTrue(HerramientasCobre.COBRE.getUses() < HerramientasCobre.BRONCE.getUses());
        assertTrue(HerramientasCobre.COBRE.getSpeed() < HerramientasCobre.BRONCE.getSpeed());
        // pico de cobre lento (no adelanta a la edad del bronce)
        assertTrue("pico de cobre lento", AtributosHerramientas.cobre(Tipo.PICO).velocidad() <= 3.5f);
        assertEquals(401.0, Materiales.tablaActiva().porId("copper").orElseThrow().conduccionTermica(), 1e-9);
        assertEquals(3.0, Materiales.tablaActiva().porId("copper").orElseThrow().dureza(), 1e-9);
        assertEquals(3.0, Materiales.tablaActiva().porId("bronze").orElseThrow().dureza(), 1e-9);
    }

    @Test
    public void ventanaDeForjaDelCobre() {
        VentanaForja.Ventana v = VentanaForja.paraMaterial("copper");
        assertEquals(564.2, v.minC(), 1e-6);
        assertEquals(878.85, v.maxC(), 1e-6);
        assertTrue(VentanaForja.enVentana("copper", 700.0));
        assertTrue(VentanaForja.enVentana("copper", 564.2));
        assertFalse(VentanaForja.enVentana("copper", 500.0));
        assertFalse(VentanaForja.enVentana("copper", 900.0));
    }

    @Test
    public void filoSeDesgastaConUsoRealYSeAfilaSinRepararDurabilidad() {
        assertEquals(FiloHerramienta.FILO_MAX, FiloHerramienta.leer(new ItemStack(Items.IRON_PICKAXE)));
        ItemStack stack = new ItemStack(Items.IRON_PICKAXE);
        stack.setDamageValue(10);
        assertEquals(100, FiloHerramienta.leer(stack));
        FiloHerramienta.escribir(stack, 20);
        assertEquals(20, FiloHerramienta.leer(stack));
        // persistencia en NBT del ítem
        CompoundTag nbt = stack.save(new CompoundTag());
        ItemStack cargado = ItemStack.of(nbt);
        assertEquals(20, FiloHerramienta.leer(cargado));
        assertEquals(10, cargado.getDamageValue());
        // afilar +40 sin pasar de 100 y sin tocar la durabilidad
        assertEquals(60, FiloHerramienta.afilar(20));
        assertEquals(100, FiloHerramienta.afilar(80));
        assertFalse(FiloHerramienta.puedeAfilar(100));
        assertTrue(FiloHerramienta.puedeAfilar(99));
        // uso real: 4 puntos por bloque roto, 25 usos para desafilar del todo
        int filo = 100;
        for (int i = 0; i < 25; i++) filo = FiloHerramienta.usar(filo);
        assertEquals(0, filo);
        assertEquals(0, FiloHerramienta.usar(0));
        // la velocidad de minado baja con el filo
        assertTrue(FiloHerramienta.multiplicadorVelocidad(100) > FiloHerramienta.multiplicadorVelocidad(20));
        assertTrue(FiloHerramienta.multiplicadorVelocidad(20) > FiloHerramienta.multiplicadorVelocidad(0));
        // no hay decaimiento por tiempo: el valor no cambia salvo usar/afilar
        FiloHerramienta.escribir(stack, 64);
        assertEquals(64, FiloHerramienta.leer(stack));
        FiloHerramienta.escribir(stack, 100);
        assertFalse(stack.getTag() != null && stack.getTag().contains(FiloHerramienta.TAG));
        // ids afilables
        assertTrue(FiloHerramienta.esHerramientaAfilable("erosionflow:copper_pickaxe"));
        assertTrue(FiloHerramienta.esHerramientaAfilable("erosionflow:bronze_hammer"));
        assertFalse(FiloHerramienta.esHerramientaAfilable("erosionflow:hammer"));
        assertFalse(FiloHerramienta.esHerramientaAfilable("minecraft:iron_pickaxe"));
    }

    @Test
    public void todaLaFabricacionDeLaEdadEsManualYSinAutomatizacion() throws Exception {
        Path recetas = Paths.get("src", "main", "resources", "data", "erosionflow", "recipes");
        Set<String> h18Recipes = Set.of("mold_bar", "whetstone", "copper_pickaxe", "copper_axe",
                "copper_shovel", "copper_hoe", "copper_hammer");
        for (String nombre : h18Recipes) {
            JsonObject r = JsonParser.parseString(Files.readString(
                    recetas.resolve(nombre + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
            String type = r.get("type").getAsString();
            assertTrue(nombre + " debe ser crafteo manual, no " + type, type.startsWith("minecraft:crafting_"));
            assertNotEquals("erosionflow:scaffold", type);
        }
        // las herramientas de bronce no tienen receta (solo creativo; H8 las fabrica)
        for (Tipo tipo : Tipo.values()) {
            assertFalse("bronce no debe tener receta en H18: " + tipo,
                    Files.exists(recetas.resolve("bronze_" + tipo.sufijo() + ".json")));
        }
        // ninguna receta de máquina (scaffold) usa ítems de H18
        List<String> prohibidos = List.of("copper_bar", "copper_pickaxe", "copper_axe", "copper_shovel",
                "copper_hoe", "copper_hammer", "bronze_pickaxe", "copper_frame", "copper_rivet");
        try (var archivos = Files.list(recetas)) {
            for (Path json : archivos.filter(p -> p.toString().endsWith(".json")).toList()) {
                JsonObject r = JsonParser.parseString(Files.readString(json, StandardCharsets.UTF_8)).getAsJsonObject();
                if (!r.has("type") || !"erosionflow:scaffold".equals(r.get("type").getAsString())) continue;
                String txt = r.toString();
                for (String p : prohibidos) {
                    assertFalse(json.getFileName() + " automatiza " + p, txt.contains("\"erosionflow:" + p + "\""));
                }
            }
        }
    }

    @Test
    public void hornosYPilaNoExponenInventarioAAutomatizacion() throws Exception {
        // Sin capability de inventario ni tolvas: los bloque/BlockEntity de H18-F1/F2
        // no implementan IItemHandler ni referencian ITEM_HANDLER.
        Path root = Paths.get("src", "main", "java", "com", "angel", "erosionflow");
        for (String rel : new String[]{"blocks/ClayKilnBlock.java", "multiblock/ClayKilnBlockEntity.java",
                "blocks/CarbonizationPileBlock.java", "blocks/CarbonizationPileBlockEntity.java",
                "blocks/WhetstoneBlock.java", "blocks/MoldBlock.java", "multiblock/MoldBlockEntity.java"}) {
            String src = Files.readString(root.resolve(rel), StandardCharsets.UTF_8);
            assertFalse(rel + " no debe usar IItemHandler", src.contains("IItemHandler"));
            assertFalse(rel + " no debe usar ITEM_HANDLER", src.contains("ITEM_HANDLER"));
            assertFalse(rel + " no debe usar CapabilityManager", src.contains("CapabilityManager"));
        }
    }
}
