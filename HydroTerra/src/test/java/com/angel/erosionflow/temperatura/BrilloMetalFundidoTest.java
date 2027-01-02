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

import static org.junit.Assert.*;

/** H3-F14: brillo del metal fundido (misma escala H3-F12, emisivo, vetas/costra, continuidad). */
public class BrilloMetalFundidoTest extends BootstrapTest {

    private static final Path ASSETS = Paths.get("src", "main", "resources", "assets", "erosionflow");
    private static final String[] METALES = {
            "copper", "tin", "lead", "zinc", "silver", "gold",
            "iron", "aluminum", "bronze", "brass", "steel"
    };

    private static Material mat(String id) {
        return Materiales.porId(id).orElseThrow();
    }

    private static double lum(int r, int g, int b) {
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    @Test
    public void mismaEscalaQueH3F12YContinuidadAlSolidificar() {
        for (String id : METALES) {
            Material m = mat(id);
            // En el punto de solidificación el color es EXACTAMENTE el de la escala sólida.
            for (double t : new double[]{m.fusionC() - 20, m.fusionC(), Math.max(20, m.fusionC() - 0.01)}) {
                var fundido = ColorMetalFundido.muestraFundida(t, m, id);
                var solido = EscalaBrilloTermico.muestra(t, m);
                assertEquals(id + "@" + t + " r", solido.r(), fundido.r());
                assertEquals(id + "@" + t + " g", solido.g(), fundido.g());
                assertEquals(id + "@" + t + " b", solido.b(), fundido.b());
                assertEquals(id + "@" + t + " alfa", solido.alfa(), fundido.alfa());
            }
            // Al fundirse conserva el alfa de la escala y aquí manda la incandescencia.
            double t0 = MetalFundido.temperaturaInicial(m);
            var caliente = ColorMetalFundido.muestraFundida(t0, m, id);
            assertEquals(EscalaBrilloTermico.muestra(t0, m).alfa(), caliente.alfa());
            assertTrue(id + " brilla de noche (alfa>=220)", caliente.alfa() >= 220);
            assertTrue(id + " blanco/amarillo brillante", lum(caliente.r(), caliente.g(), caliente.b()) >= 240.0);
        }
    }

    @Test
    public void fundidoTanOBrMasBrillanteQueSolidoALaMismaTemperatura() {
        double[] temps = {1200, 1400, 1550, 1650};
        for (String id : METALES) {
            Material m = mat(id);
            for (double t : temps) {
                var sol = EscalaBrilloTermico.muestra(t, m);
                var liq = ColorMetalFundido.muestraFundida(t, m, id);
                if (sol.alfa() == 0) continue;
                assertTrue(id + "@" + t + " líquido >= sólido",
                        lum(liq.r(), liq.g(), liq.b()) >= lum(sol.r(), sol.g(), sol.b()) - 0.6);
                assertEquals("mismo alfa que la escala", sol.alfa(), liq.alfa());
            }
            // Enfriar nunca sube el brillo (alfa no creciente) hasta solidificar.
            int anterior = 255;
            for (double t = MetalFundido.temperaturaInicial(m); t >= m.fusionC(); t -= 10) {
                int a = ColorMetalFundido.muestraFundida(t, m, id).alfa();
                assertTrue(id + " alfa monótono al enfriar", a <= anterior + 1);
                anterior = a;
            }
        }
    }

    @Test
    public void tintesBasePerceptiblesPeroDominadosPorIncandescencia() {
        // Cobre rosado (más azul) vs oro amarillo (más verde, menos azul).
        Material cobre = mat("copper");
        Material oro = mat("gold");
        double t = 1200;
        var c = ColorMetalFundido.muestraFundida(t, cobre, "copper");
        var o = ColorMetalFundido.muestraFundida(t, oro, "gold");
        assertTrue("cobre más rosado que oro (b>): " + c.b() + " vs " + o.b(), c.b() > o.b());
        assertTrue("oro más amarillo/verdoso (g>): " + o.g() + " vs " + c.g(), o.g() >= c.g());
        // A la misma temperatura ambos siguen dominados por el rojo/naranja incandescente.
        assertTrue(c.r() >= 240 && o.r() >= 240);
        // El tinte base se desvanece al llegar al sólido (f=0).
        assertEquals(0.0, ColorMetalFundido.fraccionBase(cobre.fusionC(), cobre), 1e-9);
        assertEquals(ColorMetalFundido.MEZCLA_BASE_MAX,
                ColorMetalFundido.fraccionBase(cobre.fusionC() + 150, cobre), 1e-9);
        assertTrue(ColorMetalFundido.tinteBase("copper") != ColorMetalFundido.tinteBase("gold"));
    }

    @Test
    public void texturasLiquidas32x32LuminosasSinManchasOscuras() throws Exception {
        for (String id : METALES) {
            for (String sufijo : new String[]{"still", "flow"}) {
                Path png = ASSETS.resolve("textures/block/molten_" + id + "_" + sufijo + ".png");
                assertTrue("falta " + png, Files.exists(png));
                BufferedImage img = ImageIO.read(png.toFile());
                assertNotNull(img);
                assertEquals(32, img.getWidth());
                assertEquals(32, img.getHeight());
                int min = 255, max = 0;
                long suma = 0;
                int distintos = 0;
                int prev = -1;
                for (int y = 0; y < 32; y++) {
                    for (int x = 0; x < 32; x++) {
                        int argb = img.getRGB(x, y);
                        int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
                        assertEquals("gris neutro (se tiñe en juego)", r, g);
                        assertEquals("gris neutro (se tiñe en juego)", r, b);
                        min = Math.min(min, r);
                        max = Math.max(max, r);
                        suma += r;
                        if (r != prev) distintos++;
                        prev = r;
                    }
                }
                // H3-F14 fix: cuerpo 220-255, vetas 245-255, ondulaciones cálidas 175-205,
                // SIN manchas negras (antes había costra de ~36 que se veía gris/negra).
                assertTrue(id + " " + sufijo + " sin manchas oscuras (min>=175): " + min, min >= 175);
                assertTrue(id + " " + sufijo + " con vetas claras (max>=245): " + max, max >= 245);
                double media = suma / (32.0 * 32.0);
                assertTrue(id + " " + sufijo + " base luminosa alta (media>=205): " + media, media >= 205.0);
                assertTrue(id + " " + sufijo + " no es color plano: " + distintos, distintos >= 20);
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
    public void hierroFundido1600AlMenosTanBrillanteComoSolido1537() {
        Material hierro = mat("iron");
        var solido = EscalaBrilloTermico.muestra(1537.0, hierro);
        for (double t : new double[]{1550, 1600, 1620}) {
            var fundido = ColorMetalFundido.muestraFundida(t, hierro, "iron");
            assertTrue("hierro fundido " + t + " >= solido 1537 en luminancia",
                    lum(fundido.r(), fundido.g(), fundido.b()) >= lum(solido.r(), solido.g(), solido.b()));
            assertTrue("hierro fundido " + t + " con alfa de emisión pleno (>=220)",
                    fundido.alfa() >= 220);
            assertTrue("hierro fundido " + t + " blanco-amarillo (r,g>=245, b 200-240): " + fundido,
                    fundido.r() >= 245 && fundido.g() >= 245
                            && fundido.b() >= 200 && fundido.b() <= 240);
        }
        // El cucharón devuelve color opaco (alfa 0xFF) para tapar el fondo; se comprueba
        // en el código del cliente (ColorMetalFundidoClient.colorItem).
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
        assertTrue("render emisivo full-bright",
                render.contains("RenderType.translucent()") && render.contains("0xF000F0"));
        assertTrue("render opaco (alfa 255) para tapar el fluido base",
                render.contains("int alfa = 255"));
        assertTrue(render.contains("ColorMetalFundido.argb"));
        assertTrue(render.contains("_flow"));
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
        assertTrue("cucharón lleno con render emisivo full-bright",
                colores.contains("ModeloCucharonEmisivo")
                        && colores.contains("entityTranslucentEmissive")
                        && colores.contains("getRenderPasses")
                        && colores.contains("CucharonColada.lleno(stack)"));
        assertTrue("sólido arranca con temperatura del fundido", fundidos.contains("tempSolido"));
        assertTrue(fundidos.contains("setTemperatura(pos, tempSolido"));
        assertEquals(0x2A2622, ColorMetalFundido.rgbCucharon(false, "", 20));
        assertEquals(ColorMetalFundido.rgb(1300, mat("copper"), "copper"),
                ColorMetalFundido.rgbCucharon(true, "copper", 1300));
    }
}
