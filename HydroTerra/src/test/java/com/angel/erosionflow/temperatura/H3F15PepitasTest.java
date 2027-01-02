package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.canales.CanalColadaDatos;
import com.angel.erosionflow.canales.CanalColadaLogica;
import com.angel.erosionflow.items.CucharonColada;
import com.angel.erosionflow.items.ItemPepitaMetal;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.Assert.*;

/**
 * H3-F15: 1 pepita = 16 mB, 81 pepitas = 1 bloque = 1,296 mB; capacidades
 * nuevas de canal/cucharón/Bessemer (81 pepitas), crisol 162 y moldes 9/81;
 * migración de NBT anterior en mB redondeando a pepita entera con registro;
 * modelo 3×3×9 y ausencia de datos activos en celdas vacías.
 */
public class H3F15PepitasTest extends BootstrapTest {

    @Test
    public void unidadesYEquivalencias() {
        assertEquals(16.0, MetalPepitas.MB_POR_PEPITA, 0.0);
        assertEquals(1, MetalPepitas.pepitasDesdeMb(16.0, "prueba"));
        assertEquals(9, MetalPepitas.PEPITAS_LINGOTE);
        assertEquals(81, MetalPepitas.PEPITAS_BLOQUE);
        assertEquals(1296.0, MetalPepitas.mb(81), 0.0);
        assertEquals(144.0, MetalPepitas.mb(9), 0.0);
        assertEquals(81, MetalPepitas.PEPITAS_CANAL);
        assertEquals(81, MetalPepitas.PEPITAS_CUCHARON);
        assertEquals(81, MetalPepitas.PEPITAS_BESSEMER);
        assertEquals(162, MetalPepitas.PEPITAS_CRISOL);
        assertEquals(2592.0, MetalPepitas.mb(162), 0.0);
        assertEquals(9, MetalPepitas.PEPITAS_MOLDE_LINGOTE);
        assertEquals(81, MetalPepitas.PEPITAS_MOLDE_BLOQUE);
        // Migración trunca hacia abajo (floor) cuando el mB antiguo no era múltiplo de 16: nunca crea metal
        assertEquals(62, MetalPepitas.pepitasDesdeMb(1000.0, "prueba"));
        assertEquals(992.0, MetalPepitas.mb(62), 0.0);
        assertTrue(MetalPepitas.mb(MetalPepitas.pepitasDesdeMb(1000.0, "prueba")) <= 1000.0);
        assertEquals(0, MetalPepitas.pepitasDesdeMb(-5, "prueba"));
        assertEquals(0, MetalPepitas.redondearPepitas(Double.NaN));
        // Desglose exacto conservando la masa
        for (int p = 0; p <= 81; p++) {
            MetalPepitas.Desglose d = MetalPepitas.desglose(p);
            assertEquals("desglose conserva " + p, p, d.totalPepitas());
        }
        assertEquals(1, MetalPepitas.desglose(81).bloques());
        assertEquals(3, MetalPepitas.desglose(27).lingotes());
        assertEquals(4, MetalPepitas.desglose(4).pepitas());
        assertEquals(2, MetalPepitas.desglose(20).lingotes());
        assertEquals(2, MetalPepitas.desglose(20).pepitas());
    }

    @Test
    public void modeloVoxel3x3x9YCapasSuperiores() {
        assertEquals(9, MetalPepitas.CAPAS_VOXEL);
        assertEquals(3, MetalPepitas.ANCHO_VOXEL);
        // 81 voxels distintos que cubren exactamente 9 capas × 3×3
        boolean[][][] visto = new boolean[9][3][3];
        for (int i = 0; i < 81; i++) {
            int[] p = MetalPepitas.posicionVoxel(i);
            assertTrue(p[0] >= 0 && p[0] < 3 && p[1] >= 0 && p[1] < 9 && p[2] >= 0 && p[2] < 3);
            assertFalse("voxel repetido", visto[p[1]][p[2]][p[0]]);
            visto[p[1]][p[2]][p[0]] = true;
        }
        // 4, 13, 22 y 45 pepitas: capa superior = pepitas % 9; altura = pepitas/81
        assertEquals(4, MetalPepitas.pepitasCapaSuperior(4));
        assertEquals(4, MetalPepitas.pepitasCapaSuperior(13));
        assertEquals(4, MetalPepitas.pepitasCapaSuperior(22));
        assertEquals(0, MetalPepitas.pepitasCapaSuperior(27));
        assertEquals(0, MetalPepitas.pepitasCapaSuperior(45));
        assertEquals(4.0f / 81.0f, MetalPepitas.alturaParcial(4), 1e-6);
        assertEquals(40.0f / 81.0f, MetalPepitas.alturaParcial(40), 1e-6);
        assertEquals(1.0f, MetalPepitas.alturaParcial(81), 0.0);
        assertEquals(MetalPepitas.FormaSolida.SALPICADURA, MetalPepitas.formaAlSolidificar(1));
        assertEquals(MetalPepitas.FormaSolida.SALPICADURA, MetalPepitas.formaAlSolidificar(8));
        assertEquals(MetalPepitas.FormaSolida.PLANCHA, MetalPepitas.formaAlSolidificar(9));
        assertEquals(MetalPepitas.FormaSolida.PLANCHA, MetalPepitas.formaAlSolidificar(80));
        assertEquals(MetalPepitas.FormaSolida.BLOQUE, MetalPepitas.formaAlSolidificar(81));
    }

    @Test
    public void nivelesLegadosSeMigranSinPerderMetalSalvoRedondeo() {
        assertEquals(81, MetalPepitas.pepitasDesdeNivelLegado(0));
        assertEquals(7, MetalPepitas.pepitasDesdeNivelLegado(1));
        assertEquals(1, MetalPepitas.pepitasDesdeNivelLegado(7));
        assertEquals(8, MetalPepitas.pepitasDesdeNivelLegado(8));
        assertEquals(1, MetalPepitas.pepitasDesdeNivelLegado(15));
        assertEquals(0, MetalPepitas.nivelLegado(81));
        for (int p = 1; p <= 8; p++) {
            assertEquals(p, MetalPepitas.pepitasDesdeNivelLegado(MetalPepitas.nivelLegado(p)));
        }
    }

    @Test
    public void migracionNBTdeCanalYCucharon() {
        // Canal antiguo en mB: 1,000 mB -> 62 pepitas (992 mB), truncando con aviso en el log.
        CompoundTag canalViejo = new CompoundTag();
        canalViejo.putString(CanalColadaDatos.K_MATERIAL, "copper");
        canalViejo.putDouble(CanalColadaDatos.K_MB, 1000.0);
        canalViejo.putDouble(CanalColadaDatos.K_TEMP, 1250.0);
        CanalColadaDatos canal = CanalColadaDatos.deNBT(canalViejo);
        assertEquals("copper", canal.material());
        assertEquals(62, canal.pepitas());
        assertEquals(992.0, canal.mb(), 1e-9);
        assertEquals(1250.0, canal.tempC(), 1e-9);
        assertTrue(canal.tieneMetalLiquido());
        // Al escribir se usa la cuenta nueva en pepitas y se quita la clave mB legada.
        CompoundTag nuevo = new CompoundTag();
        canal.escribirNBT(nuevo);
        assertEquals(62, nuevo.getInt(CanalColadaDatos.K_PEPITAS));
        assertFalse(nuevo.contains(CanalColadaDatos.K_MB));
        // Canal vacío: sin ninguna clave propia
        CompoundTag vacioTag = new CompoundTag();
        new CanalColadaDatos().escribirNBT(vacioTag);
        assertEquals(0, vacioTag.size());

        // Cucharón antiguo en mB
        ItemStack cucharon = new ItemStack(net.minecraft.world.item.Items.PAPER);
        CompoundTag t = cucharon.getOrCreateTag();
        t.putString(CucharonColada.TAG_MATERIAL, "iron");
        t.putDouble(CucharonColada.TAG_MB, 1000.0);
        t.putDouble(CucharonColada.TAG_TEMP, 1550.0);
        assertEquals(62, CucharonColada.pepitas(cucharon));
        assertEquals(992.0, CucharonColada.masaMb(cucharon), 1e-9);
        // Nuevo formato exacto: 81 pepitas = 1,296 mB
        CucharonColada.setContenidoPepitas(cucharon, "iron", 81, 1550, "");
        assertEquals(81, CucharonColada.pepitas(cucharon));
        assertEquals(1296.0, CucharonColada.masaMb(cucharon), 1e-9);
        assertTrue(cucharon.getTag().contains(CucharonColada.TAG_PEPITAS));
        assertFalse(cucharon.getTag().contains(CucharonColada.TAG_MB));
        CucharonColada.vaciar(cucharon);
        assertFalse(cucharon.hasTag());
        // Compatibilidad: setContenido en mB trunca a pepitas (1,296 exacto = 81)
        CucharonColada.setContenido(cucharon, "iron", 1296, 1550, "");
        assertEquals(81, CucharonColada.pepitas(cucharon));
    }

    @Test
    public void capacidadesNuevasYDocumentacion() throws Exception {
        assertEquals(1296.0, CanalColadaLogica.CAPACIDAD_DEFECTO_MB, 0.0);
        assertEquals(81, CanalColadaLogica.CAPACIDAD_PEPITAS);
        assertEquals(240.0, CanalColadaLogica.CAUDAL_DEFECTO_MB, 0.0);
        assertEquals(15, CanalColadaLogica.CAUDAL_PEPITAS);
        assertEquals(81, CucharonColada.PEPITAS_CAPACIDAD);
        assertEquals(1296.0, CucharonColada.CAPACIDAD_MB, 0.0);
        assertEquals(1296.0, com.angel.erosionflow.bessemer.BessemerLogica.CAPACIDAD_DEFECTO_MB, 0.0);
        assertEquals(81, com.angel.erosionflow.bessemer.BessemerLogica.CAPACIDAD_PEPITAS);
        assertEquals(16.0, com.angel.erosionflow.bessemer.BessemerLogica.CAUDAL_DEFECTO_MB_TICK, 0.0);
        assertEquals(1, com.angel.erosionflow.bessemer.BessemerLogica.CAUDAL_PEPITAS_TICK);
        assertEquals(9, com.angel.erosionflow.blocks.MoldBlock.Tipo.LINGOTE.capacidadPepitas());
        assertEquals(81, com.angel.erosionflow.blocks.MoldBlock.Tipo.BLOQUE.capacidadPepitas());
        assertEquals(144.0, com.angel.erosionflow.blocks.MoldBlock.Tipo.LINGOTE.capacidadMb(), 0.0);
        assertEquals(1296.0, com.angel.erosionflow.blocks.MoldBlock.Tipo.BLOQUE.capacidadMb(), 0.0);

        // El recurso de idioma se mantiene idéntico y sin referencias a LinePipes
        Path lang = Paths.get("src/main/resources/assets/erosionflow/lang");
        assertArrayEquals(Files.readAllBytes(lang.resolve("es_es.json")),
                Files.readAllBytes(lang.resolve("es_mx.json")));
        String cfg = Files.readString(Paths.get("src/main/java/com/angel/erosionflow/config/EFConfig.java"),
                StandardCharsets.UTF_8);
        assertTrue(cfg.contains("\"canalCapacidadMb\", 1296.0"));
        assertTrue(cfg.contains("\"bessemerCapacidadMb\", 1296.0"));
        assertTrue(cfg.contains("\"bessemerCaudalSangradoMb\", 16.0"));
    }

    @Test
    public void celdaVaciaNoConservaDatosYRegistroDeMesura() throws Exception {
        String be = Files.readString(Paths.get("src/main/java/com/angel/erosionflow/multiblock",
                "MoltenMetalBlockEntity.java"), StandardCharsets.UTF_8);
        assertTrue(be.contains("tag.remove(TAG_PEPITAS)"));
        assertTrue(be.contains("tag.remove(TAG_TEMP)"));
        String bloque = Files.readString(Paths.get("src/main/java/com/angel/erosionflow/blocks",
                "MoltenMetalBlock.java"), StandardCharsets.UTF_8);
        assertTrue("el bloque de celda usa EntityBlock y no tickea por bloque",
                bloque.contains("EntityBlock") && bloque.contains("return null;"));
        assertTrue(bloque.contains("getRenderShape") && bloque.contains("INVISIBLE"));
        // Item de pepita existente con textura 32×32
        assertTrue(Files.exists(Paths.get("src/main/resources/assets/erosionflow/textures/item/metal_nugget.png")));
        assertFalse(ItemPepitaMetal.crearCon(net.minecraft.world.item.Items.STONE, "iron", 5).isEmpty());
    }
}
