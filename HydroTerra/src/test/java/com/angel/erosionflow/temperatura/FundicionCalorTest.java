package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.bessemer.BessemerEstructura;
import com.angel.erosionflow.bessemer.BessemerLogica;
import com.angel.erosionflow.materiales.FormaMaterial;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.materiales.TipoMaterial;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import static org.junit.Assert.*;

/** H3-F13 y H3-F13b: fusión por cualquier fuente de calor, masa, estructuras y flotantes. */
public class FundicionCalorTest extends BootstrapTest {

    private static Material mat(String id) {
        return Materiales.porId(id).orElseThrow();
    }

    private static ReglasFundicion.Resultado evaluar(String id, FormaMaterial forma, String matId,
                                                      double temp, boolean fluido) {
        return ReglasFundicion.evaluar(id, forma, mat(matId), temp, fluido);
    }

    @Test
    public void umbralExactoPorMetal() {
        // Hierro: 1,537 no funde; 1,538 sí.
        assertFalse(ReglasFundicion.debeFundir("minecraft:iron_block", FormaMaterial.BLOQUE, mat("iron"), 1537.0));
        assertTrue(ReglasFundicion.debeFundir("minecraft:iron_block", FormaMaterial.BLOQUE, mat("iron"), 1538.0));
        assertTrue(ReglasFundicion.debeFundir("minecraft:iron_block", FormaMaterial.BLOQUE, mat("iron"), 1700.0));
        // Cobre: 1,085.
        assertFalse(ReglasFundicion.debeFundir("minecraft:copper_block", FormaMaterial.BLOQUE, mat("copper"), 1084.9));
        assertTrue(ReglasFundicion.debeFundir("minecraft:copper_block", FormaMaterial.BLOQUE, mat("copper"), 1085.0));
        // Oro: 1,064.
        assertFalse(ReglasFundicion.debeFundir("minecraft:gold_block", FormaMaterial.BLOQUE, mat("gold"), 1063.0));
        assertTrue(ReglasFundicion.debeFundir("minecraft:gold_block", FormaMaterial.BLOQUE, mat("gold"), 1064.0));
        // Acero (rango 1,370–1,510): solo al máximo.
        assertFalse(ReglasFundicion.debeFundir("erosionflow:steel_block", FormaMaterial.BLOQUE, mat("steel"), 1509.9));
        assertTrue(ReglasFundicion.debeFundir("erosionflow:steel_block", FormaMaterial.BLOQUE, mat("steel"), 1510.0));
    }

    @Test
    public void bloqueConFluidoVaABloqueFundidoYMarcoVaAGota() {
        var hierro = evaluar("minecraft:iron_block", FormaMaterial.BLOQUE, "iron", 1538, true);
        assertTrue(hierro.funde());
        assertEquals(ReglasFundicion.Via.BLOQUE_FUNDIDO, hierro.via());
        assertEquals("iron", hierro.materialId());
        assertEquals(1296.0, hierro.masaMb(), 1e-9);

        var cobre = evaluar("minecraft:copper_block", FormaMaterial.BLOQUE, "copper", 1085, true);
        assertEquals(ReglasFundicion.Via.BLOQUE_FUNDIDO, cobre.via());
        assertEquals(1296.0, cobre.masaMb(), 1e-9);

        var oro = evaluar("minecraft:gold_block", FormaMaterial.BLOQUE, "gold", 1064, true);
        assertEquals(ReglasFundicion.Via.BLOQUE_FUNDIDO, oro.via());

        // Marco de cobre (576 mB): conserva su masa como gota, nunca como bloque de 1,296.
        var marco = evaluar("erosionflow:copper_frame", FormaMaterial.MARCO, "copper", 1085, true);
        assertTrue(marco.funde());
        assertEquals(ReglasFundicion.Via.GOTA_FUNDIDA, marco.via());
        assertEquals(576.0, marco.masaMb(), 1e-9);
    }

    @Test
    public void materialSinFluidoRegistradoSueltaGotaConSuMasa() {
        Material raro = new Material("misterio", "Misterio", 900, 900, 0.5, 50.0, 2.0,
                TipoMaterial.METAL_ELABORADO, false, false, "prueba H3-F13");
        var r = ReglasFundicion.evaluar("erosionflow:misterio_block", FormaMaterial.BLOQUE,
                raro, 900.0, false);
        assertTrue(r.funde());
        assertEquals(ReglasFundicion.Via.GOTA_FUNDIDA, r.via());
        assertEquals("misterio", r.materialId());
        assertEquals(1296.0, r.masaMb(), 1e-9);
        // A 899.9 °C no funde
        assertFalse(ReglasFundicion.evaluar("erosionflow:misterio_block", FormaMaterial.BLOQUE,
                raro, 899.9, false).funde());
    }

    @Test
    public void mineralCrudoPolvoYNoMetalesNoFundenPorEstaVia() {
        assertFalse(ReglasFundicion.debeFundir("minecraft:iron_ore", FormaMaterial.MENA, mat("iron"), 3000));
        assertFalse(ReglasFundicion.debeFundir("minecraft:deepslate_iron_ore", FormaMaterial.MENA, mat("iron"), 3000));
        assertFalse(ReglasFundicion.debeFundir("minecraft:raw_iron", FormaMaterial.MENA, mat("iron"), 3000));
        assertFalse(ReglasFundicion.debeFundir("minecraft:raw_gold", FormaMaterial.MENA, mat("gold"), 3000));
        assertFalse(ReglasFundicion.debeFundir("erosionflow:iron_powder", FormaMaterial.POLVO, mat("iron"), 3000));
        assertFalse(ReglasFundicion.debeFundir("erosionflow:native_copper_rico", FormaMaterial.METAL_NATIVO, mat("copper"), 3000));
        assertFalse(ReglasFundicion.debeFundir("minecraft:stone", FormaMaterial.NO_METAL, mat("stone"), 3000));
        assertFalse(ReglasFundicion.debeFundir("erosionflow:fire_clay_bricks", FormaMaterial.NO_METAL, mat("fire_brick"), 3000));
    }

    @Test
    public void conservacionDeMasaAlSolidificar() {
        // 1 bloque = 1,296 mB y al descomponer vuelve exactamente a 1 bloque.
        var piezas = CrisolLogica.descomponer("iron", 1296.0);
        assertEquals(1, piezas.size());
        assertFalse(piezas.get(0).gota());
        assertEquals("minecraft:iron_block", piezas.get(0).itemId());
        assertEquals(1296.0, CrisolLogica.masaTotal(piezas), 1e-9);
        assertEquals("minecraft:iron_block", MetalFundido.idBloqueAlSolidificar("iron"));
        assertEquals("minecraft:copper_block", MetalFundido.idBloqueAlSolidificar("copper"));
        assertEquals("minecraft:gold_block", MetalFundido.idBloqueAlSolidificar("gold"));
        // 576 mB de marco vuelven como 4 lingotes exactos (sin ganar metal).
        var marco = CrisolLogica.descomponer("copper", 576.0);
        int lingotes = 0;
        for (CrisolLogica.Pieza p : marco) {
            if (!p.gota()) lingotes += p.cantidad();
        }
        assertEquals(4, lingotes);
        assertEquals(576.0, CrisolLogica.masaTotal(marco), 1e-9);
    }

    @Test
    public void temperaturaInicialDelFundidoNuncaEsAmbiente() {
        for (String id : new String[]{"iron", "copper", "gold", "steel", "tin", "aluminum"}) {
            Material m = mat(id);
            double t0 = MetalFundido.temperaturaInicial(m);
            assertEquals(m.fusionMaxC() + 150.0, t0, 1e-9);
            assertTrue(t0 > 300.0);
            assertFalse(MetalFundido.solidificado(t0, m));
        }
        // Fuentes: todas las rutas pasan por MoltenMetalBlock.onPlace -> FundidosActivos.registrar.
        try {
            String molten = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "blocks", "MoltenMetalBlock.java"), StandardCharsets.UTF_8);
            String fundidos = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "temperatura", "FundidosActivos.java"), StandardCharsets.UTF_8);
            String mundo = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "temperatura", "TemperaturaMundo.java"), StandardCharsets.UTF_8);
            String lava = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "temperatura", "LavaEventos.java"), StandardCharsets.UTF_8);
            String crisol = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "blocks", "CrucibleBlock.java"), StandardCharsets.UTF_8);
            assertTrue(molten.contains("FundidosActivos.registrar"));
            assertTrue(fundidos.contains("MetalFundido.temperaturaInicial"));
            assertTrue(fundidos.contains("FuegoMetal.ignitar"));
            assertTrue(mundo.contains("FundidosActivos.temperatura"));
            assertTrue(lava.contains("FundicionMetal.colocarBloqueFundido"));
            assertTrue(crisol.contains("EFFluids.bloqueFundido"));
        } catch (Exception e) {
            fail(e.getMessage());
        }
    }

    @Test
    public void estructurasProtegidasNoSeFundenNiConCalorExtremo() {
        // El casco del Bessemer, hornos, canales y revestimientos nunca se funden.
        Material acero = mat("steel");
        for (BessemerEstructura.Celda c : BessemerEstructura.celdas()) {
            assertFalse("celda Bessemer " + c.bloque() + " no debe fundirse",
                    ReglasFundicion.evaluar(c.bloque(), FormaMaterial.BLOQUE, acero, 2000.0, true).funde());
        }
        for (String id : new String[]{"erosionflow:clay_kiln", "erosionflow:casting_channel",
                "erosionflow:crucible", "erosionflow:refractory_crucible",
                "erosionflow:fire_clay_bricks", "erosionflow:silica_bricks",
                "erosionflow:magnesia_bricks", "erosionflow:riveted_steel_plate"}) {
            assertTrue(id, ReglasFundicion.esEstructuralProtegido(id));
            assertFalse(id, ReglasFundicion.debeFundir(id, FormaMaterial.BLOQUE, acero, 2500.0));
        }
        // Soplado del Bessemer: el baño llega a ~1,590–1,600 °C (por encima del acero),
        // pero la temperatura propia del casco no cambia y no se funde.
        double tBano = BessemerLogica.temperaturaBano(400, 1500);
        assertTrue("baño ~1,590 °C: " + tBano, tBano >= 1580 && tBano <= 1600);
        assertTrue("resultado del soplado en su punto", BessemerLogica.evaluar(400, 1000).enSuPunto());
    }

    @Test
    public void reglaCentralEnlosDosCaminosDelMotorYFlotantesDeterministas() {
        try {
            String mundo = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "temperatura", "TemperaturaMundo.java"), StandardCharsets.UTF_8);
            String motor = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "temperatura", "MotorCalor.java"), StandardCharsets.UTF_8);
            String marco = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "blocks", "CopperFrameBlock.java"), StandardCharsets.UTF_8);
            String lava = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "temperatura", "LavaEventos.java"), StandardCharsets.UTF_8);
            String flot = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "temperatura", "ItemFlotanteLava.java"), StandardCharsets.UTF_8);
            String evento = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                    "temperatura", "TemperaturaEventos.java"), StandardCharsets.UTF_8);
            assertTrue(mundo.contains("FundicionMetal.evaluarBloque"));
            assertTrue(motor.contains("FundicionMetal.evaluarBloque"));
            assertTrue(marco.contains("FundicionMetal.soltarGota"));
            assertTrue(lava.contains("ItemFlotanteLava.anclar"));
            assertTrue("sin salto aleatorio en la gota", !lava.contains("setDeltaMovement(0, 0.2, 0)"));
            assertTrue(flot.contains("setNoGravity(true)"));
            assertTrue(flot.contains("setInvulnerable(true)"));
            assertTrue(flot.contains("setUnlimitedLifetime()"));
            assertTrue(evento.contains("ItemFlotanteLava.tick"));
        } catch (Exception e) {
            fail(e.getMessage());
        }
    }
}
