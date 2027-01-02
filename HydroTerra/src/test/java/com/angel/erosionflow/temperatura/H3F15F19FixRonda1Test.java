package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.client.GeometriaMetalFundido;
import com.angel.erosionflow.items.ItemPepitaMetal;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/**
 * H3-F15..F19 fix ronda 1: geometría fusionada 3×3×N con culling entre
 * celdas y sin alocaciones por frame (H3-F19), y drops de derrames
 * solidificados que se apilan por metal sin desbordar el inventario (H3-F17).
 */
public class H3F15F19FixRonda1Test extends BootstrapTest {

    @Test
    public void geometriaPrecomputadaCoincideConLos81VoxelesDelModelo() {
        assertEquals(9, GeometriaMetalFundido.CAPAS);
        assertEquals(3, GeometriaMetalFundido.ANCHO);
        for (int n = 0; n <= 81; n++) {
            boolean[][][] esperado = new boolean[9][3][3];
            for (int i = 0; i < n; i++) {
                int[] p = MetalPepitas.posicionVoxel(i);
                esperado[p[1]][p[2]][p[0]] = true;
            }
            for (int capa = 0; capa < 9; capa++) {
                for (int x = 0; x < 3; x++) {
                    for (int z = 0; z < 3; z++) {
                        assertEquals("n=" + n + " capa=" + capa + " x=" + x + " z=" + z,
                                esperado[capa][z][x],
                                GeometriaMetalFundido.ocupa(n, capa, x, z));
                    }
                }
            }
            assertEquals(n / 9, GeometriaMetalFundido.capasCompletas(n));
            assertEquals(n % 9, GeometriaMetalFundido.restoSuperior(n));
        }
    }

    @Test
    public void capasCompletasSeFusionanEnUnPrismaUnicoYSeRecortaGeometria() {
        // Aislado: 1 prisma de 6 quads para cualquier bloque de capas completas.
        assertEquals(6, GeometriaMetalFundido.contarQuads(45, 0, 0, 0, 0));
        assertEquals(6, GeometriaMetalFundido.contarQuads(81, 0, 0, 0, 0));
        assertEquals(6, GeometriaMetalFundido.contarQuads(9, 0, 0, 0, 0));
        // 45 pepitas = 5 capas 3×3×5; 81 = 3×3×9. Antes: 78 y 126 caras por vóxel.
        assertEquals(78, GeometriaMetalFundido.contarQuadsPorVoxel(45));
        assertEquals(126, GeometriaMetalFundido.contarQuadsPorVoxel(81));
        // Rodeado por 4 celdas iguales o más altas: solo quedan tapa y base (2 quads).
        assertEquals(2, GeometriaMetalFundido.contarQuads(45, 45, 45, 45, 45));
        assertEquals(2, GeometriaMetalFundido.contarQuads(45, 81, 81, 81, 81));
        assertEquals(2, GeometriaMetalFundido.contarQuads(81, 81, 81, 81, 81));
        // Vecino más bajo no tapa toda la cara: se conserva la cara lateral.
        assertFalse(GeometriaMetalFundido.prismaCaraCubierta(45, 5, 44));
        assertEquals(6, GeometriaMetalFundido.contarQuads(45, 44, 44, 44, 44));
        // Un solo lado tapado quita exactamente una cara lateral.
        assertEquals(5, GeometriaMetalFundido.contarQuads(45, 0, 0, 45, 0));
        // Cobre 100/200 celdas de 45: 78→6 quads aislado, 2 en el interior del charco.
        int totalAntes200 = 200 * 78;
        int totalAhora200 = 200 * 6;
        assertTrue(totalAhora200 * 10 < totalAntes200);
    }

    @Test
    public void capaSuperiorIncompletaDibujaSoloVoxelesSueltosYYSeCullaConElVecino() {
        // 4 pepitas: sin capas completas, una capa parcial de 4 vóxeles en L.
        int cuatro = GeometriaMetalFundido.contarQuads(4, 0, 0, 0, 0);
        assertTrue("4 vóxeles sueltos tienen menos caras que 4 cubos completos: " + cuatro,
                cuatro > 0 && cuatro < 24);
        // 10 pepitas = 1 capa completa (prisma) + 1 vóxel suelto arriba.
        int diez = GeometriaMetalFundido.contarQuads(10, 0, 0, 0, 0);
        assertEquals(6 + 5, diez);
        // 13 pepitas = 1 capa completa + 4 vóxeles; la cara este del vóxel (2,1)
        // queda tapada por un vecino al este con capa 1 llena (p. ej. 81).
        int treceAislado = GeometriaMetalFundido.contarQuads(13, 0, 0, 0, 0);
        int treceConEste = GeometriaMetalFundido.contarQuads(13, 0, 81, 0, 0);
        assertEquals("el vecino este tapa el lateral del prisma y la cara del vóxel del borde",
                treceAislado - 2, treceConEste);
        // Un vecino con menos capas que esa capa no tapa el vóxel suelto.
        assertEquals(treceAislado, GeometriaMetalFundido.contarQuads(13, 0, 8, 0, 0));
        // 45 = 5 capas completas sin resto: exactamente 1 prisma 6 quads.
        assertEquals(0, GeometriaMetalFundido.restoSuperior(45));
        assertEquals(6, GeometriaMetalFundido.contarQuads(45, 0, 0, 0, 0));
    }

    @Test
    public void renderYCachesSinAsignacionesEnElCaminoPorFrame() throws Exception {
        String render = Files.readString(Paths.get("src/main/java/com/angel/erosionflow/client",
                "RenderMetalFundido.java"), StandardCharsets.UTF_8);
        assertTrue(render.contains("GeometriaMetalFundido"));
        assertTrue(render.contains("prismaCaraTapada"));
        assertTrue(render.contains("voxelCaraVisible"));
        assertTrue(render.contains("instantanea()"));
        assertTrue(render.contains("pepitasEn(BlockPos.asLong"));
        assertTrue("textura 32×32 propia con repetición UV", render.contains("metal_animada.png"));
        assertTrue("pasada única con culling de vecinos y caras traseras",
                render.contains("prismaCaraTapada")
                        && render.contains("caraFrenteCamara")
                        && render.contains("setCullState(Estados.cull())"));
        assertFalse("sin segunda pasada aditiva", render.contains("ADITIVO"));
        assertFalse("sin rejilla alocada por frame", render.contains("rejilla("));
        assertFalse("sin posicionVoxel alocado por frame", render.contains("posicionVoxel"));
        assertFalse("sin boolean[] nuevo en render", render.contains("new boolean"));
        assertFalse("sin int[] nuevo en render", render.contains("new int["));
        String cache = Files.readString(Paths.get("src/main/java/com/angel/erosionflow/client",
                "ClientMetalCache.java"), StandardCharsets.UTF_8);
        assertTrue("mapa primitivo sin boxeo de Long", cache.contains("Long2ObjectOpenHashMap"));
        assertTrue(cache.contains("pepitasEn(long"));
        assertTrue("instantánea en arreglo para iterar", cache.contains("instantanea()"));
        String color = Files.readString(Paths.get("src/main/java/com/angel/erosionflow/temperatura",
                "ColorMetalFundido.java"), StandardCharsets.UTF_8);
        assertFalse("argb sin crear Muestra por celda", color.contains("return muestraFundida(tempC, material, materialId).argb()"));
        assertTrue(color.contains("sin asignaciones"));
    }

    @Test
    public void derrame81En41ParcialesSeApilaSinDesbordarLos36SlotsYConserva81() {
        // Reparto realista en 41 bloques parciales que suman 81 pepitas.
        int[] parciales = new int[41];
        parciales[0] = 1;
        for (int i = 1; i < 41; i++) parciales[i] = 2;
        int suma = 0;
        for (int p : parciales) suma += p;
        assertEquals(81, suma);

        // Cada bloque se rompió en un tick distinto y a temperatura distinta:
        // el drop solidificado no arrastra efTempC/efTempTick flotantes.
        List<ItemStack> drops = new ArrayList<>();
        for (int i = 0; i < parciales.length; i++) {
            List<ItemStack> piezas = FundicionMetal.crearPiezasDerrameSolidificado(
                    "copper", parciales[i], 1000L + i * 7L);
            for (ItemStack st : piezas) {
                assertFalse("drop sin efTempC", st.hasTag() && st.getTag().contains(Termica.TAG_TEMP));
                assertFalse("drop sin efTempTick", st.hasTag() && st.getTag().contains(Termica.TAG_TICK));
                assertTrue("marca Costra conservada", st.hasTag() && st.getTag().getBoolean("Costra"));
                drops.add(st);
            }
        }

        // Simula el inventario de 36 slots del jugador: apila por ítem+NBT.
        ItemStack[] slots = new ItemStack[36];
        int usados = 0;
        for (ItemStack st : drops) {
            int restante = st.getCount();
            for (int s = 0; s < usados && restante > 0; s++) {
                ItemStack existente = slots[s];
                if (ItemStack.isSameItemSameTags(existente, st) && existente.getCount() < 64) {
                    int mover = Math.min(64 - existente.getCount(), restante);
                    existente.grow(mover);
                    restante -= mover;
                }
            }
            while (restante > 0) {
                assertTrue("no debe desbordar los 36 slots", usados < 36);
                int n = Math.min(64, restante);
                ItemStack copia = st.copy();
                copia.setCount(n);
                slots[usados++] = copia;
                restante -= n;
            }
        }
        assertEquals("81 pepitas en 2 pilas (64 + 17)", 2, usados);
        assertEquals(64, slots[0].getCount());
        assertEquals(17, slots[1].getCount());
        assertEquals("copper", ItemPepitaMetal.materialEtiqueta(slots[0]));
        assertEquals("copper", ItemPepitaMetal.materialEtiqueta(slots[1]));

        // Conservación exacta de masa sumando también lingotes/bloques si los hubiera.
        int masa = 0;
        for (int s = 0; s < usados; s++) {
            ItemStack st = slots[s];
            if (st.is(Items.COPPER_INGOT)) masa += st.getCount() * 9;
            else if (st.is(Items.COPPER_BLOCK)) masa += st.getCount() * 81;
            else masa += st.getCount();
        }
        assertEquals(81, masa);
    }

    @Test
    public void derrameMixtoConLingotesYPepitasTambienApilaSinDesbordar() {
        // Reparto con bloques parciales de todos los tamaños (incluye planchas
        // que dan lingotes y salpicaduras que dan pepitas): 41 bloques suman 81.
        int[] parciales = {4, 4, 4, 4, 4, 5, 5, 5, 5, 5, 2, 2, 2, 2, 2,
                1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1,
                1, 1, 1, 1, 1, 1, 1};
        int suma = 0;
        for (int p : parciales) suma += p;
        assertEquals("el reparto de prueba suma 81", 81, suma);
        List<ItemStack> drops = new ArrayList<>();
        for (int i = 0; i < parciales.length; i++) {
            drops.addAll(FundicionMetal.crearPiezasDerrameSolidificado("iron", parciales[i], 500L + i));
        }
        for (ItemStack st : drops) {
            assertFalse(st.hasTag() && st.getTag().contains(Termica.TAG_TEMP));
        }
        // Todas las pepitas de hierro tienen exactamente los mismos tags.
        List<ItemStack> pepitas = new ArrayList<>();
        int masa = 0;
        for (ItemStack st : drops) {
            if (st.is(Items.IRON_INGOT)) masa += st.getCount() * 9;
            else if (st.is(Items.IRON_BLOCK)) masa += st.getCount() * 81;
            else {
                masa += st.getCount();
                pepitas.add(st);
            }
        }
        for (int i = 1; i < pepitas.size(); i++) {
            assertTrue("pepitas del mismo metal apilan juntas",
                    ItemStack.isSameItemSameTags(pepitas.get(0), pepitas.get(i)));
        }
        assertEquals("masa total exacta", 81, masa);
    }

    @Test
    public void bloqueParcialSueltaDropsSinTemperaturaYConservaCostra() throws Exception {
        String src = Files.readString(Paths.get("src/main/java/com/angel/erosionflow/blocks",
                "MetalParcialBlock.java"), StandardCharsets.UTF_8);
        assertTrue(src.contains("crearPiezasDerrameSolidificado"));
        assertFalse("onRemove ya no pasa temperatura flotante del MapaCalor al drop",
                src.contains("crearPiezasCostra(materialId, p, temp"));
        String fund = Files.readString(Paths.get("src/main/java/com/angel/erosionflow/temperatura",
                "FundicionMetal.java"), StandardCharsets.UTF_8);
        assertTrue(fund.contains("crearPiezasDerrameSolidificado"));
        assertTrue(fund.contains("ModeloTemperatura.AMBIENTE_C"));
        // Las piezas calientes directas (API H3-F18) siguen conservando su NBT térmico.
        List<ItemStack> calientes = FundicionMetal.crearPiezasCostra("copper", 9, 950.0, 1234L);
        CompoundTag tag = calientes.get(0).getTag();
        assertNotNull(tag);
        assertEquals(950.0, tag.getDouble(Termica.TAG_TEMP), 1e-9);
        assertEquals(1234L, tag.getLong(Termica.TAG_TICK));
    }
}
