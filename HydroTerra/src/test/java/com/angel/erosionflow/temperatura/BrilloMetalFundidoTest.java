package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;

import static org.junit.Assert.*;

/**
 * H3-F14 «Brillo del metal fundido»: la luminancia FINAL EN PANTALLA es el
 * producto textura × tinte (el shader multiplica la textura gris por el color
 * de vértice). El sólido H3-F12 se dibuja con una capa emisiva de alfa 232/255
 * sobre su bloque metálico, por lo que su brillo en pantalla es una mezcla con
 * la base. Las pruebas comparan ambos modelos a día (base clara) y noche (base
 * oscura), y comprueban continuidad en el solidus y ausencia de manchas.
 */
public class BrilloMetalFundidoTest extends BootstrapTest {

    private static final Path ASSETS = Paths.get("src", "main", "resources", "assets", "erosionflow");
    private static final String[] METALES = {
            "copper", "tin", "lead", "zinc", "silver", "gold",
            "iron", "aluminum", "bronze", "brass", "steel"
    };

    /** Luminancia de la base metálica bajo la capa térmica H3-F12: día/noche. */
    private static final double BASE_DIA = 180.0;
    private static final double BASE_NOCHE = 55.0;

    private static Material mat(String id) {
        return Materiales.porId(id).orElseThrow();
    }

    private static double lum(double r, double g, double b) {
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double lum(int r, int g, int b) {
        return lum((double) r, (double) g, (double) b);
    }

    /**
     * Luminancia en pantalla del bloque sólido a temp: capa H3-F12 con su alfa
     * (232/255 en el tramo blanco) mezclada sobre la textura base iluminada.
     * Con BASE_DIA/BASE_NOCHE reproduce las mediciones de auditoría del hierro
     * a 1537 °C: 245.6 de día y 234.4 de noche.
     */
    private static double lumSolidoEfectivo(double tempC, Material m, String id, double baseGray) {
        EscalaBrilloTermico.Muestra s = ColorMetalFundido.muestraSolida(tempC, m, id);
        double a = s.alfa() / 255.0;
        return a * lum(s.r(), s.g(), s.b()) + (1.0 - a) * baseGray;
    }

    private record Stats(double mediana, double p10, double media, double minLum) {}

    /**
     * Producto textura(gris)/255 × tinte tal como lo pinta el shader en la
     * pasada única actual (H3-F14 fix ronda 4): el antiguo brillo aditivo ya
     * está integrado en el tinte, por lo que no se suma nada aparte.
     */
    private static Stats productoTextura(Path png, EscalaBrilloTermico.Muestra tinte,
                                         int alfaAditivoIgnorado) throws Exception {
        BufferedImage img = ImageIO.read(png.toFile());
        assertNotNull(img);
        int w = img.getWidth(), h = img.getHeight();
        double[] lums = new double[w * h];
        double suma = 0.0;
        int n = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = img.getRGB(x, y);
                int g = (argb >> 8) & 0xFF;
                double r = Math.min(255.0, (g / 255.0) * tinte.r());
                double gg = Math.min(255.0, (g / 255.0) * tinte.g());
                double b = Math.min(255.0, (g / 255.0) * tinte.b());
                double l = lum(r, gg, b);
                lums[n++] = l;
                suma += l;
            }
        }
        Arrays.sort(lums);
        double mediana = lums[lums.length / 2];
        double p10 = lums[(int) Math.floor(lums.length * 0.10)];
        double media = suma / lums.length;
        return new Stats(mediana, p10, media, lums[0]);
    }

    private static Path textura(String id, String sufijo) {
        return ASSETS.resolve("textures/block/molten_" + id + "_" + sufijo + ".png");
    }

    // ------------------------------------------------------------------
    // Prueba central del FIX R1: producto textura × tinte de hierro 1600
    // contra el sólido 1537 de día y de noche.
    // ------------------------------------------------------------------

    @Test
    public void productoTexturaTinteHierroInicialEsNaranjaAmarilloSinBlanco() throws Exception {
        // v0.2.2: el hierro recién fundido (1,688 °C) debe verse naranja-amarillo
        // según la escala H3-F14 comprimida, nunca blanco con manchas.
        Material hierro = mat("iron");
        double solDia = lumSolidoEfectivo(1537.0, hierro, "iron", BASE_DIA);
        double solNoche = lumSolidoEfectivo(1537.0, hierro, "iron", BASE_NOCHE);
        var tinte = ColorMetalFundido.muestraFundida(MetalFundido.temperaturaInicial(hierro), hierro, "iron");
        int alfaAd = ColorMetalFundido.alfaAditivo(1600.0, hierro);
        assertEquals("ganancia aditiva plena a 1600 C", ColorMetalFundido.ALFA_ADITIVO_MAX, alfaAd);

        // Naranja-amarillo cálido: R saturado, G alto pero no blanco, B bajo.
        assertTrue("R alto " + tinte, tinte.r() >= 245);
        assertTrue("G naranja-amarillo " + tinte, tinte.g() >= 200 && tinte.g() <= 230);
        assertTrue("B bajo (nada de blanco) " + tinte, tinte.b() >= 70 && tinte.b() <= 130);
        assertTrue("matiz amarillo (g-b>=70) " + tinte, tinte.g() - tinte.b() >= 70);
        assertTrue("sin tinte verdoso/rosado raro " + tinte, tinte.r() >= tinte.g());
        assertTrue("no es blanco: al menos un canal < 150 " + tinte, tinte.b() < 150);
        assertTrue("alfa emisión plena " + tinte, tinte.alfa() >= 220);

        for (String sufijo : new String[]{"still", "flow"}) {
            Stats st = productoTextura(textura("iron", sufijo), tinte, alfaAd);
            // El líquido recién fundido es algo más brillante que el sólido en
            // el solidus, pero lejos del blanco (mediana ~205-220, p10 alto).
            assertTrue("hierro inicial " + sufijo + " mediana " + st.mediana()
                            + " > sólido día " + solDia + " + 2",
                    st.mediana() >= solDia + 2.0);
            assertTrue("hierro inicial " + sufijo + " mediana no blanca " + st.mediana(),
                    st.mediana() <= 232.0);
            assertTrue("hierro inicial " + sufijo + " sin manchas oscuras p10 " + st.p10(),
                    st.p10() >= 198.0);
            assertTrue("hierro inicial " + sufijo + " mediana " + st.mediana()
                            + " > sólido noche " + solNoche + " + 8",
                    st.mediana() >= solNoche + 8.0);
        }
    }

    @Test
    public void cobreYOroFundidosSuperanASusSolidosDiaYNoche() throws Exception {
        Material cobre = mat("copper");
        Material oro = mat("gold");
        double solCobreDia = lumSolidoEfectivo(1080.0, cobre, "copper", BASE_DIA);
        double solCobreNoche = lumSolidoEfectivo(1080.0, cobre, "copper", BASE_NOCHE);
        double solOroDia = lumSolidoEfectivo(1060.0, oro, "gold", BASE_DIA);
        double solOroNoche = lumSolidoEfectivo(1060.0, oro, "gold", BASE_NOCHE);
        var tCobre = ColorMetalFundido.muestraFundida(1200.0, cobre, "copper");
        var tOro = ColorMetalFundido.muestraFundida(1150.0, oro, "gold");
        for (String sufijo : new String[]{"still", "flow"}) {
            Stats c = productoTextura(textura("copper", sufijo), tCobre,
                    ColorMetalFundido.alfaAditivo(1200.0, cobre));
            Stats o = productoTextura(textura("gold", sufijo), tOro,
                    ColorMetalFundido.alfaAditivo(1150.0, oro));
            assertTrue("cobre 1200 " + sufijo + " > sólido día",
                    c.mediana() >= solCobreDia + 4.0);
            assertTrue("cobre 1200 " + sufijo + " > sólido noche",
                    c.mediana() >= solCobreNoche + 9.0);
            assertTrue("oro 1150 " + sufijo + " > sólido día",
                    o.mediana() >= solOroDia + 4.0);
            assertTrue("oro 1150 " + sufijo + " > sólido noche",
                    o.mediana() >= solOroNoche + 9.0);
            assertTrue("cobre/oro inicial no blancos: " + c.mediana() + "/" + o.mediana(),
                    c.mediana() <= 232.0 && o.mediana() <= 232.0);
        }
    }

    @Test
    public void continuidadEnPantallaAlSolidificarDiaYNoche() throws Exception {
        for (String id : METALES) {
            Material m = mat(id);
            double solDia = lumSolidoEfectivo(m.fusionC() - 1.0, m, id, BASE_DIA);
            double solNoche = lumSolidoEfectivo(m.fusionC() - 1.0, m, id, BASE_NOCHE);
            var liquido = ColorMetalFundido.muestraFundida(m.fusionC() + 0.01, m, id);
            // El metal líquido justo sobre el solidus usa la emisión plena de la escala de metal.
            assertEquals(EscalaBrilloTermico.muestraMetal(m.fusionC() + 0.01, m).alfa(), liquido.alfa());
            double liq = productoTextura(textura(id, "still"), liquido,
                    ColorMetalFundido.alfaAditivo(m.fusionC() + 0.01, m)).mediana();
            // El líquido recién fundido queda dentro del intervalo del sólido
            // (entre su brillo de noche y el de día): sin salto visible.
            assertTrue(id + " líquido " + liq + " entre sólido noche " + solNoche
                            + " y sólido día " + solDia,
                    liq >= solNoche - 2.0 && liq <= solDia + 8.0);
            // Para el hierro (caso auditado) además el margen es estrecho (±8 de 255, <4 %).
            if ("iron".equals(id)) {
                assertTrue("hierro continuidad día " + liq + " vs " + solDia,
                        Math.abs(liq - solDia) <= 8.0);
                assertTrue("hierro continuidad noche " + liq + " vs " + solNoche,
                        Math.abs(liq - solNoche) <= 8.0);
            }
            // Al calentarse por encima del solidus el líquido se vuelve más brillante.
            double caliente = productoTextura(textura(id, "still"),
                    ColorMetalFundido.muestraFundida(m.fusionMaxC() + 150.0, m, id),
                    ColorMetalFundido.alfaAditivo(m.fusionMaxC() + 150.0, m)).mediana();
            assertTrue(id + " caliente " + caliente + " > solidus " + liq + " + 4",
                    caliente >= liq + 4.0);
            assertTrue(id + " caliente supera sólido día",
                    caliente >= solDia + 2.0);
        }
    }

    @Test
    public void curvaBrilloLiquidoMonotonaYAmarilloBlancoALaTemperaturaInicial() throws Exception {
        for (String id : METALES) {
            Material m = mat(id);
            double solDia = lumSolidoEfectivo(m.fusionC() - 1.0, m, id, BASE_DIA);
            double anterior = -1.0;
            for (double t = m.fusionC(); t <= m.fusionMaxC() + 150.0; t += 2.0) {
                var muestra = ColorMetalFundido.muestraFundida(t, m, id);
                assertEquals("alfa de escala metal " + id + "@" + t,
                        EscalaBrilloTermico.muestraMetal(t, m).alfa(), muestra.alfa());
                if (muestra.alfa() < 200) continue; // aún no hay emisión plena
                double l = productoTextura(textura(id, "still"), muestra,
                        ColorMetalFundido.alfaAditivo(t, m)).mediana();
                assertTrue(id + "@" + t + " brillo no decrece al calentar: " + l + " < " + anterior,
                        l >= anterior - 1.0);
                anterior = l;
            }
            double t0 = MetalFundido.temperaturaInicial(m);
            var caliente = ColorMetalFundido.muestraFundida(t0, m, id);
            assertTrue(id + " alfa emisión plena", caliente.alfa() >= 220);
            assertTrue(id + " luminancia tinte naranja-amarilla 195..228: "
                            + lum(caliente.r(), caliente.g(), caliente.b()),
                    lum(caliente.r(), caliente.g(), caliente.b()) >= 195.0
                            && lum(caliente.r(), caliente.g(), caliente.b()) <= 228.0);
            assertTrue(id + " nada de blanco al fundir: " + caliente,
                    caliente.b() <= 140 && caliente.g() - caliente.b() >= 60);
            Stats st = productoTextura(textura(id, "still"), caliente,
                    ColorMetalFundido.alfaAditivo(t0, m));
            assertTrue(id + " producto textura×tinte inicial 195..230: " + st.mediana(),
                    st.mediana() >= 195.0 && st.mediana() <= 230.0);
            assertTrue(id + " inicial supera sólido día + 2", st.mediana() >= solDia + 2.0);
        }
    }

    @Test
    public void gananciaAditivaNulaEnSolidusYPlenaEnCaliente() {
        Material hierro = mat("iron");
        assertEquals(0, ColorMetalFundido.alfaAditivo(20.0, hierro));
        assertEquals(0, ColorMetalFundido.alfaAditivo(hierro.fusionC() - 1.0, hierro));
        assertEquals(0, ColorMetalFundido.alfaAditivo(hierro.fusionC(), hierro));
        assertEquals(0, ColorMetalFundido.alfaAditivo(hierro.fusionC() + 0.01, hierro));
        assertEquals(ColorMetalFundido.ALFA_ADITIVO_MAX,
                ColorMetalFundido.alfaAditivo(1600.0, hierro));
        assertEquals(ColorMetalFundido.ALFA_ADITIVO_MAX,
                ColorMetalFundido.alfaAditivo(1620.0, hierro));
        int medio = ColorMetalFundido.alfaAditivo(1550.0, hierro);
        assertTrue("rampa intermedia " + medio, medio > 0 && medio < ColorMetalFundido.ALFA_ADITIVO_MAX);
        assertEquals(ColorMetalFundido.ALFA_ADITIVO_MAX,
                ColorMetalFundido.alfaAditivo(1200.0, mat("copper")));
        assertEquals(ColorMetalFundido.ALFA_ADITIVO_MAX,
                ColorMetalFundido.alfaAditivo(1150.0, mat("gold")));
        assertTrue(ColorMetalFundido.ATENUACION_AZUL_ADITIVO > 0.0
                && ColorMetalFundido.ATENUACION_AZUL_ADITIVO < 1.0);
    }

    @Test
    public void tintesBasePerceptiblesPeroDominadosPorIncandescencia() {
        // Cobre rosado (más azul) vs oro amarillo (menos azul, más verde).
        Material cobre = mat("copper");
        Material oro = mat("gold");
        var c = ColorMetalFundido.muestraFundida(1200, cobre, "copper");
        var o = ColorMetalFundido.muestraFundida(1150, oro, "gold");
        assertTrue("cobre más rosado que oro (b>): " + c.b() + " vs " + o.b(), c.b() > o.b());
        assertTrue("oro más amarillo/verdoso (g>=): " + o.g() + " vs " + c.g(), o.g() >= c.g());
        assertTrue("ambos dominados por naranja-amarillo (sin blanco): " + c + " / " + o,
                c.r() >= 245 && o.r() >= 245 && c.b() <= 140 && o.b() <= 140
                        && c.g() >= 200 && o.g() >= 200);
        // fraccionBase sigue siendo 0 en el solidus y MEZCLA_BASE_MAX a +150 °C.
        assertEquals(0.0, ColorMetalFundido.fraccionBase(cobre.fusionC(), cobre), 1e-9);
        assertEquals(ColorMetalFundido.MEZCLA_BASE_MAX,
                ColorMetalFundido.fraccionBase(cobre.fusionC() + 150, cobre), 1e-9);
        assertTrue(ColorMetalFundido.tinteBase("copper") != ColorMetalFundido.tinteBase("gold"));
    }

    @Test
    public void texturasLiquidas32x32CasiBlancasSinManchasOscuras() throws Exception {
        for (String id : METALES) {
            for (String sufijo : new String[]{"still", "flow"}) {
                Path png = textura(id, sufijo);
                assertTrue("falta " + png, Files.exists(png));
                BufferedImage img = ImageIO.read(png.toFile());
                assertNotNull(img);
                assertEquals(32, img.getWidth());
                assertEquals(32, img.getHeight());
                int min = 255, max = 0;
                long suma = 0;
                int distintos = 0;
                int prev = -1;
                int[] vals = new int[32 * 32];
                int n = 0;
                for (int y = 0; y < 32; y++) {
                    for (int x = 0; x < 32; x++) {
                        int argb = img.getRGB(x, y);
                        assertEquals("opaco", 255, (argb >>> 24) & 0xFF);
                        int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
                        assertEquals("gris neutro (se tiñe en juego)", r, g);
                        assertEquals("gris neutro (se tiñe en juego)", r, b);
                        min = Math.min(min, r);
                        max = Math.max(max, r);
                        suma += r;
                        vals[n++] = r;
                        if (r != prev) distintos++;
                        prev = r;
                    }
                }
                Arrays.sort(vals);
                double media = suma / (32.0 * 32.0);
                double mediana = vals[vals.length / 2];
                // FIX R1: casi blancas (244-255). El rango estrecho cerca de 255
                // deja pocos niveles distintos; basta con que no sea plana.
                assertTrue(id + " " + sufijo + " sin manchas (min>=240): " + min, min >= 240);
                assertTrue(id + " " + sufijo + " casi blanca (media>=252): " + media, media >= 252.0);
                assertTrue(id + " " + sufijo + " mediana>=253: " + mediana, mediana >= 253.0);
                assertTrue(id + " " + sufijo + " tope blanco (max>=254): " + max, max >= 254);
                assertTrue(id + " " + sufijo + " no es color plano: " + distintos, distintos >= 5);
            }
        }
        // La capa de metal del cucharón también es luminosa y conserva su silueta.
        BufferedImage cuc = ImageIO.read(ASSETS.resolve("textures/item/casting_ladle_molten.png").toFile());
        int minC = 255, maxC = 0, n = 0;
        long sumaC = 0;
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 32; x++) {
                int argb = cuc.getRGB(x, y);
                if ((argb >>> 24) == 0) continue;
                int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
                assertEquals(r, g);
                assertEquals(r, b);
                minC = Math.min(minC, r);
                maxC = Math.max(maxC, r);
                sumaC += r;
                n++;
            }
        }
        assertTrue("cucharón con pixeles opacos", n > 20);
        assertTrue("cucharón sin cuerpo oscuro (min>=225): " + minC, minC >= 225);
        assertTrue("cucharón con brillo alto (max>=245): " + maxC, maxC >= 245);
        assertTrue("cucharón luminoso (media>=235): " + (sumaC / (double) n), sumaC / (double) n >= 235.0);
    }

    @Test
    public void modelosDeBloqueConTinteYRendererEmisivoEnCanalYCucharon() throws Exception {
        for (String id : METALES) {
            Path modelo = ASSETS.resolve("models/block/molten_" + id + ".json");
            String txt = Files.readString(modelo, StandardCharsets.UTF_8);
            assertTrue(id + " sin tintindex 0", txt.contains("\"tintindex\": 0"));
            assertTrue(id + " sin textura still", txt.contains("molten_" + id + "_still"));
            assertTrue(id + " sin textura flow", txt.contains("molten_" + id + "_flow"));
        }
        Path ladrillo = ASSETS.resolve("models/item/casting_ladle.json");
        String lad = Files.readString(ladrillo, StandardCharsets.UTF_8);
        assertTrue("cucharón con capa de metal", lad.contains("layer1"));
        assertTrue("cucharón con textura de metal", lad.contains("casting_ladle_molten"));
        assertTrue(Files.exists(ASSETS.resolve("textures/item/casting_ladle_molten.png")));
        assertEquals(32, ImageIO.read(ASSETS.resolve("textures/item/casting_ladle_molten.png").toFile()).getWidth());
        // Render emisivo y color dinámico en canal/cucharón/bloques.
        String render = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                "client", "RenderMetalFundido.java"), StandardCharsets.UTF_8);
        String canal = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                "client", "CanalColadaRenderer.java"), StandardCharsets.UTF_8);
        String colores = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                "client", "ColorMetalFundidoClient.java"), StandardCharsets.UTF_8);
        String fundidos = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                "temperatura", "FundidosActivos.java"), StandardCharsets.UTF_8);
        String color = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                "temperatura", "ColorMetalFundido.java"), StandardCharsets.UTF_8);
        assertTrue("render emisivo full-bright",
                (render.contains("RenderType.translucent()")
                        || render.contains("RENDERTYPE_TRANSLUCENT_SHADER"))
                        && render.contains("0xF000F0"));
        assertTrue("render opaco (alfa 255) para tapar el fluido base",
                render.contains("int alfa = 255"));
        assertTrue(render.contains("ColorMetalFundido.argb"));
        assertTrue(render.contains("_flow"));
        assertTrue("pasada única con brillo integrado en el tinte y culling real",
                render.contains("RenderType.create(")
                        && render.contains("RENDERTYPE_TRANSLUCENT_SHADER")
                        && render.contains("ColorMetalFundido.argb")
                        && render.contains("prismaCaraTapada")
                        && render.contains("caraFrenteCamara")
                        && !render.contains("setTransparencyState(Estados.aditiva())"));
        assertTrue("canal emisivo full-bright y opaco",
                canal.contains("ColorMetalFundido.argb")
                        && canal.contains("RenderType.translucent()")
                        && canal.contains("0xF000F0")
                        && canal.contains("int alfa = 255"));
        assertTrue("tapón caliente con brillo sólido H3-F12",
                canal.contains("be.tapon()") && canal.contains("EscalaBrilloTermico.muestra"));
        assertTrue("cucharón con tinte opaco",
                colores.contains("CASTING_LADLE") && colores.contains("CucharonColada")
                        && colores.contains("0xFF000000"));
        assertTrue("cucharón lleno con render emisivo por capas separadas",
                colores.contains("ModeloCucharonEmisivo")
                        && colores.contains("entityTranslucentEmissive")
                        && colores.contains("ModeloCapa")
                        && colores.contains("getRenderPasses")
                        && colores.contains("CucharonColada.lleno(stack)"));
        assertTrue("color líquido con rampa de brillo sobre el solidus",
                color.contains("RANGO_BRILLO_LIQUIDO") && color.contains("BASE_SOLIDUS_NEUTRAL"));
        assertTrue("sólido arranca con temperatura del fundido", fundidos.contains("tempSolido"));
        assertTrue(fundidos.contains("setTemperatura(pos, tempSolido"));
        assertEquals(0x2A2622, ColorMetalFundido.rgbCucharon(false, "", 20));
        assertEquals(ColorMetalFundido.rgb(1300, mat("copper"), "copper"),
                ColorMetalFundido.rgbCucharon(true, "copper", 1300));
    }
}
