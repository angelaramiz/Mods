package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.items.ItemPepitaMetal;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Set;

import static org.junit.Assert.*;

/**
 * H3-F13 (adenda H3-F15): el flujo no-fuente de metal fundido que solidifica
 * no desaparece; suelta pepitas equivalentes a su nivel de líquido (1–8),
 * cada una de 16 mB y con su material conservado en NBT.
 */
public class PepitasFlujoTest extends BootstrapTest {

    @Test
    public void nivelDeFlujoDaPepitasEquivalentes() {
        // Fuente (level legado 0) no suelta pepitas: solidifica como bloque entero.
        assertEquals(0, PepitasFlujo.pepitasParaNivel(0));
        assertEquals(0, PepitasFlujo.pepitasParaNivel(-1));
        assertEquals(0, PepitasFlujo.nivelLlenado(0));
        // El level legado de Minecraft es inverso al llenado: 1 = casi lleno (7/8)
        // … 7 = casi vacío (1/8). Pepitas = nivel de llenado.
        for (int level = 1; level <= 7; level++) {
            int llenado = 8 - level;
            assertEquals("level " + level, llenado, PepitasFlujo.nivelLlenado(level));
            assertEquals("level " + level, llenado, PepitasFlujo.pepitasParaNivel(level));
        }
        // Cayendo (8..15): level 8 = lleno (8 pepitas) … level 15 = 1 pepita.
        for (int level = 8; level <= 15; level++) {
            int llenado = 16 - level;
            assertEquals("level " + level, llenado, PepitasFlujo.nivelLlenado(level));
            assertEquals("level " + level, llenado, PepitasFlujo.pepitasParaNivel(level));
        }
        // Charco natural de una fuente (4 celdas level 2, 8 level 4, 12 level 6):
        // 4×6 + 8×4 + 12×2 = 80 pepitas (no se inventa metal extra).
        int totalCharco = 4 * PepitasFlujo.pepitasParaNivel(2)
                + 8 * PepitasFlujo.pepitasParaNivel(4)
                + 12 * PepitasFlujo.pepitasParaNivel(6);
        assertEquals(80, totalCharco);
        assertEquals(8, PepitasFlujo.MAX_PEPITAS_POR_CELDA);
        assertEquals(16.0, PepitasFlujo.MB_POR_PEPITA, 1e-9);
        assertEquals(16.0, PepitasFlujo.masaMb(1), 1e-9);
        assertEquals(128.0, PepitasFlujo.masaMb(8), 1e-9);
        // 81 pepitas equivalen al bloque de 1,296 mB de H3-F15.
        assertEquals(1296.0, PepitasFlujo.masaMb(81), 1e-9);
    }

    @Test
    public void pepitaConservaMaterialCantidadYColor() {
        // Pila de prueba con un ítem vanilla (el registro Forge ya está congelado en JUnit).
        ItemStack base = new ItemStack(net.minecraft.world.item.Items.STONE, 3);
        for (String mat : new String[]{"iron", "gold", "copper", "steel"}) {
            ItemStack pila = ItemPepitaMetal.etiquetar(new ItemStack(net.minecraft.world.item.Items.STONE, 3), mat);
            assertEquals(3, pila.getCount());
            assertEquals(mat, ItemPepitaMetal.materialEtiqueta(pila));
            CompoundTag tag = pila.getTag();
            assertNotNull(tag);
            assertEquals(mat, tag.getString(ItemPepitaMetal.TAG_MATERIAL));
            // Un ítem que no es pepita no pasa por pepita.
            assertEquals("", ItemPepitaMetal.material(pila));
        }
        // Cantidad acotada a una pila válida (1–64); una celda suelta 1–8.
        assertEquals(1, ItemPepitaMetal.cantidadPepitas(0));
        assertEquals(8, ItemPepitaMetal.cantidadPepitas(8));
        assertEquals(64, ItemPepitaMetal.cantidadPepitas(100));
        ItemStack una = ItemPepitaMetal.etiquetar(base.copy(), "iron");
        assertEquals(3, una.getCount());
        // Material ausente o pila vacía -> cadena vacía, sin romper.
        assertEquals("", ItemPepitaMetal.materialEtiqueta(ItemStack.EMPTY));
        assertEquals("", ItemPepitaMetal.material(ItemStack.EMPTY));
        // Colores distintos por metal para distinguir las pepitas en inventario.
        int cIron = ItemPepitaMetal.color("iron");
        int cGold = ItemPepitaMetal.color("gold");
        int cCopper = ItemPepitaMetal.color("copper");
        assertEquals(cIron, ItemPepitaMetal.colorItem(ItemPepitaMetal.etiquetar(base.copy(), "iron"), 0) & 0xFFFFFF);
        assertNotEquals(cIron, cGold);
        assertNotEquals(cGold, cCopper);
        assertNotEquals(cCopper, cIron);
        Set<Integer> colores = Set.of(cIron, cGold, cCopper, ItemPepitaMetal.color("steel"),
                ItemPepitaMetal.color("tin"), ItemPepitaMetal.color("lead"));
        assertEquals(6, colores.size());
        assertEquals(-1, ItemPepitaMetal.colorItem(ItemPepitaMetal.etiquetar(base.copy(), "iron"), 1));
    }

    @Test
    public void laSolidificacionDelFlujoNoBorraElMetal() throws Exception {
        String fundidos = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                "temperatura", "FundidosActivos.java"), StandardCharsets.UTF_8);
        String fundicion = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                "temperatura", "FundicionMetal.java"), StandardCharsets.UTF_8);
        String bloque = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                "blocks", "MoltenMetalBlock.java"), StandardCharsets.UTF_8);
        assertTrue("el flujo no-fuente devuelve sus pepitas al desaparecer/solidificar",
                bloque.contains("FundidosActivos.retirar") && bloque.contains("FundicionMetal.soltarPepitas"));
        assertTrue("la fuente cobra el flujo a su masa (MasaFundido.cobrar)",
                fundidos.contains("MasaFundido.cobrar"));
        assertTrue("la fuente entrega bloque solo si conserva 81 pepitas",
                fundidos.contains("MasaFundido.PEPITAS_POR_BLOQUE")
                        && fundidos.contains("MasaFundido.pepitasFuenteAlSolidificar"));
        assertTrue("al solidificar la fuente se endurece el flujo conectado",
                fundidos.contains("solidificarFlujoConectado"));
        assertTrue("soltarPepitas crea el ítem de pepita",
                fundicion.contains("ItemPepitaMetal.crear"));
        assertTrue("soltarPepitas reparte pilas de hasta 64 sin perder pepitas",
                fundicion.contains("Math.min(64, resto)"));
        // El ítem está registrado y es el que usa la fusión.
        assertTrue(Files.exists(Paths.get("src", "main", "resources", "assets", "erosionflow",
                "models", "item", "metal_nugget.json")));
        assertTrue(Files.exists(Paths.get("src", "main", "resources", "assets", "erosionflow",
                "textures", "item", "metal_nugget.png")));
    }
}
