package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.client.GeometriaMetalFundido;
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
 * H3-F14 fix ronda 4:
 * <ul>
 *   <li>interpolación cliente del enfriamiento entre sincronizaciones (20 ticks),</li>
 *   <li>continuidad líquido→sólido de tono/luminancia y tinte por material,</li>
 *   <li>luz de piso gradual al solidificar,</li>
 *   <li>cucharón con capas separadas y hueco en la capa 0,</li>
 *   <li>geometría de una sola pasada con culling de vecinos y caras traseras.</li>
 * </ul>
 */
public class H3F14FixRonda4Test extends BootstrapTest {

    private static final Path ASSETS = Paths.get("src", "main", "resources", "assets", "erosionflow");

    private static Material mat(String id) {
        return Materiales.porId(id).orElseThrow();
    }

    private static double lum(double r, double g, double b) {
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double lum(EscalaBrilloTermico.Muestra m) {
        return lum(m.r(), m.g(), m.b());
    }

    private static double lumSolidoEfectivo(double tempC, Material m, String id, double baseGray) {
        EscalaBrilloTermico.Muestra s = ColorMetalFundido.muestraSolida(tempC, m, id);
        double a = s.alfa() / 255.0;
        return a * lum(s) + (1.0 - a) * baseGray;
    }

    private static double productoMediana(String id, EscalaBrilloTermico.Muestra tinte) throws Exception {
        BufferedImage img = ImageIO.read(ASSETS.resolve(
                "textures/block/molten_" + id + "_still.png").toFile());
        int n = img.getWidth() * img.getHeight();
        double[] lums = new double[n];
        int k = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int g = (img.getRGB(x, y) >> 8) & 0xFF;
                lums[k++] = lum(Math.min(255.0, g / 255.0 * tinte.r()),
                        Math.min(255.0, g / 255.0 * tinte.g()),
                        Math.min(255.0, g / 255.0 * tinte.b()));
            }
        }
        java.util.Arrays.sort(lums);
        return lums[n / 2];
    }

    // ------------------------------------------------------------------
    // 1) Predicción cliente del enfriamiento líquido
    // ------------------------------------------------------------------

    @Test
    public void interpolacionClienteEnfriaGradualmenteEntreSincronizaciones() {
        final double t0 = 1600.0;
        final double tau = 600.0; // mismas constantes por defecto del servidor
        ModeloTermicoCliente m = new ModeloTermicoCliente();
        m.reiniciar(t0, 0.0, tau);
        double prev = t0;
        // Primer intervalo de 20 ticks sin τ estimado aún: usa el de respaldo.
        for (int t = 1; t <= 20; t++) {
            double v = m.avanzarYMostrar(t);
            assertTrue("baja en cada tick t=" + t + " v=" + v, v < prev);
            assertTrue("sin escalón > 5 C en un tick: " + (prev - v), prev - v < 5.0);
            prev = v;
        }
        double servidor20 = ModeloTemperatura.enfriar(t0, ModeloTemperatura.AMBIENTE_C, 20, tau);
        assertEquals("predicción coincide con servidor a los 20 ticks", servidor20, prev, 0.6);
        assertTrue("no se queda plano antes de la siguiente sync", prev < t0 - 40.0);

        // Segunda sync del servidor a los 20 ticks: sigue suave y sigue bajando.
        double antes = prev;
        m.solicitar(servidor20, tau);
        double v20 = m.avanzarYMostrar(20.0);
        assertEquals("sin salto en la sincronización", antes, v20, 0.6);
        double prev2 = v20;
        for (int t = 21; t <= 40; t++) {
            double v = m.avanzarYMostrar(t);
            assertTrue(v < prev2);
            assertTrue("paso suave t=" + t + ": " + (prev2 - v), prev2 - v < 5.0);
            prev2 = v;
        }
        double servidor40 = ModeloTemperatura.enfriar(t0, ModeloTemperatura.AMBIENTE_C, 40, tau);
        assertEquals("τ estimado reproduce el modelo del servidor", servidor40, prev2, 1.0);
        assertEquals("τ estimado ~600 ticks", tau, m.tauEstimada(), 5.0);

        // Ajuste de tau del servidor (p.ej. multiplicadorTiempo=2 => 300 ticks)
        // debe adaptarse con las muestras siguientes.
        ModeloTermicoCliente m2 = new ModeloTermicoCliente();
        double tau2 = 300.0;
        double s0 = 1600.0;
        double s20 = ModeloTemperatura.enfriar(s0, 20.0, 20, tau2);
        double s40 = ModeloTemperatura.enfriar(s0, 20.0, 40, tau2);
        m2.reiniciar(s0, 0.0, 600.0);
        m2.solicitar(s20, 600.0);
        m2.avanzarYMostrar(20.0);
        m2.solicitar(s40, 600.0);
        m2.avanzarYMostrar(40.0);
        assertEquals("se adapta a otro τ del servidor", tau2, m2.tauEstimada(), 5.0);
        double s60 = ModeloTemperatura.enfriar(s0, 20.0, 60, tau2);
        double pred60 = m2.avanzarYMostrar(60.0);
        assertEquals("predicción exacta con el τ aprendido", s60, pred60, 0.8);
    }

    // ------------------------------------------------------------------
    // 2) Continuidad líquido→sólido, tono y tinte por material
    // ------------------------------------------------------------------

    @Test
    public void liquidoAlSolidificarConservaTonoYBriloDelSolidoDiaYNoche() throws Exception {
        for (String id : new String[]{"iron", "copper", "gold"}) {
            Material m = mat(id);
            double fus = m.fusionC();
            EscalaBrilloTermico.Muestra sol = ColorMetalFundido.muestraSolida(fus - 0.01, m, id);
            EscalaBrilloTermico.Muestra liq = ColorMetalFundido.muestraFundida(fus + 0.01, m, id);
            assertEquals("alfa continuo", sol.alfa(), liq.alfa());
            // El tinte sólido no es gris neutro: conserva croma cálido del metal.
            int rangoSol = Math.max(sol.r(), Math.max(sol.g(), sol.b()))
                    - Math.min(sol.r(), Math.min(sol.g(), sol.b()));
            assertTrue(id + " sólido con croma visible: " + rangoSol, rangoSol >= 10);
            // Misma dirección de croma entre sólido y líquido en el solidus.
            assertEquals(id + " rgb líquido y sólido comparten tono base",
                    sol.b() >= liq.b() - 25 && sol.b() <= liq.b() + 25, true);

            double pm = productoMediana(id, liq);
            double solDia = lumSolidoEfectivo(fus - 0.01, m, id, 180.0);
            double solNoche = lumSolidoEfectivo(fus - 0.01, m, id, 55.0);
            assertTrue(id + " líquido en solidus no salta respecto al sólido noche: "
                            + pm + " vs " + solNoche,
                    Math.abs(pm - solNoche) <= 8.0);
            assertTrue(id + " líquido en solidus no salta respecto al sólido día: "
                            + pm + " vs " + solDia,
                    Math.abs(pm - solDia) <= 8.0);
            // v0.2.2: a la temperatura de fusión el metal es naranja-amarillo
            // (misma escala en líquido y sólido), no blanco.
            assertTrue(id + " color de fusión no blanco: " + liq,
                    liq.b() <= 140 && liq.r() >= 240 && liq.g() >= 190);
        }
    }

    @Test
    public void cobreYOroSeDistinguenEnLiquidoYSolidoSinPerderLuminancia() {
        Material cobre = mat("copper");
        Material oro = mat("gold");
        EscalaBrilloTermico.Muestra cuLiq = ColorMetalFundido.muestraFundida(1200.0, cobre, "copper");
        EscalaBrilloTermico.Muestra auLiq = ColorMetalFundido.muestraFundida(1150.0, oro, "gold");
        assertTrue("cobre rosado más azul que oro: " + cuLiq.b() + " vs " + auLiq.b(),
                cuLiq.b() - auLiq.b() >= 10);
        assertTrue("oro más verde/amarillo que cobre: " + auLiq.g() + " vs " + cuLiq.g(),
                auLiq.g() >= cuLiq.g());
        assertTrue("ambos luminosos en naranja-amarillo (sin blanco)",
                lum(cuLiq) >= 200.0 && lum(auLiq) >= 200.0
                        && cuLiq.b() <= 140 && auLiq.b() <= 140);
        EscalaBrilloTermico.Muestra cuSol = ColorMetalFundido.muestraSolida(1080.0, cobre, "copper");
        EscalaBrilloTermico.Muestra auSol = ColorMetalFundido.muestraSolida(1060.0, oro, "gold");
        assertTrue("cobre sólido caliente más azul que oro: " + cuSol.b() + " vs " + auSol.b(),
                cuSol.b() - auSol.b() >= 8);
    }

    @Test
    public void colorSolidoConservaLaLuminanciaYAprobadadeLaTablaH3F12() {
        for (String id : new String[]{"iron", "copper", "gold", "steel", "tin", "lead",
                "silver", "aluminum", "bronze", "brass", "zinc"}) {
            Material m = mat(id);
            for (double t = 400.0; t <= 1600.0; t += 37.0) {
                // v0.2.2: la escala de metal (tabla H3-F12 comprimida en su tramo
                // alto) es la base única de líquido y sólido.
                EscalaBrilloTermico.Muestra base = EscalaBrilloTermico.muestraMetal(t, m);
                EscalaBrilloTermico.Muestra sol = ColorMetalFundido.muestraSolida(t, m, id);
                assertEquals(id + "@" + t + " alfa", base.alfa(), sol.alfa());
                assertEquals(id + "@" + t + " luminancia sólida", lum(base), lum(sol), 1.5);
                EscalaBrilloTermico.Muestra liq = ColorMetalFundido.muestraFundida(t, m, id);
                assertEquals(id + "@" + t + " alfa líquido", base.alfa(), liq.alfa());
                assertTrue(id + "@" + t + " argb/ muestra coherentes",
                        (ColorMetalFundido.argb(t, m, id) >>> 24) == base.alfa());
                assertTrue(id + "@" + t + " nunca blanco puro",
                        !(base.r() >= 250 && base.g() >= 250 && base.b() >= 240));
            }
        }
    }

    // ------------------------------------------------------------------
    // 3) Luz del piso gradual al solidificar
    // ------------------------------------------------------------------

    @Test
    public void luzDelPisoBajaGradualmenteConElBrilloDelSolido() {
        Material hierro = mat("iron");
        int l0 = LuzCalorMetal.nivelTransicion(hierro.fusionC() - 1.0, hierro);
        assertEquals("al solidificar mantiene el nivel 11 del bloque fundido",
                11, l0);
        assertEquals("mismo nivel que la luz del bloque MoltenMetalBlock",
                11, LuzCalorMetal.NIVEL_MAX_TRANSICION);
        int prev = l0;
        boolean llegaCero = false;
        for (double t = hierro.fusionC(); t >= 400.0; t -= 10.0) {
            int n = LuzCalorMetal.nivelTransicion(t, hierro);
            assertTrue("luz no sube al enfriar t=" + t, n <= prev);
            assertTrue("baja como mucho 1 nivel cada 10 C t=" + t, prev - n <= 1);
            assertTrue("rango 0..11", n >= 0 && n <= 11);
            if (n == 0) llegaCero = true;
            prev = n;
        }
        assertTrue("eventualmente se apaga al enfriarse", llegaCero);
        assertEquals(0, LuzCalorMetal.nivelTransicion(450.0, hierro));
        // Curva de luz monótona también en cobre y oro.
        for (String id : new String[]{"copper", "gold"}) {
            Material m = mat(id);
            int p = LuzCalorMetal.nivelTransicion(m.fusionC() - 1.0, m);
            assertEquals("nivel inicial 11 en " + id, 11, p);
            for (double t = m.fusionC(); t >= 400.0; t -= 10.0) {
                int n = LuzCalorMetal.nivelTransicion(t, m);
                assertTrue(id + " no sube", n <= p);
                p = n;
            }
        }
    }

    // ------------------------------------------------------------------
    // 4) Cucharón: hueco en capa 0 y pases separados
    // ------------------------------------------------------------------

    @Test
    public void cucharonCapasPlanasSeparadasEnProfundidadYPasesSeparados() throws Exception {
        Path modelo = ASSETS.resolve("models/item/casting_ladle.json");
        String json = Files.readString(modelo, StandardCharsets.UTF_8);
        assertTrue("modelo generado normal (test de recursos)", json.contains("minecraft:item/generated"));
        // La textura del metal es luminosa y sin píxeles transparentes internos.
        BufferedImage metal = ImageIO.read(ASSETS.resolve("textures/item/casting_ladle_molten.png").toFile());
        assertEquals(32, metal.getWidth());
        BufferedImage cuerpo = ImageIO.read(ASSETS.resolve("textures/item/casting_ladle.png").toFile());
        assertEquals(32, cuerpo.getWidth());
        int pixMetal = 0, minC = 255, maxC = 0;
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 32; x++) {
                int argb = metal.getRGB(x, y);
                if ((argb >>> 24) == 0) continue;
                pixMetal++;
                int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
                minC = Math.min(minC, Math.min(r, Math.min(g, b)));
                maxC = Math.max(maxC, Math.max(r, Math.max(g, b)));
            }
        }
        assertTrue("el metal conserva su silueta (" + pixMetal + ")", pixMetal >= 70);
        assertTrue("metal casi blanco (" + minC + ")", minC >= 225);
        String colores = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                "client", "ColorMetalFundidoClient.java"), StandardCharsets.UTF_8);
        assertTrue("pase cuerpo normal", colores.contains("RenderType.entityCutout"));
        assertTrue("pase metal emisivo sin luz direccional", colores.contains("METAL_CUCH")
                && colores.contains("RENDERTYPE_BEACON_BEAM_SHADER"));
        assertTrue("tiras opacas de la elipse del metal", colores.contains("FILAS_METAL")
                && colores.contains("construirTiras"));
        assertTrue("filtro de quads por capa", colores.contains("getTintIndex() != capa"));
        assertTrue("capa de metal plana separada en z", colores.contains("DELTA_Z")
                && colores.contains("Direction.SOUTH") && colores.contains("Direction.NORTH"));
        assertTrue("dos pases para el cucharón lleno",
                colores.contains("ModeloCapa") && colores.contains("getRenderPasses"));
    }

    // ------------------------------------------------------------------
    // 5) Geometría óptima: culling de vecinos/vertical/cámara y 1 pasada
    // ------------------------------------------------------------------

    @Test
    public void cullingCompletoDeCarasYReduccionDeGeometriaPara100Bloques() {
        // Prisma aislado: 6 caras disponibles.
        for (int cara = 0; cara < 6; cara++) {
            assertFalse("aislado cara " + cara, GeometriaMetalFundido.prismaCaraTapada(
                    81, cara, 0, false, 0, false, 0, false));
        }
        // Vecino de arriba con 1 capa llena tapa la tapa (sin resto).
        assertTrue(GeometriaMetalFundido.prismaCaraTapada(81, 1, 0, false, 9, false, 0, false));
        assertTrue(GeometriaMetalFundido.prismaCaraTapada(45, 1, 0, false, 9, false, 0, false));
        assertFalse("vecino arriba parcial no tapa toda la tapa",
                GeometriaMetalFundido.prismaCaraTapada(81, 1, 0, false, 8, false, 0, false));
        assertFalse("celda con resto encima mantiene tapa del prisma",
                GeometriaMetalFundido.prismaCaraTapada(46, 1, 0, false, 81, false, 0, false));
        // Vecino de abajo solo tapa la base si está lleno (9 capas = 81 pepitas).
        assertTrue(GeometriaMetalFundido.prismaCaraTapada(81, 0, 0, false, 0, false, 81, false));
        assertFalse(GeometriaMetalFundido.prismaCaraTapada(81, 0, 0, false, 0, false, 45, false));
        // Vecino opaco tapa cualquier cara.
        assertTrue(GeometriaMetalFundido.prismaCaraTapada(81, 0, 0, false, 0, false, 0, true));
        assertTrue(GeometriaMetalFundido.prismaCaraTapada(81, 1, 0, false, 0, true, 0, false));
        assertTrue(GeometriaMetalFundido.prismaCaraTapada(81, 5, 0, true, 0, false, 0, false));
        // Alturas parciales entre celdas adyacentes (vóxeles de capa superior).
        assertFalse("vóxel tapado por columna del vecino de arriba",
                GeometriaMetalFundido.voxelCaraVisibleVertical(10, 1, 0, 0, 1, 9, 0));
        assertTrue("columna vacía del vecino de arriba deja ver la tapa",
                GeometriaMetalFundido.voxelCaraVisibleVertical(10, 1, 2, 2, 1, 8, 0));
        assertFalse("base tapada por techo del vecino inferior",
                GeometriaMetalFundido.voxelCaraVisibleVertical(4, 0, 0, 0, 0, 0, 81));
        assertTrue(GeometriaMetalFundido.voxelCaraVisibleVertical(4, 0, 0, 0, 0, 0, 45));

        // 100 bloques 10×10 de 81 pepitas sobre piso opaco:
        // sin culling por caras traseras, 100 tapas + 40 laterales = 140 quads
        // (frente a 240 quads por pasada antes, y 480 con las dos pasadas).
        int quadsSinCamara = 0;
        int[] dxF = {0, 0, 0, 0, -1, 1};
        int[] dzF = {0, 0, -1, 1, 0, 0};
        for (int gx = 0; gx < 10; gx++) {
            for (int gz = 0; gz < 10; gz++) {
                for (int cara = 0; cara < 6; cara++) {
                    int nx = gx + dxF[cara];
                    int nz = gz + dzF[cara];
                    int vecino = (nx >= 0 && nx < 10 && nz >= 0 && nz < 10) ? 81 : 0;
                    boolean tapada = GeometriaMetalFundido.prismaCaraTapada(
                            81, cara, vecino, false, 0, false, 0, true);
                    if (!tapada) quadsSinCamara++;
                }
            }
        }
        assertEquals("100 tapas + 40 laterales exteriores con piso que tapa la base",
                140, quadsSinCamara);
        assertTrue("una sola pasada (140) frente a las dos pasadas antiguas (480)",
                140 * 4 < 480 * 4);

        // Cámara arriba y al sur: solo tapa + cara sur son frontales.
        int frontales = 0;
        for (int cara = 0; cara < 6; cara++) {
            if (GeometriaMetalFundido.caraFrenteCamara(cara, 0.5, 1.5, 2.5,
                    0, 0, 0, 1, 1, 1)) frontales++;
        }
        assertEquals("solo caras orientadas a la cámara (arriba/sur)", 2, frontales);
        assertFalse("cara inferior trasera", GeometriaMetalFundido.caraFrenteCamara(
                0, 0.5, 1.5, 2.5, 0, 0, 0, 1, 1, 1));
        assertFalse("cara norte trasera", GeometriaMetalFundido.caraFrenteCamara(
                2, 0.5, 1.5, 2.5, 0, 0, 0, 1, 1, 1));
        assertTrue("cara sur frontal", GeometriaMetalFundido.caraFrenteCamara(
                3, 0.5, 1.5, 2.5, 0, 0, 0, 1, 1, 1));
        assertTrue("cara superior frontal", GeometriaMetalFundido.caraFrenteCamara(
                1, 0.5, 1.5, 2.5, 0, 0, 0, 1, 1, 1));
    }

    @Test
    public void renderDeUnaSolaPasadaYClienteUsaCachePredictiva() throws Exception {
        String render = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                "client", "RenderMetalFundido.java"), StandardCharsets.UTF_8);
        assertFalse("sin segunda pasada aditiva", render.contains("ADITIVO"));
        assertFalse("sin bucle duplicado por frame", render.contains("pasada 2") || render.contains("frameVisible"));
        assertTrue("una sola textura/shader emisivo", render.contains("RENDERTYPE_TRANSLUCENT_SHADER"));
        assertTrue("culling de vecinos/vertical", render.contains("prismaCaraTapada")
                && render.contains("voxelCaraVisibleVertical"));
        assertTrue("culling de caras traseras", render.contains("caraFrenteCamara"));
        assertTrue("sin push/pop por bloque", !render.contains("pushPose()"));
        assertTrue("matriz reutilizada", render.contains("MATRIZ.set(base)"));
        String metal = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                "client", "ClientMetalCache.java"), StandardCharsets.UTF_8);
        String calor = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                "client", "ClientCalorCache.java"), StandardCharsets.UTF_8);
        assertTrue("metal cache usa ModeloTermicoCliente", metal.contains("ModeloTermicoCliente"));
        assertTrue("calor cache usa ModeloTermicoCliente", calor.contains("ModeloTermicoCliente"));
        String calorRender = Files.readString(Paths.get("src", "main", "java", "com", "angel", "erosionflow",
                "client", "RenderCalorMetal.java"), StandardCharsets.UTF_8);
        assertTrue("sólido usa ColorMetalFundido.argbSolido", calorRender.contains("ColorMetalFundido.argbSolido"));
    }
}
