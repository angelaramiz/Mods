package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.blocks.MetalParcialBlock;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.Assert.*;

/**
 * H3-F17 + adenda: viscosidad según temperatura, enfriamiento hasta
 * solidificar, resultado sólido según la cuenta (bloque/lingotes/pepitas),
 * plancha parcial recuperable de altura pepitas/81, salpicadura <9 que suelta
 * 1 pepita por pepita, mezcla solo con receta de aleación y ambos líquidos,
 * y color por la escala H3-F12.
 */
public class H3F17ViscosidadTest extends BootstrapTest {

    private static Material mat(String id) { return Materiales.porId(id).orElseThrow(); }

    @Test
    public void viscosidadBajaConLaTemperaturaYSeDetieneAlSolidificar() {
        Material hierro = mat("iron");
        double tInit = MetalFundido.temperaturaInicial(hierro);
        assertEquals(1.0, MetalFundido.viscosidad(tInit, hierro), 0.02);
        assertEquals(81, MetalFundido.caudalGravitatorio(tInit, hierro));
        double tMedia = hierro.fusionC() + 75.0;
        double vMedia = MetalFundido.viscosidad(tMedia, hierro);
        assertTrue("a media temperatura la viscosidad frena: " + vMedia, vMedia > 0.15 && vMedia < 0.85);
        int caudalMedia = MetalFundido.caudalGravitatorio(tMedia, hierro);
        assertTrue("mueve menos pepitas por paso al enfriarse: " + caudalMedia,
                caudalMedia > 1 && caudalMedia < 81);
        assertEquals("en el solidus se detiene", 0.0, MetalFundido.viscosidad(hierro.fusionC(), hierro), 0.0);
        assertEquals(0, MetalFundido.caudalGravitatorio(hierro.fusionC() - 1, hierro));
        assertEquals(0, MetalFundido.caudalGravitatorio(20, hierro));
        // Curva monótona al enfriar
        double anterior = 2.0;
        for (double t = tInit; t >= hierro.fusionC(); t -= 5) {
            double v = MetalFundido.viscosidad(t, hierro);
            assertTrue("viscosidad no crece al enfriar", v <= anterior + 1e-9);
            anterior = v;
        }
        // Se solidifica por debajo del solidus con el motor de enfriamiento
        double t = tInit;
        int pasos = 0;
        while (!MetalFundido.solidificado(t, hierro) && pasos < 20000) {
            t = MetalFundido.enfriar(t, hierro, 20, 1.0);
            pasos++;
        }
        assertTrue("debe solidificar al enfriarse", MetalFundido.solidificado(t, hierro));
        assertTrue("el enfriamiento tarda un tiempo razonable", pasos > 1 && pasos < 5000);
    }

    @Test
    public void resultadoSolidoCorrespondeALaCuentaYLaAlturaEsPepitasEntre81() {
        assertEquals(MetalPepitas.FormaSolida.BLOQUE, MetalPepitas.formaAlSolidificar(81));
        assertEquals(1, MetalPepitas.desglose(81).bloques());
        assertEquals(0, MetalPepitas.desglose(81).lingotes());
        assertEquals(0, MetalPepitas.desglose(81).pepitas());
        for (int p = 9; p <= 80; p++) {
            assertEquals("plancha para " + p, MetalPepitas.FormaSolida.PLANCHA,
                    MetalPepitas.formaAlSolidificar(p));
            MetalPepitas.Desglose d = MetalPepitas.desglose(p);
            assertEquals(p, d.totalPepitas());
            assertEquals(0, d.bloques());
        }
        for (int p = 1; p <= 8; p++) {
            assertEquals("salpicadura para " + p, MetalPepitas.FormaSolida.SALPICADURA,
                    MetalPepitas.formaAlSolidificar(p));
            MetalPepitas.Desglose d = MetalPepitas.desglose(p);
            assertEquals("1 pepita por pepita", p, d.pepitas());
            assertEquals(0, d.lingotes());
        }
        assertEquals(3, MetalPepitas.desglose(27).lingotes());
        assertEquals(3.0f / 9.0f, MetalPepitas.alturaParcial(27), 1e-6);
        assertEquals(27.0f / 81.0f, MetalPepitas.alturaParcial(27), 1e-6);
        // v0.2.2: la forma sólida es la pila de vóxeles 3x3x9 (altura 3/9 para 27).
        assertEquals(3.0f / 9.0f, GeometriaMetalParcial.alturaMaxima(27), 1e-6);
        assertEquals(80, MetalPepitas.desglose(80).lingotes() * 9 + MetalPepitas.desglose(80).pepitas());
        // 9–17 -> 1 lingote + resto en pepitas
        assertEquals(1, MetalPepitas.desglose(17).lingotes());
        assertEquals(8, MetalPepitas.desglose(17).pepitas());
    }

    @Test
    public void bloqueParcialEsRecuperableSinBlockEntityYConAlturaProporcional() {
        // v0.2.2: forma y altura del sólido = pila de vóxeles 3x3x9 del líquido
        assertEquals(3.0 / 9.0, GeometriaMetalParcial.alturaMaxima(27), 1e-4);
        assertEquals(1.0 / 9.0, GeometriaMetalParcial.alturaMaxima(4), 1e-4);
        assertEquals(9.0 / 9.0, GeometriaMetalParcial.alturaMaxima(80), 1e-4);
        assertEquals(27.0 / 81.0, MetalPepitas.alturaParcial(27), 1e-4);
        assertEquals(MetalPepitas.FormaSolida.PLANCHA, MetalPepitas.formaAlSolidificar(27));
        assertEquals(MetalPepitas.FormaSolida.SALPICADURA, MetalPepitas.formaAlSolidificar(4));
        try {
            String src = Files.readString(Paths.get("src/main/java/com/angel/erosionflow/blocks",
                    "MetalParcialBlock.java"), StandardCharsets.UTF_8);
            assertTrue("sin BlockEntity ni NBT en bloque sólido",
                    !src.contains("extends BlockEntity") && !src.contains("saveAdditional"));
            assertTrue(src.contains("crearPiezasDerrameSolidificado"));
            assertTrue(src.contains("IntegerProperty.create(\"pepitas\", 1, 80)"));
            assertTrue(src.contains("GeometriaMetalParcial") || src.contains("formaVoxel"));
            String ef = Files.readString(Paths.get("src/main/java/com/angel/erosionflow/blocks",
                    "EFBlocks.java"), StandardCharsets.UTF_8);
            for (String m : FormasMetal.METALES) {
                assertTrue("bloque parcial registrado para " + m,
                        ef.contains("\"metal_parcial_\" + m"));
            }
            // Texturas nuevas 32×32
            for (String tex : new String[]{"metal_plancha.png", "metal_costra.png"}) {
                Path png = Paths.get("src/main/resources/assets/erosionflow/textures/block", tex);
                assertTrue("falta " + png, Files.exists(png));
                BufferedImage img = ImageIO.read(png.toFile());
                assertEquals(32, img.getWidth());
                assertEquals(32, img.getHeight());
            }
            // Modelos y blockstates de los 80 niveles parciales (1..80)
            for (int p : new int[]{1, 4, 8, 9, 27, 45, 80}) {
                Path mod = Paths.get("src/main/resources/assets/erosionflow/models/block",
                        "metal_parcial_" + p + ".json");
                assertTrue("falta modelo parcial " + p, Files.exists(mod));
            }
            for (String m : new String[]{"iron", "copper", "steel"}) {
                Path bs = Paths.get("src/main/resources/assets/erosionflow/blockstates",
                        "metal_parcial_" + m + ".json");
                assertTrue("falta blockstate parcial " + m, Files.exists(bs));
                String txt = Files.readString(bs, StandardCharsets.UTF_8);
                assertTrue(txt.contains("\"pepitas=27\""));
                assertTrue(txt.contains("metal_parcial_27"));
            }
        } catch (Exception e) {
            fail(e.getMessage());
        }
    }

    @Test
    public void dosMetalesSoloSeMezclanConRecetaYAmbosLiquidos() {
        // Latón: cobre 3 partes (27 pepitas) + zinc 1 parte (9 pepitas) = 36 pepitas de latón
        double tCaliente = 1400.0;
        MezclaMetal.Resultado laton = MezclaMetal.evaluar("copper", 27, tCaliente, "zinc", 9, tCaliente);
        assertTrue("latón válido con ambos líquidos", laton.mezcla());
        assertEquals("brass", laton.material());
        assertEquals(36, laton.pepitas());
        assertEquals(tCaliente, laton.tempC(), 1e-6);
        // Proporción inválida: cobre 27 + zinc 18 -> no hay receta 3:1 exacta
        assertFalse(MezclaMetal.evaluar("copper", 27, tCaliente, "zinc", 18, tCaliente).mezcla());
        // Cobre + estaño en proporción inválida (bronce exige 9:1 -> 81+9 > 81)
        assertFalse(MezclaMetal.evaluar("copper", 27, tCaliente, "tin", 9, tCaliente).mezcla());
        // Si uno está sólido (bajo su solidus) no se mezcla aunque la receta exista
        Material zinc = mat("zinc");
        assertFalse(MezclaMetal.evaluar("copper", 27, tCaliente, "zinc", 9,
                zinc.fusionC() - 10).mezcla());
        // Hierro + cobre no tienen receta: se separan
        assertFalse(MezclaMetal.evaluar("iron", 45, 1700, "copper", 36, 1300).mezcla());
        // Cantidad que no es múltiplo de lingote completo no mezcla
        assertFalse(MezclaMetal.evaluar("copper", 26, tCaliente, "zinc", 9, tCaliente).mezcla());
        // Resultado que excedería 81 pepitas no cabe en una celda
        assertFalse(MezclaMetal.evaluar("copper", 72, tCaliente, "zinc", 18, tCaliente).mezcla());
    }

    @Test
    public void colorDelMetalRecorreLaEscalaH3F12DeAmarilloANaranjaRojoYCostra() {
        Material hierro = mat("iron");
        // v0.2.2: el hierro recién fundido es naranja-amarillo (no blanco);
        // la escala H3-F14 se extiende/comprime para metal y nunca llega a blanco.
        EscalaBrilloTermico.Muestra inicial = ColorMetalFundido.muestraFundida(1688, hierro, "iron");
        EscalaBrilloTermico.Muestra amarillo = ColorMetalFundido.muestraFundida(1400, hierro, "iron");
        EscalaBrilloTermico.Muestra naranja = ColorMetalFundido.muestraFundida(1050, hierro, "iron");
        EscalaBrilloTermico.Muestra rojo = ColorMetalFundido.muestraFundida(700, hierro, "iron");
        EscalaBrilloTermico.Muestra costra = EscalaBrilloTermico.muestraMetal(300, hierro);
        assertTrue("inicial naranja-amarillo: " + inicial,
                inicial.r() >= 245 && inicial.g() >= 200 && inicial.g() <= 230
                        && inicial.b() >= 70 && inicial.b() <= 130);
        assertTrue("nunca blanco: b<150", inicial.b() < 150);
        assertTrue(amarillo.g() > naranja.g());
        assertTrue(naranja.g() > rojo.g());
        assertTrue(rojo.r() >= rojo.g());
        assertTrue("la costra deja de emitir o es muy oscura",
                costra.alfa() == 0 || (costra.r() < 140 && costra.g() < 80));
        // La viscosidad y el color usan la misma escala/temperatura del metal
        assertTrue(MetalFundido.viscosidad(1600, hierro) > MetalFundido.viscosidad(1500, hierro));
        assertEquals(0, ColorMetalFundido.alfaAditivo(300, hierro));
    }

    @Test
    public void solidificacionEnMundoColocaParcialYConservaMasa() throws Exception {
        String src = Files.readString(Paths.get("src/main/java/com/angel/erosionflow/temperatura",
                "FundidosActivos.java"), StandardCharsets.UTF_8);
        assertTrue("las celdas <81 solidifican como bloque parcial",
                src.contains("EFBlocks.parcial(materialId)"));
        assertTrue("81 sigue dando bloque completo",
                src.contains("PEPITAS_POR_BLOQUE") && src.contains("idBloqueAlSolidificar"));
        assertTrue("el parcial hereda temperatura del fundido",
                src.contains("setTemperatura(pos, tempSolido"));
        assertTrue("mezcla solo por aleación y ambos líquidos",
                src.contains("intentarMezclaAleacion") && src.contains("MezclaMetal.evaluar"));
        // Conservación de masa del parcial al romper se apoya en crearPiezasCostra
        String fund = Files.readString(Paths.get("src/main/java/com/angel/erosionflow/temperatura",
                "FundicionMetal.java"), StandardCharsets.UTF_8);
        assertTrue(fund.contains("crearPiezasCostra") && fund.contains("putBoolean(\"Costra\", true)"));
    }

    @Test
    public void viscosidadPropiaPorMetalCobreYOroMasFluidosQueHierroYAcero() {
        Material cobre = mat("copper");
        Material oro = mat("gold");
        Material hierro = mat("iron");
        Material acero = mat("steel");
        // Factores documentados en MetalFundido: >1 más fluido, <1 más pastoso.
        assertTrue(MetalFundido.FACTORES_VISCOSIDAD.containsKey("copper"));
        assertTrue(MetalFundido.FACTORES_VISCOSIDAD.containsKey("gold"));
        assertTrue(MetalFundido.FACTORES_VISCOSIDAD.containsKey("iron"));
        assertTrue(MetalFundido.FACTORES_VISCOSIDAD.containsKey("steel"));
        assertTrue("cobre más fluido que hierro",
                MetalFundido.factorViscosidad("copper") > MetalFundido.factorViscosidad("iron"));
        assertTrue("oro más fluido que acero",
                MetalFundido.factorViscosidad("gold") > MetalFundido.factorViscosidad("steel"));
        assertTrue("acero más pastoso que hierro",
                MetalFundido.factorViscosidad("steel") < MetalFundido.factorViscosidad("iron"));
        assertEquals(1.0, MetalFundido.factorViscosidad("material_inexistente"), 0.0);
        // A igual ΔT sobre fusión (60 °C): cobre y oro fluyen más que hierro y acero.
        double dt = 60.0;
        double vCobre = MetalFundido.viscosidad(cobre.fusionC() + dt, cobre);
        double vOro = MetalFundido.viscosidad(oro.fusionC() + dt, oro);
        double vHierro = MetalFundido.viscosidad(hierro.fusionC() + dt, hierro);
        double vAcero = MetalFundido.viscosidad(acero.fusionC() + dt, acero);
        assertTrue("cobre más fluido que hierro a igual ΔT: " + vCobre + " vs " + vHierro, vCobre > vHierro);
        assertTrue("oro más fluido que hierro a igual ΔT", vOro > vHierro);
        assertTrue("acero más viscoso que hierro a igual ΔT", vAcero < vHierro);
        assertTrue("todos en rango 0..1", vAcero >= 0 && vCobre <= 1);
        // La variante explícita usa el factor recibido y los extremos se conservan.
        Material hierro2 = hierro;
        double base = MetalFundido.viscosidad(hierro2.fusionC() + dt, hierro2, 1.0);
        double fluido = MetalFundido.viscosidad(hierro2.fusionC() + dt, hierro2, 1.2);
        assertTrue("factor >1 aumenta la fluidez", fluido > base);
        assertEquals(0.0, MetalFundido.viscosidad(hierro2.fusionC(), hierro2, 1.2), 0.0);
        assertEquals(1.0, MetalFundido.viscosidad(hierro2.fusionC() + 200.0, hierro2, 0.9), 0.0);
        // La viscosidad por metal también modula el caudal gravitatorio.
        int caudalCobre = MetalFundido.caudalGravitatorio(cobre.fusionC() + dt, cobre);
        int caudalHierro = MetalFundido.caudalGravitatorio(hierro.fusionC() + dt, hierro);
        assertTrue("cobre mueve más pepitas que hierro a igual ΔT", caudalCobre > caudalHierro);
    }

    @Test
    public void derrameDe81PepitasConservaMasaExactaEnBloquePlanchasYSalpicaduras() {
        // Reparto cualquiera de un bloque derramado (suma exacta 81)
        int[] celdas = {4, 4, 8, 12, 13, 40};
        int suma = 0;
        int pepitasRecuperables = 0;
        for (int p : celdas) {
            suma += p;
            switch (MetalPepitas.formaAlSolidificar(p)) {
                case SALPICADURA -> pepitasRecuperables += p; // 1 pepita por pepita
                case PLANCHA -> pepitasRecuperables += MetalPepitas.desglose(p).totalPepitas();
                case BLOQUE -> pepitasRecuperables += MetalPepitas.PEPITAS_BLOQUE;
                default -> fail("forma inesperada");
            }
        }
        assertEquals(81, suma);
        assertEquals("nunca se pierde metal en el derrame", 81, pepitasRecuperables);
        // 81 entero sigue dando bloque; 27 plancha; 4 salpicadura de 4 pepitas
        assertEquals(MetalPepitas.FormaSolida.BLOQUE, MetalPepitas.formaAlSolidificar(81));
        assertEquals(1, MetalPepitas.desglose(81).bloques());
        assertEquals(3, MetalPepitas.desglose(27).lingotes());
        assertEquals(4, MetalPepitas.desglose(4).pepitas());
        assertEquals(MetalPepitas.FormaSolida.PLANCHA, MetalPepitas.formaAlSolidificar(27));
        assertEquals(MetalPepitas.FormaSolida.SALPICADURA, MetalPepitas.formaAlSolidificar(4));
    }
}
