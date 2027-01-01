package com.angel.erosionflow;

import com.angel.erosionflow.blocks.CopperFrameBlock;
import com.angel.erosionflow.blocks.MoldBlock;
import com.angel.erosionflow.cobre.EstructuraMarco;
import com.angel.erosionflow.cobre.LimitesEstructura;
import com.angel.erosionflow.cobre.MarcoCobreLogica;
import com.angel.erosionflow.cobre.RecetaMarcoCobre;
import com.angel.erosionflow.cobre.TierMarco;
import com.angel.erosionflow.cobre.ValidadorEstructura;
import com.angel.erosionflow.edad.Era;
import com.angel.erosionflow.materiales.FormaMaterial;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.multiblock.ClayKilnBlockEntity;
import com.angel.erosionflow.temperatura.MapaCalor;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import com.angel.erosionflow.temperatura.ReglasLava;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.FallingBlock;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/** H18-F5: receta del marco, límites exactos/por encima, tiers mixtos, fusión y rendimiento. */
public class EdadCobreF5Test extends BootstrapTest {

    private static EstructuraMarco torre(int altura, TierMarco tier) {
        List<EstructuraMarco.Marco> marcos = new ArrayList<>();
        for (int y = 0; y < altura; y++) marcos.add(new EstructuraMarco.Marco(0, y, 0, tier));
        return new EstructuraMarco(marcos, List.of());
    }

    private static EstructuraMarco conCarga(int marcos, int carga) {
        List<EstructuraMarco.Marco> ms = new ArrayList<>();
        for (int i = 0; i < marcos; i++) ms.add(new EstructuraMarco.Marco(i % 5, 0, i / 5, TierMarco.COBRE));
        List<EstructuraMarco.Pos> cs = new ArrayList<>();
        for (int i = 0; i < carga; i++) cs.add(new EstructuraMarco.Pos(i % 5, 1 + (i / 25), i / 5 % 5));
        return new EstructuraMarco(ms, cs);
    }

    @Test
    public void recetaDelMarcoUsaBarrasYRemachesYConsumeCuatroLingotes() throws Exception {
        Path recetas = Paths.get("src", "main", "resources", "data", "erosionflow", "recipes");
        JsonObject rivets = JsonParser.parseString(Files.readString(
                recetas.resolve("copper_rivet.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals("minecraft:crafting_shapeless", rivets.get("type").getAsString());
        assertEquals(1, rivets.getAsJsonArray("ingredients").size());
        assertEquals("erosionflow:copper_bar",
                rivets.getAsJsonArray("ingredients").get(0).getAsJsonObject().get("item").getAsString());
        assertEquals("erosionflow:copper_rivet", rivets.getAsJsonObject("result").get("item").getAsString());
        assertEquals(4, rivets.getAsJsonObject("result").get("count").getAsInt());

        JsonObject marco = JsonParser.parseString(Files.readString(
                recetas.resolve("copper_frame.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals("minecraft:crafting_shapeless", marco.get("type").getAsString());
        int barras = 0, remaches = 0;
        for (var el : marco.getAsJsonArray("ingredients")) {
            String item = el.getAsJsonObject().get("item").getAsString();
            if (item.equals("erosionflow:copper_bar")) barras++;
            else if (item.equals("erosionflow:copper_rivet")) remaches++;
            else fail("ingrediente no permitido en el marco: " + item);
        }
        assertEquals("3 barras + 4 remaches", 3, barras);
        assertEquals(RecetaMarcoCobre.REMACHES_RECETA, remaches);
        assertEquals("erosionflow:copper_frame", marco.getAsJsonObject("result").get("item").getAsString());
        assertEquals(1, marco.getAsJsonObject("result").get("count").getAsInt());
        String txt = marco.toString() + rivets;
        assertFalse("no acepta mena directamente", txt.contains("malachite") || txt.contains("native_copper")
                || txt.contains("copper_ore") || txt.contains("raw_copper"));
        // 3 barras + 4 remaches (1 barra -> 4 remaches) = 4 barras = 4 lingotes = 576 mB, sin pérdida
        assertEquals(4, RecetaMarcoCobre.barrasEquivalentes());
        assertEquals(4.0, RecetaMarcoCobre.LINGOTES_EQUIVALENTES, 1e-9);
        assertEquals(576.0, MarcoCobreLogica.masaMb(), 1e-9);
        assertEquals("una barra es un lingote (144 mB)", 144.0,
                MoldBlock.Tipo.BARRA.capacidadMb(), 1e-9);
        assertEquals(4 * 144.0, 4 * MoldBlock.Tipo.BARRA.capacidadMb(), 1e-9);
        // controlador: receta manual aparte
        JsonObject ctl = JsonParser.parseString(Files.readString(
                recetas.resolve("frame_controller.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals("minecraft:crafting_shapeless", ctl.get("type").getAsString());
        assertEquals("erosionflow:frame_controller", ctl.getAsJsonObject("result").get("item").getAsString());
    }

    @Test
    public void desbloqueoPorEraDelCobre() {
        assertFalse(RecetaMarcoCobre.eraSuficiente(Era.PIEDRA));
        assertTrue(RecetaMarcoCobre.eraSuficiente(Era.COBRE));
        assertTrue(RecetaMarcoCobre.eraSuficiente(Era.BRONCE));
        assertTrue(RecetaMarcoCobre.debeBloquear("erosionflow:copper_frame", Era.PIEDRA));
        assertFalse(RecetaMarcoCobre.debeBloquear("erosionflow:copper_frame", Era.COBRE));
        assertFalse("otras recetas no se bloquean", RecetaMarcoCobre.debeBloquear(
                "erosionflow:copper_pickaxe", Era.PIEDRA));
        assertFalse(MarcoCobreLogica.eraPermiteFabricar(Era.PIEDRA));
        assertTrue(MarcoCobreLogica.eraPermiteFabricar(Era.COBRE));
    }

    @Test
    public void limitesDeAlturaExactosYPorEncima() {
        LimitesEstructura lim = LimitesEstructura.paraTier(TierMarco.COBRE);
        assertEquals(10, lim.alturaMax());
        assertEquals(64, lim.cargaMax());
        assertEquals(300.0, lim.tempMaxC(), 1e-9);
        var ok = ValidadorEstructura.validar(torre(10, TierMarco.COBRE), m -> 20.0);
        assertTrue("10 de altura es válido", ok.valida());
        assertEquals(10, ok.altura());
        assertEquals(ValidadorEstructura.Motivo.OK, ok.motivo());
        var mal = ValidadorEstructura.validar(torre(11, TierMarco.COBRE), m -> 20.0);
        assertFalse("11 de altura es inválido", mal.valida());
        assertEquals(ValidadorEstructura.Motivo.ALTURA, mal.motivo());
        assertEquals(11, mal.altura());
        assertTrue("indica el bloque que supera la altura", mal.tieneFallo() && mal.falloY() == 10);
    }

    @Test
    public void limitesDeCargaExactosYPorEncima() {
        var ok = ValidadorEstructura.validar(conCarga(25, 39), m -> 20.0);
        assertEquals("25 marcos + 39 de carga = 64", 64, ok.carga());
        assertTrue("64 bloques es válido", ok.valida());
        assertTrue("altura por debajo de 10", ok.altura() <= 10);
        var mal = ValidadorEstructura.validar(conCarga(25, 40), m -> 20.0);
        assertEquals(65, mal.carga());
        assertFalse("65 bloques es inválido", mal.valida());
        assertEquals(ValidadorEstructura.Motivo.CARGA, mal.motivo());
        assertTrue("indica el bloque de carga que supera", mal.tieneFallo());
        assertEquals(65, mal.carga());
    }

    @Test
    public void limitesDeTemperaturaExactosYPorEncima() {
        var ok = ValidadorEstructura.validar(torre(5, TierMarco.COBRE), m -> 300.0);
        assertTrue("300 °C exactos es válido", ok.valida());
        assertEquals(300.0, ok.tempMaxC(), 1e-9);
        var mal = ValidadorEstructura.validar(torre(5, TierMarco.COBRE),
                m -> m.y() == 2 ? 300.1 : 20.0);
        assertFalse("más de 300 °C es inválido", mal.valida());
        assertEquals(ValidadorEstructura.Motivo.TEMPERATURA, mal.motivo());
        assertTrue("señala el marco caliente", mal.tieneFallo() && mal.falloY() == 2);
        assertEquals(300.1, mal.tempMaxC(), 1e-9);
    }

    @Test
    public void tiersMixtosUsanLosLimitesDelTierMasBajo() {
        LimitesEstructura madera = LimitesEstructura.paraTier(TierMarco.MADERA);
        assertEquals(6, madera.alturaMax());
        assertEquals(24, madera.cargaMax());
        assertEquals(150.0, madera.tempMaxC(), 1e-9);
        List<EstructuraMarco.Marco> mixtos = new ArrayList<>(torre(7, TierMarco.COBRE).marcos());
        mixtos.set(0, new EstructuraMarco.Marco(0, 0, 0, TierMarco.MADERA));
        EstructuraMarco est = new EstructuraMarco(mixtos, List.of());
        assertEquals(TierMarco.MADERA, est.tierEfectivo());
        assertEquals(LimitesEstructura.paraTier(TierMarco.MADERA),
                LimitesEstructura.combinar(est.tiers()));
        var r = ValidadorEstructura.validar(est, m -> 20.0);
        assertFalse("7 > 6 de madera es inválido", r.valida());
        assertEquals(ValidadorEstructura.Motivo.ALTURA, r.motivo());
        assertEquals(6, r.limites().alturaMax());
        // 6 de altura con un marco de madera: válido a 150 °C, inválido a 150.1 °C
        List<EstructuraMarco.Marco> seis = new ArrayList<>(torre(6, TierMarco.COBRE).marcos());
        seis.add(new EstructuraMarco.Marco(1, 0, 0, TierMarco.MADERA));
        EstructuraMarco mix6 = new EstructuraMarco(seis, List.of());
        assertTrue(ValidadorEstructura.validar(mix6, m -> 150.0).valida());
        var caliente = ValidadorEstructura.validar(mix6, m -> 150.1);
        assertFalse(caliente.valida());
        assertEquals(ValidadorEstructura.Motivo.TEMPERATURA, caliente.motivo());
        assertEquals(150.0, caliente.limites().tempMaxC(), 1e-9);
        // con solo cobre, los mismos 7 de altura serían válidos
        assertTrue(ValidadorEstructura.validar(torre(7, TierMarco.COBRE), m -> 20.0).valida());
    }

    @Test
    public void sinMarcosEsInvalido() {
        var r = ValidadorEstructura.validar(EstructuraMarco.vacia(), m -> 20.0);
        assertFalse(r.valida());
        assertEquals(ValidadorEstructura.Motivo.SIN_MARCOS, r.motivo());
    }

    @Test
    public void fusionDelMarcoA1085ConservaLaCantidadDeCobre() {
        assertFalse(MarcoCobreLogica.debeFundirse(1084.9));
        assertTrue(MarcoCobreLogica.debeFundirse(1085.0));
        assertTrue(MarcoCobreLogica.debeFundirse(1100.0));
        assertEquals(1085.0, MarcoCobreLogica.fusionCobre(), 1e-9);
        assertEquals(576.0, MarcoCobreLogica.masaMb(), 1e-9);
        assertEquals(4 * 144.0, MarcoCobreLogica.MASA_MB, 1e-9);
        assertEquals(ModeloTemperatura.MASA_MARCO_MB, MarcoCobreLogica.masaMb(), 1e-9);
        assertEquals(576.0, ModeloTemperatura.masaMb(FormaMaterial.MARCO), 1e-9);
        // asociación H1/H3: cobre, marco, conduce 401 y dureza 3.0
        var asoc = Materiales.asociacionDe("erosionflow:copper_frame").orElseThrow();
        assertEquals("copper", asoc.materialId());
        assertEquals(FormaMaterial.MARCO, asoc.forma());
        assertFalse("el marco no es metal elaborado fundible como bloque entero",
                asoc.forma().esMetalElaborado());
        var cobre = Materiales.tablaActiva().porId("copper").orElseThrow();
        assertEquals(401.0, cobre.conduccionTermica(), 1e-9);
        assertEquals(3.0, cobre.dureza(), 1e-9);
        assertEquals(401.0, MarcoCobreLogica.conduccionCobre(), 1e-9);
        // en lava no se convierte en bloque de metal (solo se calienta y lo funde su lógica)
        assertEquals(ReglasLava.Resultado.CALIENTA,
                ReglasLava.evaluarBloque("erosionflow:copper_frame", FormaMaterial.MARCO, cobre, 2000));
        assertFalse(ReglasLava.produceMetal(ReglasLava.evaluarBloque(
                "erosionflow:copper_frame", FormaMaterial.MARCO, cobre, 2000)));
    }

    @Test
    public void hornosApagadosYMarcosFriosNoHacenTickNiGuardanDatosActivos() throws Exception {
        assertFalse("horno apagado no debe tickear", ClayKilnBlockEntity.debeTickear(false));
        assertTrue("horno encendido sí tickea", ClayKilnBlockEntity.debeTickear(true));
        assertFalse(ClayKilnBlockEntity.tieneDatosActivos(0, false, 0, false, 0, false));
        assertTrue(ClayKilnBlockEntity.tieneDatosActivos(10, false, 0, false, 0, false));
        assertTrue(ClayKilnBlockEntity.tieneDatosActivos(0, true, 0, false, 0, false));
        assertTrue(ClayKilnBlockEntity.tieneDatosActivos(0, false, 0, false, 4, false));
        // MapaCalor: solo existe entrada por encima del ambiente; a 20 °C se elimina
        MapaCalor mapa = new MapaCalor();
        BlockPos p = new BlockPos(4, -60, 4);
        mapa.setTemperatura(p, 20.0, 100L, "copper", 576.0);
        assertFalse("marco frío no guarda entrada activa", mapa.contiene(p));
        assertEquals(0, mapa.tamano());
        mapa.setTemperatura(p, 100.0, 100L, "copper", 576.0);
        assertTrue(mapa.contiene(p));
        mapa.setTemperatura(p, 20.0, 200L, "copper", 576.0);
        assertFalse(mapa.contiene(p));
        // el marco es bloque normal sin BlockEntity (no tiene tick propio ni datos)
        assertFalse(BaseEntityBlock.class.isAssignableFrom(CopperFrameBlock.class));
        assertFalse(FallingBlock.class.isAssignableFrom(CopperFrameBlock.class));
        Path root = Paths.get("src", "main", "java", "com", "angel", "erosionflow");
        String be = Files.readString(root.resolve("registry/EFBlockEntities.java"), StandardCharsets.UTF_8);
        assertFalse("copper_frame no debe tener BlockEntity", be.contains("\"copper_frame\""));
        String pile = Files.readString(root.resolve("blocks/CarbonizationPileBlock.java"), StandardCharsets.UTF_8);
        assertFalse("la pila no tiene ticker", pile.contains("getTicker"));
        String ctrl = Files.readString(root.resolve("blocks/FrameControllerBlock.java"), StandardCharsets.UTF_8);
        assertFalse("el controlador no tiene ticker", ctrl.contains("getTicker"));
    }

    @Test
    public void andamiosExistentesSiguenPresentes() throws Exception {
        // H3/H1 no se tocan: las clases y el patrón de andamio siguen existiendo.
        assertNotNull(Class.forName("com.angel.erosionflow.blocks.ScaffoldControllerBlock"));
        assertNotNull(Class.forName("com.angel.erosionflow.multiblock.ScaffoldControllerBlockEntity"));
        assertNotNull(Class.forName("com.angel.erosionflow.multiblock.ScaffoldPattern"));
        assertTrue(com.angel.erosionflow.blocks.EFBlocks.SCAFFOLD_CONTROLLER != null);
        assertTrue(com.angel.erosionflow.registry.EFBlockEntities.SCAFFOLD_CONTROLLER != null);
        // el controlador de marcos es un BlockEntity aparte (no reemplaza al de andamio)
        assertNotEquals(com.angel.erosionflow.registry.EFBlockEntities.SCAFFOLD_CONTROLLER,
                com.angel.erosionflow.registry.EFBlockEntities.FRAME_CONTROLLER);
    }
}
