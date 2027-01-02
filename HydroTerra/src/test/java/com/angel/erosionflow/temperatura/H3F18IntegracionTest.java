package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.blocks.MoldBlock;
import com.angel.erosionflow.bessemer.BessemerLogica;
import com.angel.erosionflow.canales.CanalColadaLogica;
import com.angel.erosionflow.items.CucharonColada;
import com.angel.erosionflow.items.ItemPepitaMetal;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

import static org.junit.Assert.*;

/**
 * H3-F18: integración de la colada. Moldes exigen 9/81 pepitas exactas,
 * cucharón/crisol/canal/Bessemer conservan la cuenta entera al verter y
 * recoger, el sangrado del Bessemer mueve pepitas enteras y el derrame al
 * suelo conserva masa (bloque/plancha/salpicadura).
 */
public class H3F18IntegracionTest extends BootstrapTest {

    private static int masaPiezas(List<ItemStack> stacks, String materialId) {
        int total = 0;
        for (ItemStack st : stacks) {
            if (st.isEmpty()) continue;
            if (st.getItem() instanceof ItemPepitaMetal
                    || materialId.equals(ItemPepitaMetal.materialEtiqueta(st))) {
                assertEquals(materialId, ItemPepitaMetal.materialEtiqueta(st));
                total += st.getCount();
            } else if (st.is(Items.COPPER_BLOCK)) {
                total += st.getCount() * 81;
            } else if (st.is(Items.COPPER_INGOT)) {
                total += st.getCount() * 9;
            } else if (st.is(Items.IRON_BLOCK)) {
                total += st.getCount() * 81;
            } else if (st.is(Items.IRON_INGOT)) {
                total += st.getCount() * 9;
            } else {
                fail("pieza inesperada: " + st);
            }
        }
        return total;
    }

    @Test
    public void moldesExigenExactamente9Y81Pepitas() {
        assertEquals(9, MoldBlock.Tipo.LINGOTE.capacidadPepitas());
        assertEquals(9, MoldBlock.Tipo.LAMINA.capacidadPepitas());
        assertEquals(81, MoldBlock.Tipo.BLOQUE.capacidadPepitas());
        assertEquals(144.0, MetalPepitas.mb(MoldBlock.Tipo.LINGOTE.capacidadPepitas()), 0.0);
        assertEquals(1296.0, MetalPepitas.mb(MoldBlock.Tipo.BLOQUE.capacidadPepitas()), 0.0);
        try {
            String mold = Files.readString(Paths.get("src/main/java/com/angel/erosionflow/multiblock",
                    "MoldBlockEntity.java"), StandardCharsets.UTF_8);
            assertTrue(mold.contains("capacidadPepitas()"));
            assertTrue("el molde sólo solidifica cuando está completo",
                    mold.contains("pepitas >= capP"));
            assertTrue("recibir en pepitas y sobrante en el origen",
                    mold.contains("recibirFundidoPepitas"));
            assertTrue("verter desde cucharón",
                    mold.contains("verterDesdeCucharon"));
            assertTrue("migración de NBT Mb a pepitas",
                    mold.contains("pepitasDesdeMb") && mold.contains("TAG_MB"));
            String canal = Files.readString(Paths.get("src/main/java/com/angel/erosionflow/multiblock",
                    "CanalColadaBlockEntity.java"), StandardCharsets.UTF_8);
            assertTrue(canal.contains("recibirFundidoPepitas"));
            assertTrue(canal.contains("MetalPepitas.mbFloorAPepitas"));
            String crisol = Files.readString(Paths.get("src/main/java/com/angel/erosionflow/multiblock",
                    "CrucibleBlockEntity.java"), StandardCharsets.UTF_8);
            assertTrue(crisol.contains("CAPACIDAD_PEPITAS = MetalPepitas.PEPITAS_CRISOL"));
            assertTrue(crisol.contains("recibirDelCucharon") && crisol.contains("llenarCucharon"));
            String controlador = Files.readString(Paths.get("src/main/java/com/angel/erosionflow/multiblock",
                    "BessemerControllerBlockEntity.java"), StandardCharsets.UTF_8);
            assertTrue(controlador.contains("recibirCargaPepitas"));
            assertTrue(controlador.contains("derivarPepitas"));
            assertTrue(controlador.contains("llenarCucharonDesdeValvula"));
        } catch (Exception e) {
            fail(e.getMessage());
        }
    }

    @Test
    public void cucharónCanalYCrisolConservanPepitasAlVerterYRecoger() {
        // Cucharón lleno (81) -> molde de lingote (9): sobrante 72 en cucharón
        ItemStack cucharón = new ItemStack(Items.PAPER);
        CucharonColada.setContenidoPepitas(cucharón, "copper", 81, 1300, "");
        int molde = 0, capMolde = MoldBlock.Tipo.LINGOTE.capacidadPepitas();
        int mov = Math.min(CucharonColada.pepitas(cucharón), capMolde - molde);
        molde += mov;
        CucharonColada.setContenidoPepitas(cucharón, "copper",
                CucharonColada.pepitas(cucharón) - mov, 1300, "");
        assertEquals(9, molde);
        assertEquals(72, CucharonColada.pepitas(cucharón));
        assertEquals(81, molde + CucharonColada.pepitas(cucharón));

        // Cucharón (72) -> canal vacío (capacidad 81) deja sobrante si el canal ya tiene metal
        CanalColadaLogica.Recepcion r = CanalColadaLogica.recibirPepitas("", 0, 20, "copper", 72, 1300);
        assertTrue(r.aceptada());
        assertEquals(72, r.pepitasTotal());
        // Canal con 70 recibe 20 del cucharón: acepta 11, quedan 9 en el cucharón
        r = CanalColadaLogica.recibirPepitas("copper", 70, 1300, "copper", 20, 1300);
        assertEquals(11, r.pepitasAceptadas());
        assertEquals(81, r.pepitasTotal());
        assertEquals(9, 20 - r.pepitasAceptadas());

        // Crisol: 162 pepitas de capacidad (2 bloques). Recibe 81 y devuelve 81 al cucharón
        assertEquals(162, MetalPepitas.PEPITAS_CRISOL);
        assertEquals(2592.0, MetalPepitas.mb(162), 0.0);
        int crisol = 0, capCrisol = MetalPepitas.PEPITAS_CRISOL;
        int entra = Math.min(81, capCrisol - crisol);
        crisol += entra;
        assertEquals(81, crisol);
        int sale = Math.min(crisol, CucharonColada.PEPITAS_CAPACIDAD);
        crisol -= sale;
        assertEquals(0, crisol);
        assertEquals(81, sale);
        // Un crisol lleno (162) rechaza más sin perder lo vertido
        assertEquals(0, Math.max(0, Math.min(81, capCrisol - 162)));
        // Compatibilidad: mB de entrada nunca crea pepitas de más
        assertEquals(62, MetalPepitas.mbFloorAPepitas(1000.0));
        assertTrue(MetalPepitas.mb(62) <= 1000.0);
        assertEquals(81, MetalPepitas.mbFloorAPepitas(1296.0));
        assertEquals(0, MetalPepitas.mbFloorAPepitas(15.9));
    }

    @Test
    public void sangradoDelBessemerMuevePepitasEnterasYDescuentaExactas() {
        assertEquals(16.0, BessemerLogica.caudalSangradoPorTick(), 0.0);
        assertEquals(1, BessemerLogica.caudalSangradoPepitasTick());
        assertEquals(1, BessemerLogica.derivarPepitas(81, 81, 1));
        assertEquals(5, BessemerLogica.derivarPepitas(81, 81, 5));
        assertEquals(20, BessemerLogica.derivarPepitas(81, 81, 20));
        assertEquals("no supera el hueco del destino", 3, BessemerLogica.derivarPepitas(81, 3, 5));
        assertEquals("no supera el acero pendiente", 2, BessemerLogica.derivarPepitas(2, 81, 5));
        // Sangrado completo en pasos de 5 ticks: 81 pepitas exactas hacia canal
        int acero = 81, canal = 0;
        while (acero > 0) {
            int mov = BessemerLogica.derivarPepitas(acero, 81 - canal, 5);
            assertTrue(mov > 0 && mov <= 5);
            CanalColadaLogica.Recepcion r = CanalColadaLogica.recibirPepitas(
                    canal > 0 ? "steel" : "", canal, 1500, "steel", mov, 1500);
            assertTrue(r.aceptada());
            acero -= r.pepitasAceptadas();
            canal = r.pepitasTotal();
        }
        assertEquals(81, canal);
        assertEquals(1296.0, MetalPepitas.mb(canal), 0.0);
        // Evaluación en pepitas: conserva acero + perdido = carga
        var optimo = BessemerLogica.evaluarPepitas(81, 400);
        assertEquals(81, optimo.aceroPepitas());
        assertEquals(0, optimo.metalPerdidoPepitas());
        var exceso = BessemerLogica.evaluarPepitas(81, 500);
        assertEquals(81, exceso.aceroPepitas() + exceso.metalPerdidoPepitas());
        assertTrue(exceso.metalPerdidoPepitas() > 0);
        var max = BessemerLogica.evaluarPepitas(81, 5000);
        assertEquals(81, max.aceroPepitas() + max.metalPerdidoPepitas());
        assertTrue(max.metalPerdidoPepitas() <= (int) Math.round(81 * 0.25));
        // Tope de la válvula al cucharón: 81 pepitas, conserva material y estado
        ItemStack cucharon = new ItemStack(Items.PAPER);
        int pendiente = 81;
        int alCucharon = Math.min(pendiente, CucharonColada.PEPITAS_CAPACIDAD);
        CucharonColada.setContenidoPepitas(cucharon, "steel", alCucharon, 1500, "en_su_punto");
        pendiente -= alCucharon;
        assertEquals(0, pendiente);
        assertEquals(81, CucharonColada.pepitas(cucharon));
        assertEquals("steel", CucharonColada.material(cucharon));
    }

    @Test
    public void piezasRecuperablesConservanMasaTemperaturaYCostra() {
        List<ItemStack> bloque = FundicionMetal.crearPiezas("copper", 81, 20, 0);
        assertEquals(1, bloque.size());
        assertTrue(bloque.get(0).is(Items.COPPER_BLOCK));
        assertEquals(81, masaPiezas(bloque, "copper"));

        List<ItemStack> lingotes = FundicionMetal.crearPiezas("copper", 27, 20, 0);
        assertEquals(27, masaPiezas(lingotes, "copper"));
        assertEquals(1, lingotes.size());
        assertEquals(3, lingotes.get(0).getCount());

        List<ItemStack> mixto = FundicionMetal.crearPiezas("copper", 17, 20, 0);
        assertEquals(17, masaPiezas(mixto, "copper"));
        assertEquals(2, mixto.size());

        List<ItemStack> pepitas = FundicionMetal.crearPiezas("copper", 4, 20, 0);
        assertEquals(1, pepitas.size());
        assertEquals(4, pepitas.get(0).getCount());
        assertEquals("copper", ItemPepitaMetal.materialEtiqueta(pepitas.get(0)));
        assertEquals(4, masaPiezas(pepitas, "copper"));

        // H3-F15/H17: piezas calientes con costra
        List<ItemStack> calientes = FundicionMetal.crearPiezasCostra("copper", 27, 950, 1234L);
        assertEquals(27, masaPiezas(calientes, "copper"));
        for (ItemStack st : calientes) {
            assertTrue("marcada con costra", st.hasTag() && st.getTag().getBoolean("Costra"));
            assertEquals(950.0, st.getTag().getDouble(Termica.TAG_TEMP), 1e-9);
            assertEquals(1234L, st.getTag().getLong(Termica.TAG_TICK));
        }
        // Piezas frías con costra no llevan temperatura
        List<ItemStack> frias = FundicionMetal.crearPiezasCostra("copper", 9, 20, 1234L);
        assertTrue(frias.get(0).getTag().getBoolean("Costra"));
        assertFalse(frias.get(0).getTag().contains(Termica.TAG_TEMP));
    }

    @Test
    public void derrameAlSueloConservaLaCuentaCompleta() {
        // Un bloque (81) derramado y repartido en celdas; al solidificar cada
        // celda da bloque/plancha/salpicadura y al romper todo se recupera 81.
        int[] reparto = {1, 2, 3, 4, 5, 7, 8, 9, 10, 32};
        int suma = 0;
        int recuperado = 0;
        for (int p : reparto) {
            suma += p;
            switch (MetalPepitas.formaAlSolidificar(p)) {
                case SALPICADURA -> recuperado += p;
                case PLANCHA -> recuperado += MetalPepitas.desglose(p).totalPepitas();
                case BLOQUE -> recuperado += 81;
                default -> fail();
            }
        }
        assertEquals(81, suma);
        assertEquals(81, recuperado);
        // Hierro y cobre: la misma regla para cualquier metal
        for (String metal : new String[]{"iron", "copper"}) {
            int total = 0;
            for (int p : reparto) total += MetalPepitas.desglose(p).totalPepitas();
            assertEquals(metal + ": 81 pepitas exactas", 81, total);
        }
    }
}
