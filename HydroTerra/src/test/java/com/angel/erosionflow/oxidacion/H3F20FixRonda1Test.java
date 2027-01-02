package com.angel.erosionflow.oxidacion;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.multiblock.MoltenMetalBlockEntity;
import com.angel.erosionflow.temperatura.FormatoOxidacion;
import com.angel.erosionflow.temperatura.FundidosActivos;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.Assert.*;

/**
 * H3-F20 fix ronda 1:
 * (A) Jade recibe la oxidación de OxidacionMundo aunque el bloque esté frío;
 *     nunca la muestra en limpio (0) ni en oro.
 * (B) La carga de chunks con metal fundido no consulta el nivel/BlockState
 *     durante la deserialización; el material viaja en NBT con compatibilidad
 *     hacia atrás.
 */
public class H3F20FixRonda1Test extends BootstrapTest {

    private static String fuente(String... partes) throws Exception {
        Path p = Paths.get("src", "main", "java", "com", "angel", "erosionflow");
        for (String s : partes) p = p.resolve(s);
        return Files.readString(p, StandardCharsets.UTF_8);
    }

    private static String metodo(String fuente, String firma, String siguienteFirma) {
        int ini = fuente.indexOf(firma);
        assertTrue("no se encontró " + firma, ini >= 0);
        int fin = fuente.indexOf(siguienteFirma, ini + firma.length());
        assertTrue("no se encontró " + siguienteFirma, fin > ini);
        return fuente.substring(ini, fin);
    }

    // ---------------- A) Jade ----------------

    @Test
    public void helperJadeEscribeSoloOxidacionMayorQueCero() {
        CompoundTag tag = new CompoundTag();
        OxidacionJade.escribir(tag, 8.63);
        assertTrue(tag.contains("Oxidacion"));
        assertEquals(8.63, tag.getDouble("Oxidacion"), 1e-9);

        // Limpio (0), negativo, NaN e infinito: no escribe y limpia la clave.
        for (double malo : new double[]{0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY}) {
            CompoundTag t = new CompoundTag();
            t.putDouble("Oxidacion", 99.0);
            OxidacionJade.escribir(t, malo);
            assertFalse("no debe quedar Oxidacion para " + malo, t.contains("Oxidacion"));
        }
        assertFalse(OxidacionJade.debeMostrar(0.0));
        assertTrue(OxidacionJade.debeMostrar(0.01));

        // La línea visible usa la localización existente y redondea a % entero.
        Component c = FormatoOxidacion.linea(8.63);
        assertEquals("tooltip.erosionflow.oxidacion",
                ((TranslatableContents) c.getContents()).getKey());
        assertEquals(9, ((TranslatableContents) c.getContents()).getArgs()[0]);
    }

    @Test
    public void jadeMuestraOxidacionDeBloqueFrioOxidadoPeroNoLimpioNiOro() {
        OxidacionMundo mundo = new OxidacionMundo();
        BlockPos hierro = new BlockPos(10, 64, 10);
        BlockPos limpio = new BlockPos(11, 64, 10);
        mundo.fijar(hierro, 8.63, 2, 0);

        CompoundTag frio = new CompoundTag();
        // Sin TempC: bloque oxidado frío ("no interesante") igual recibe Oxidacion.
        assertFalse(frio.contains("TempC"));
        double leida = OxidacionJade.escribirDesdeMundo(frio, mundo, hierro);
        assertEquals(8.63, leida, 1e-9);
        assertTrue(frio.contains("Oxidacion"));
        assertEquals(8.63, frio.getDouble("Oxidacion"), 1e-9);

        // Bloque limpio sin entrada en el mapa: no muestra oxidación.
        CompoundTag limpioTag = new CompoundTag();
        OxidacionJade.escribirDesdeMundo(limpioTag, mundo, limpio);
        assertFalse(limpioTag.contains("Oxidacion"));

        // Bloque que se limpió (oxidación 0 con déficit): tampoco muestra.
        mundo.limpiar(hierro);
        assertEquals(0.0, mundo.oxidacion(hierro), 0.0);
        CompoundTag limpioTrasLimpiar = new CompoundTag();
        OxidacionJade.escribirDesdeMundo(limpioTrasLimpiar, mundo, hierro);
        assertFalse(limpioTrasLimpiar.contains("Oxidacion"));

        // Oro: nunca supera 0 por más tiempo que se le dé, así que nunca se muestra.
        Material oro = Materiales.tablaActiva().porId("gold").orElseThrow();
        double ox = 0.0;
        for (int i = 0; i < 400; i++) {
            ox = Oxidacion.avanzar(ox, oro, 2000.0, 1.0, true, false);
        }
        assertEquals(0.0, ox, 0.0);
        CompoundTag oroTag = new CompoundTag();
        OxidacionJade.escribir(oroTag, ox);
        assertFalse("el oro nunca muestra oxidación", oroTag.contains("Oxidacion"));
    }

    @Test
    public void tooltipJadeUsaTagDelServidorOCacheClienteYExcluyeCero() {
        // Bloque con BlockEntity: el tag del servidor manda.
        CompoundTag conTag = new CompoundTag();
        conTag.putDouble("Oxidacion", 18.0);
        assertEquals(18.0, OxidacionJade.oxidacionParaTooltip(conTag, 0.0), 1e-9);
        assertEquals(18.0, OxidacionJade.oxidacionParaTooltip(conTag, 27.0), 1e-9);
        // Bloque simple sin BlockEntity (Jade no llama al proveedor servidor):
        // usa el caché cliente sincronizado.
        assertEquals(8.63, OxidacionJade.oxidacionParaTooltip(new CompoundTag(), 8.63), 1e-9);
        assertEquals(18.0, OxidacionJade.oxidacionParaTooltip(null, 18.0), 1e-9);
        // Limpio u oro: ni tag ni caché producen línea.
        assertEquals(0.0, OxidacionJade.oxidacionParaTooltip(new CompoundTag(), 0.0), 0.0);
        assertEquals(0.0, OxidacionJade.oxidacionParaTooltip(null, 0.0), 0.0);
        CompoundTag tagCero = new CompoundTag();
        tagCero.putDouble("Oxidacion", 0.0);
        assertEquals(0.0, OxidacionJade.oxidacionParaTooltip(tagCero, 0.0), 0.0);
        assertEquals(0.0, OxidacionJade.oxidacionParaTooltip(tagCero, Double.NaN), 0.0);
        // El caché cliente elimina valores 0 al recibirlos.
        com.angel.erosionflow.client.ClientOxidacionCache.clear();
        BlockPos p = new BlockPos(7, 64, 7);
        com.angel.erosionflow.client.ClientOxidacionCache.set(p, 12.5);
        assertEquals(12.5, com.angel.erosionflow.client.ClientOxidacionCache.oxidacion(p), 1e-9);
        com.angel.erosionflow.client.ClientOxidacionCache.set(p, 0.0);
        assertEquals(0.0, com.angel.erosionflow.client.ClientOxidacionCache.oxidacion(p), 0.0);
    }

    @Test
    public void appendServerDataEnviaOxidacionFueraDelBloqueInteresante() throws Exception {
        String jade = fuente("compat", "jade", "TemperaturaJade.java");
        assertTrue("lee OxidacionMundo en appendServerData",
                jade.contains("OxidacionJade.escribirDesdeMundo"));
        assertTrue(jade.contains("OxidacionMundo.get(sl)"));
        // El tooltip sigue usando FormatoOxidacion y tiene respaldo cliente
        // para bloques sin BlockEntity (donde Jade no llama al servidor).
        assertTrue(jade.contains("OxidacionJade.oxidacionParaTooltip"));
        assertTrue(jade.contains("ClientOxidacionCache.oxidacion(pos)"));
        assertTrue(jade.contains("FormatoOxidacion.linea(ox)"));
        // La escritura de Oxidacion queda después del bloque if (interesante)
        // y fuera de él (independiente de la temperatura).
        int iIf = jade.indexOf("if (interesante) {");
        int iTemp = jade.indexOf("tag.putDouble(\"TempC\", t);", iIf);
        int finIf = jade.indexOf("}", iTemp);
        int iOx = jade.indexOf("OxidacionJade.escribirDesdeMundo");
        assertTrue(iIf > 0 && iTemp > iIf && iOx > finIf);
    }

    // ---------------- B) Carga de chunks con metal fundido ----------------

    @Test
    public void celdaCargableUsaSoloMaterialYPepitasDelBlockEntity() {
        assertTrue(FundidosActivos.celdaCargable("iron", 1));
        assertTrue(FundidosActivos.celdaCargable("gold", 81));
        assertFalse(FundidosActivos.celdaCargable("", 10));
        assertFalse(FundidosActivos.celdaCargable(null, 10));
        assertFalse(FundidosActivos.celdaCargable("iron", 0));
        assertFalse(FundidosActivos.celdaCargable("iron", -3));
    }

    @Test
    public void registrarCargadaYOnChunkLoadNoConsultanelNivelPorBlockState() throws Exception {
        String fundidos = fuente("temperatura", "FundidosActivos.java");
        String registrar = metodo(fundidos, "public static void registrarCargada",
                "public static MoltenMetalBlockEntity colocarCelda");
        assertFalse("registrarCargada no debe consultar getBlockState",
                registrar.contains("getBlockState"));
        assertFalse("registrarCargada no debe consultar getBlockEntity",
                registrar.contains("getBlockEntity"));
        assertFalse("registrarCargada no debe consultar isLoaded",
                registrar.contains("isLoaded"));
        assertTrue(registrar.contains("celdaCargable(m.materialId(), m.pepitas())"));

        String cargar = metodo(fundidos, "public static void onChunkLoad",
                "\n    }\n}");
        assertTrue("usa el BlockState de la sección", cargar.contains("sec.getBlockState(x, y, z)"));
        assertFalse("no vuelve a consultar sl.getBlockState",
                cargar.contains("sl.getBlockState"));
        assertFalse("no consulta sl.getBlockEntity durante la carga",
                cargar.contains("be(sl, p)"));
        assertTrue(cargar.contains("chunk.getBlockEntity(p)"));
    }

    @Test
    public void blockEntityNoUsaGetBlockStateYGuardaMaterialEnNbtConCompatibilidad() throws Exception {
        String be = fuente("multiblock", "MoltenMetalBlockEntity.java");
        assertFalse("MoltenMetalBlockEntity ya no consulta getBlockState()",
                be.contains("getBlockState()"));
        assertFalse("load/setLevel no consultan el nivel",
                be.contains("level.getBlockState") || be.contains("sl.getBlockState"));
        assertTrue(be.contains("TAG_MATERIAL = \"Material\""));
        assertTrue(be.contains("tag.putString(TAG_MATERIAL, materialId())"));
        assertTrue(be.contains("materialDesdeNbt(tag, materialInicial)"));

        // NBT nuevo: usa Material guardado.
        CompoundTag nuevo = new CompoundTag();
        nuevo.putString("Material", "copper");
        assertEquals("copper", MoltenMetalBlockEntity.materialDesdeNbt(nuevo, "iron"));
        // Save viejo sin Material: cae al BlockState que recibió el constructor.
        CompoundTag viejo = new CompoundTag();
        assertEquals("iron", MoltenMetalBlockEntity.materialDesdeNbt(viejo, "iron"));
        assertEquals("", MoltenMetalBlockEntity.materialDesdeNbt(viejo, null));
    }
}
