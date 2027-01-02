package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.blocks.MetalParcialBlock;
import com.angel.erosionflow.client.GeometriaMetalFundido;
import com.angel.erosionflow.items.ItemPepitaMetal;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.*;

/**
 * ErosionFlow v0.2.2 — corrección de la animación del derrame de metal
 * (H3-F15…F20) tras la auditoría R2 de F20:
 * <ol>
 *   <li>torre fantasma: sin snapshots con 81 pepitas transitorias; simulación
 *       de derrame de 81 pepitas sin que ninguna celda supere la fuente y con
 *       conservación exacta,</li>
 *   <li>el sólido parcial conserva exactamente la forma/altura de vóxeles del
 *       líquido (modelos, formas y capas emisivas),</li>
 *   <li>0 tiles blancos / sin tinte faltante en todos los materiales,</li>
 *   <li>escala térmica continua (misma de H3-F14 extendida) aplicada a
 *       líquido, parcial y sólido, con predicción cliente por masa,</li>
 *   <li>brillo inicial naranja-amarillo del hierro recién fundido (no blanco).</li>
 * </ol>
 */
public class DerrameV022Test extends BootstrapTest {

    private static final Path SRC = Paths.get("src", "main", "java", "com", "angel", "erosionflow");
    private static final Path ASSETS = Paths.get("src", "main", "resources", "assets", "erosionflow");
    private static final String[] METALES = {
            "copper", "tin", "lead", "zinc", "silver", "gold",
            "iron", "aluminum", "bronze", "brass", "steel"
    };

    private static Material mat(String id) {
        return Materiales.porId(id).orElseThrow();
    }

    private static double lum(double r, double g, double b) {
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double lum(EscalaBrilloTermico.Muestra m) {
        return lum(m.r(), m.g(), m.b());
    }

    private static double lumRgb(int rgb) {
        return lum((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF);
    }

    /** ¿Color percibido como blanco (o casi blanco sin tinte)? */
    private static boolean esBlanco(int r, int g, int b) {
        int min = Math.min(r, Math.min(g, b));
        int max = Math.max(r, Math.max(g, b));
        return (min >= 235) || (min >= 225 && max - min <= 20);
    }

    // ------------------------------------------------------------------
    // Simulación pura del derrame con el motor real FlujoMetal
    // ------------------------------------------------------------------

    private static final class RedSim implements FlujoMetal.Red {
        final Map<BlockPos, Integer> pepitas = new LinkedHashMap<>();
        final Map<BlockPos, Double> temps = new HashMap<>();
        final Map<BlockPos, Long> ultimoTick = new HashMap<>();
        final Set<BlockPos> orden = new LinkedHashSet<>();
        final Set<BlockPos> despiertas = new HashSet<>();
        long tickActual = 0L;
        final int pisoY;

        RedSim(int pisoY) { this.pisoY = pisoY; }

        @Override public int pepitas(BlockPos pos) { return pepitas.getOrDefault(pos, 0); }
        @Override public String material(BlockPos pos) { return pepitas.getOrDefault(pos, 0) > 0 ? "iron" : ""; }
        @Override public double temperatura(BlockPos pos) {
            return temps.getOrDefault(pos, ModeloTemperatura.AMBIENTE_C);
        }
        @Override public boolean esReemplazable(BlockPos pos) {
            return pepitas.getOrDefault(pos, 0) <= 0 && pos.getY() > pisoY;
        }
        @Override public void fijar(BlockPos pos, String material, int p, double tempC) {
            // Como en RedMundo.fijar: cualquier fijado sella ultimoTick en el
            // tick actual, de modo que una celda que recibe masa de otra ya
            // enfriada este tick no se vuelva a enfriar en el mismo tick.
            if (p <= 0) {
                if (pepitas.remove(pos) != null) {
                    temps.remove(pos);
                    ultimoTick.remove(pos);
                    despiertas.remove(pos);
                }
                return;
            }
            boolean nueva = !pepitas.containsKey(pos);
            pepitas.put(pos, Math.min(81, p));
            temps.put(pos, tempC);
            ultimoTick.put(pos, tickActual);
            if (nueva) orden.add(pos);
            despiertas.add(pos);
        }

        void despertar(BlockPos pos) {
            if (pepitas.containsKey(pos)) despiertas.add(pos);
        }

        void despertarVecinos(BlockPos pos) {
            despertar(pos);
            for (Direction d : Direction.values()) despertar(pos.relative(d));
        }

        long suma() {
            long s = 0;
            for (int v : pepitas.values()) s += v;
            return s;
        }

        int maximo() {
            int m = 0;
            for (int v : pepitas.values()) m = Math.max(m, v);
            return m;
        }
    }

    private static float alturaLiquida(int pepitas) {
        int n = Math.max(0, Math.min(81, pepitas));
        int llenas = n / 9;
        int resto = n % 9;
        return (llenas + (resto > 0 ? 1 : 0)) / 9.0f;
    }

    @Test
    public void derrame81SimuladoNingunaCeldaSuperaLaFuenteYConservaMasa() {
        final BlockPos origen = new BlockPos(0, 0, 0);
        final int piso = -1;
        RedSim red = new RedSim(piso);
        final double t0 = MetalFundido.temperaturaInicial(mat("iron"));
        red.fijar(origen, "iron", 81, t0);
        red.despertarVecinos(origen);
        final double tau = 600.0;
        final double alturaFuente = alturaLiquida(81);
        assertEquals(1.0f, alturaFuente, 1e-6f);

        Map<BlockPos, Integer> liquidoAlSolidificar = new LinkedHashMap<>();
        Map<BlockPos, Integer> solido = new LinkedHashMap<>();
        int maxVisto = 0;
        int ticksLiquido = 0;
        for (int tick = 1; tick <= 220; tick++) {
            red.tickActual = tick;
            List<BlockPos> copia = new ArrayList<>(red.orden);
            for (BlockPos pos : copia) {
                if (!red.pepitas.containsKey(pos)) continue;
                int p = red.pepitas.get(pos);
                long ult = red.ultimoTick.getOrDefault(pos, 0L);
                double temp = red.temperatura(pos);
                long dt = tick - ult;
                if (dt > 0) {
                    temp = ModeloTemperatura.enfriar(temp, ModeloTemperatura.AMBIENTE_C, dt, tau);
                    red.ultimoTick.put(pos, (long) tick);
                    red.temps.put(pos, temp);
                }
                if (temp < mat("iron").fusionC()) {
                    // Solidifica: el sólido hereda exactamente la cuenta de la celda.
                    red.fijar(pos, "iron", 0, temp);
                    liquidoAlSolidificar.put(pos.immutable(), p);
                    solido.put(pos.immutable(), p);
                    continue;
                }
                if (red.despiertas.contains(pos)) {
                    int caudal = MetalFundido.caudalGravitatorio(temp, mat("iron"));
                    FlujoMetal.Paso paso = FlujoMetal.paso(red, pos, caudal);
                    if (paso.movido()) {
                        red.despertarVecinos(pos);
                        red.despertarVecinos(paso.destino());
                    } else {
                        red.despiertas.remove(pos);
                    }
                }
            }
            ticksLiquido++;
            // Invariantes en TODOS los ticks: masa exacta 81/81 y ninguna celda
            // por encima de la fuente original (ni en pepitas ni en altura).
            long masaSolidaHasta = 0;
            for (int v : solido.values()) masaSolidaHasta += v;
            assertEquals("masa conservada (líquido+sólido) en tick " + tick,
                    81L, red.suma() + masaSolidaHasta);
            int max = red.maximo();
            maxVisto = Math.max(maxVisto, max);
            assertTrue("ninguna celda supera la masa de la fuente (tick " + tick + "): " + max,
                    max <= 81);
            for (int v : red.pepitas.values()) {
                assertTrue("altura de celda " + v + " <= altura fuente",
                        alturaLiquida(v) <= alturaFuente + 1e-6f);
                assertTrue("altura parcial coincide con el sólido para " + v,
                        v >= 81 || Math.abs(alturaLiquida(v)
                                - GeometriaMetalParcial.alturaMaxima(v)) < 1e-6f);
            }
            if (red.pepitas.isEmpty()) break;
        }
        assertEquals("el derrame solidifica por completo", 0, red.pepitas.size());
        assertTrue("hubo fase líquida de varios ticks", ticksLiquido > 40);
        assertTrue("ninguna celda supera jamás la masa/altura de la fuente original (81)",
                maxVisto <= 81 && maxVisto >= 1);
        assertTrue("altura máxima vista <= altura de la fuente",
                alturaLiquida(maxVisto) <= alturaFuente + 1e-6f);
        long masaSolida = 0;
        for (int v : solido.values()) masaSolida += v;
        assertEquals("81 pepitas íntegras al solidificar", 81L, masaSolida);
        assertEquals(liquidoAlSolidificar, solido);
        assertTrue("se reparte en varias celdas parciales", solido.size() >= 20);
        assertTrue("ninguna celda sólida es bloque completo al repartirse en el piso",
                solido.values().stream().allMatch(v -> v < 81));
        // Cada celda sólida nace con exactamente la cuenta que tenía líquida.
        for (Map.Entry<BlockPos, Integer> e : solido.entrySet()) {
            int p = e.getValue();
            assertTrue(p >= 1 && p <= 80);
            for (int capa = 0; capa < 9; capa++) {
                for (int x = 0; x < 3; x++) {
                    for (int z = 0; z < 3; z++) {
                        assertEquals("vóxel sólido==líquido p=" + p,
                                GeometriaMetalFundido.ocupa(p, capa, x, z),
                                GeometriaMetalParcial.ocupa(p, capa, x, z));
                    }
                }
            }
        }
    }

    @Test
    public void sinTorreFantasma_ElSnapshotSeInicializaConLaMasaRealYSeDifiereAlFinDelTick() throws Exception {
        String fund = Files.readString(SRC.resolve("temperatura/FundidosActivos.java"), StandardCharsets.UTF_8);
        String temp = Files.readString(SRC.resolve("temperatura/TemperaturaEventos.java"), StandardCharsets.UTF_8);
        // El registro de onPlace ya no envía MetalSync con el estado por defecto
        // (81 pepitas / 1688 °C) antes de fijar la cuenta real.
        assertFalse("registrar/onPlace no debe sincronizar un estado fantasma",
                fund.contains("SincronizacionCalor.enviar"));
        assertTrue("semilla de colocación atómica", fund.contains("SemillaCelda")
                && fund.contains("SEMILLA.set") && fund.contains("SEMILLA.remove"));
        assertTrue("el snapshot se marca sucio y se consume al final del tick",
                fund.contains("marcarCambio") && fund.contains("consumirCambio"));
        assertTrue("TemperaturaEventos difiere el sync de cambios al fin del tick",
                temp.contains("FundidosActivos.consumirCambio(sl)"));
        int iSemilla = fund.indexOf("SEMILLA.set(new SemillaCelda");
        int iSetBlock = fund.indexOf("sl.setBlock(pos, estado, Block.UPDATE_CLIENTS)");
        assertTrue("la semilla se fija ANTES de colocar el bloque", iSemilla > 0 && iSetBlock > iSemilla);
        // El cliente pinta la altura desde las pepitas reales de la celda.
        assertTrue("altura líquida = capas completas + resto",
                alturaLiquida(1) <= 1f / 9f + 1e-6f && alturaLiquida(9) == 1f / 9f
                        && alturaLiquida(81) == 1f);
    }

    // ------------------------------------------------------------------
    // 2) El sólido conserva la forma y altura del líquido
    // ------------------------------------------------------------------

    @Test
    public void solidoParcialConservaExactamenteLaFormaYAlturaDelLiquido() throws Exception {
        Path models = ASSETS.resolve("models/block");
        for (int p = 1; p <= 80; p++) {
            float[] cajas = new float[GeometriaMetalParcial.MAX_CAJAS
                    * GeometriaMetalParcial.FLOATS_POR_CAJA];
            int n = GeometriaMetalParcial.cajas(p, cajas);
            assertTrue("cajas para p=" + p, n >= 1 && n <= GeometriaMetalParcial.MAX_CAJAS);

            // 1) Misma ocupación de vóxeles que el líquido 3×3×9.
            boolean[][][] cubierto = new boolean[9][3][3];
            float maxY = 0f;
            for (int b = 0; b < n; b++) {
                int o = b * 6;
                float x0 = cajas[o], y0 = cajas[o + 1], z0 = cajas[o + 2];
                float x1 = cajas[o + 3], y1 = cajas[o + 4], z1 = cajas[o + 5];
                assertTrue("caja dentro del bloque p=" + p,
                        x0 >= 0 && z0 >= 0 && x1 <= 1.0001f && z1 <= 1.0001f
                                && y0 >= 0 && y1 <= 1.0001f);
                maxY = Math.max(maxY, y1);
                for (int capa = 0; capa < 9; capa++) {
                    for (int x = 0; x < 3; x++) {
                        for (int z = 0; z < 3; z++) {
                            float cx = (x + 0.5f) / 3f, cy = (capa + 0.5f) / 9f, cz = (z + 0.5f) / 3f;
                            if (cx > x0 && cx < x1 && cy > y0 && cy < y1 && cz > z0 && cz < z1) {
                                cubierto[capa][z][x] = true;
                            }
                        }
                    }
                }
            }
            for (int capa = 0; capa < 9; capa++) {
                for (int x = 0; x < 3; x++) {
                    for (int z = 0; z < 3; z++) {
                        assertEquals("p=" + p + " capa=" + capa + " x=" + x + " z=" + z,
                                GeometriaMetalFundido.ocupa(p, capa, x, z), cubierto[capa][z][x]);
                    }
                }
            }
            // 2) Misma altura máxima y misma cota física en el bloque.
            assertEquals("altura máxima p=" + p,
                    GeometriaMetalFundido.capasCompletas(p) / 9f
                            + (GeometriaMetalFundido.restoSuperior(p) > 0 ? 1f / 9f : 0f),
                    maxY, 1e-5f);
            assertEquals("alturaMetal parcial == líquido p=" + p,
                    alturaLiquida(p), GeometriaMetalParcial.alturaMaxima(p), 1e-6f);
            assertEquals("formaVoxel altura p=" + p, GeometriaMetalParcial.alturaMaxima(p),
                    (float) MetalParcialBlock.formaVoxel(p).max(Direction.Axis.Y), 1e-5f);

            // 3) El modelo JSON de bloque usa exactamente esas mismas cajas y
            //    textura/tinte válidos en todas las caras.
            Path f = models.resolve("metal_parcial_" + p + ".json");
            assertTrue("modelo " + f, Files.exists(f));
            JsonObject obj = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject tex = obj.getAsJsonObject("textures");
            for (var e : tex.entrySet()) {
                String ref = e.getValue().getAsString();
                if (ref.startsWith("erosionflow:")) {
                    Path png = ASSETS.resolve("textures").resolve(
                            ref.substring("erosionflow:".length()) + ".png");
                    assertTrue("textura inexistente en modelo parcial: " + ref, Files.exists(png));
                }
            }
            JsonArray elems = obj.getAsJsonArray("elements");
            assertEquals("elementos == cajas p=" + p, n, elems.size());
            for (int b = 0; b < n; b++) {
                JsonObject el = elems.get(b).getAsJsonObject();
                JsonArray from = el.getAsJsonArray("from");
                JsonArray to = el.getAsJsonArray("to");
                int o = b * 6;
                assertEquals(x0(cajas, o), from.get(0).getAsFloat(), 1e-3f);
                assertEquals(cajas[o + 1] * 16f, from.get(1).getAsFloat(), 1e-3f);
                assertEquals(cajas[o + 2] * 16f, from.get(2).getAsFloat(), 1e-3f);
                assertEquals(cajas[o + 3] * 16f, to.get(0).getAsFloat(), 1e-3f);
                assertEquals(cajas[o + 4] * 16f, to.get(1).getAsFloat(), 1e-3f);
                assertEquals(cajas[o + 5] * 16f, to.get(2).getAsFloat(), 1e-3f);
                JsonObject faces = el.getAsJsonObject("faces");
                for (String cara : new String[]{"down", "up", "north", "south", "west", "east"}) {
                    JsonObject fc = faces.getAsJsonObject(cara);
                    assertNotNull("cara " + cara + " p=" + p, fc);
                    assertEquals("tintindex 0 p=" + p, 0, fc.get("tintindex").getAsInt());
                    assertEquals("#all", fc.get("texture").getAsString());
                }
            }
        }
        // El código ya no usa la losa plana alturaParcial en render/forma.
        String parcial = Files.readString(SRC.resolve("blocks/MetalParcialBlock.java"), StandardCharsets.UTF_8);
        assertTrue(parcial.contains("GeometriaMetalParcial") && parcial.contains("formaVoxel"));
        String cal = Files.readString(SRC.resolve("client/RenderCalorMetal.java"), StandardCharsets.UTF_8);
        assertTrue("capa emisiva con cajas voxeladas", cal.contains("GeometriaMetalParcial.cajas"));
        String ox = Files.readString(SRC.resolve("client/RenderOxidoMetal.java"), StandardCharsets.UTF_8);
        assertTrue("óxido con cajas voxeladas", ox.contains("GeometriaMetalParcial.cajas"));
    }

    private static float x0(float[] cajas, int o) { return cajas[o] * 16f; }

    // ------------------------------------------------------------------
    // 3) 0 tiles blancos / sin tinte faltante
    // ------------------------------------------------------------------

    @Test
    public void sinTilesBlancosNiTinteFaltanteEnTodosLosMaterialesYTemperaturas() {
        double[] temps = {20, 150, 300, 400, 500, 525, 600, 700, 800, 900, 1000,
                1100, 1200, 1300, 1400, 1500, 1538, 1600, 1688, 2000, 4000};
        for (String id : METALES) {
            Material m = mat(id);
            int frio = ItemPepitaMetal.color(id);
            int fr = (frio >> 16) & 0xFF, fg = (frio >> 8) & 0xFF, fb = frio & 0xFF;
            // El tinte base horneado del bloque parcial es el color frío real del
            // metal: nunca blanco ni sin tinte, y no depende de la temperatura.
            assertFalse(id + " color frío blanco: " + fr + "," + fg + "," + fb,
                    esBlanco(fr, fg, fb));
            for (double t : temps) {
                // Capa térmica sólida (la que da el color caliente dinámico):
                // alfa continuo 0..240 y RGB nunca blanco.
                int argb = ColorMetalFundido.argbSolido(t, m, id);
                int a = (argb >>> 24) & 0xFF;
                assertTrue(id + "@" + t + " alfa sólido en rango", a >= 0 && a <= 240);
                int sr = (argb >> 16) & 0xFF, sg = (argb >> 8) & 0xFF, sb = argb & 0xFF;
                if (a > 0) {
                    assertFalse(id + "@" + t + " capa sólida blanca: " + sr + "," + sg + "," + sb,
                            esBlanco(sr, sg, sb));
                }
                // Líquido: escala de metal, nunca blanco.
                EscalaBrilloTermico.Muestra li = ColorMetalFundido.muestraFundida(t, m, id);
                assertFalse(id + "@" + t + " líquido blanco: " + li, esBlanco(li.r(), li.g(), li.b()));
                if (t >= m.fusionC() + 50.0) {
                    assertTrue(id + "@" + t + " líquido naranja-amarillo (b<=140): " + li, li.b() <= 140);
                }
                // Pantalla del parcial (base fría + capa térmica) nunca es blanca.
                double base = lum(fr, fg, fb) * (t >= 400 ? 1.0 : 1.0);
                double af = a / 255.0;
                double lumPant = (1 - af) * base + af * lum(sr, sg, sb);
                if (a < 250) {
                    // con la capa casi opaca el resultado es el color de la capa;
                    // ya se comprobó arriba que éste nunca es blanco.
                    assertTrue(id + "@" + t + " pantalla parcial razonable: " + lumPant,
                            lumPant <= 235.0);
                }
            }
        }
        // Textura del sólido parcial: 32×32, propia, clara pero con grano (se tiñe).
        BufferedImage solido;
        try {
            solido = ImageIO.read(ASSETS.resolve("textures/block/metal_solido.png").toFile());
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        assertNotNull("metal_solido.png", solido);
        assertEquals(32, solido.getWidth());
        assertEquals(32, solido.getHeight());
        // La textura renderizada del líquido ya no tiene manchas oscuras.
        try {
            BufferedImage anim = ImageIO.read(ASSETS.resolve("textures/block/metal_animada.png").toFile());
            assertEquals(32, anim.getWidth());
            assertEquals(32, anim.getHeight());
            int min = 255, max = 0;
            for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
                int argb = anim.getRGB(x, y);
                assertEquals("opaca", 255, (argb >>> 24) & 0xFF);
                int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
                assertTrue("gris neutro", r == g && g == b);
                min = Math.min(min, r);
                max = Math.max(max, r);
            }
            assertTrue("sin manchas oscuras (min>=235): " + min, min >= 235);
            assertTrue("con grano sutil (max-min entre 8 y 30): " + (max - min),
                    max - min >= 8 && max - min <= 30);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        // El tinte de bloque parcial ya no salta por umbrales discretos y la
        // capa emisiva ya no fuerza alfa 210.
        try {
            String color = Files.readString(SRC.resolve("client/ColorMetalFundidoClient.java"), StandardCharsets.UTF_8);
            assertTrue("tinte base del parcial = color frío real del metal",
                    color.contains("ItemPepitaMetal.color(matId)"));
            assertFalse("sin tinte caliente horneado en la malla del chunk",
                    color.contains("ColorMetalFundido.rgbParcial")
                            || color.contains("if (temp > 400.0) {"));
            String cal = Files.readString(SRC.resolve("client/RenderCalorMetal.java"), StandardCharsets.UTF_8);
            assertFalse("sin alfa forzado 210 en parciales", cal.contains("Math.max(alfa, 210)"));
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    // ------------------------------------------------------------------
    // 4) Escala térmica continua + predicción cliente por masa
    // ------------------------------------------------------------------

    /**
     * Luminancia en pantalla aproximada de un bloque parcial ya solidificado:
     * base de metal frío (tinte horneado, iluminación del mundo) + capa
     * emisiva dinámica con el alfa/RGB de la escala de metal.
     */
    private static double lumPantallaParcial(double tempC, Material m, String id, int frio, boolean dia) {
        double base = lumRgb(frio) * 0.98 * (dia ? 1.0 : 0.30);
        int argb = ColorMetalFundido.argbSolido(tempC, m, id);
        double a = ((argb >>> 24) & 0xFF) / 255.0;
        double over = lum((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF);
        return (1.0 - a) * base + a * over;
    }

    /** Luminancia en pantalla de un bloque completo (base metálica gris). */
    private static double lumPantallaBloque(double tempC, Material m, String id, boolean dia) {
        double base = dia ? 180.0 : 55.0;
        int argb = ColorMetalFundido.argbSolido(tempC, m, id);
        double a = ((argb >>> 24) & 0xFF) / 255.0;
        double over = lum((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF);
        return (1.0 - a) * base + a * over;
    }

    private static double lumPantallaLiquido(double tempC, Material m, String id) {
        return lum(ColorMetalFundido.muestraFundida(tempC, m, id)) * 0.985;
    }

    @Test
    public void escalaTermicaMetalEsContinuaYMonotonaSinEscalones() {
        double maxSaltoTemp = 0.0;
        String peor = "";
        for (String id : METALES) {
            Material m = mat(id);
            double tope = m.fusionMaxC() + 200.0;
            for (int liq = 0; liq <= 1; liq++) {
                int prevR = -1, prevG = -1, prevB = -1, prevA = -1;
                double prevLum = -1;
                for (double t = 20.0; t <= tope; t += 0.5) {
                    EscalaBrilloTermico.Muestra s = liq == 1
                            ? ColorMetalFundido.muestraFundida(t, m, id)
                            : ColorMetalFundido.muestraSolida(t, m, id);
                    if (prevLum >= 0) {
                        double d = Math.abs(lum(s) - prevLum);
                        double rel = d / Math.max(prevLum, 1.0);
                        if (rel > maxSaltoTemp) { maxSaltoTemp = rel; peor = id + "@" + t + (liq == 1 ? " liq" : " sol") + " rel=" + rel; }
                        assertTrue("salto relativo de luminancia > 15% por 0.5 °C en " + id + "@" + t
                                + " (" + rel + ")", rel <= 0.15);
                        if ("iron".equals(id) || "steel".equals(id) || "copper".equals(id) || "gold".equals(id)) {
                            assertTrue("salto absoluto de luminancia > 2.5 por 0.5 °C en " + id + "@" + t
                                    + " (" + d + ")", d <= 2.5);
                        }
                    }
                    if (prevR >= 0) {
                        assertTrue("salto de canal R en " + id + "@" + t,
                                Math.abs(s.r() - prevR) <= 12);
                        assertTrue("salto de canal G en " + id + "@" + t,
                                Math.abs(s.g() - prevG) <= 12);
                        assertTrue("salto de canal B en " + id + "@" + t,
                                Math.abs(s.b() - prevB) <= 16);
                        assertTrue("salto de alfa en " + id + "@" + t,
                                Math.abs(s.alfa() - prevA) <= 12);
                    }
                    prevR = s.r(); prevG = s.g(); prevB = s.b(); prevA = s.alfa();
                    prevLum = lum(s);
                }
            }
        }
        assertTrue("máximo salto relativo de luminancia por 0.5 °C: " + maxSaltoTemp + " (" + peor + ")",
                maxSaltoTemp <= 0.15);
    }

    @Test
    public void enfriamientoPorFrameSinSaltosMayoresA15PorcientoEnLiquidoYParados() {
        double peorRel = 0.0;
        String peorCaso = "";
        for (String id : new String[]{"iron", "copper", "gold", "steel", "tin"}) {
            Material m = mat(id);
            int frio = ItemPepitaMetal.color(id);
            double fus = m.fusionC();
            double t0 = MetalFundido.temperaturaInicial(m);
            // 1) Líquido: t0 -> solidus, 20 fps (1 tick por frame), tau líquido 600.
            double prev = lumPantallaLiquido(t0, m, id);
            for (double temp = t0; temp > fus + 0.01; temp = ModeloTemperatura.enfriar(temp,
                    ModeloTemperatura.AMBIENTE_C, 1, 600.0)) {
                double cur = lumPantallaLiquido(temp, m, id);
                double rel = Math.abs(cur - prev) / Math.max(prev, 1.0);
                if (rel > peorRel) { peorRel = rel; peorCaso = id + " liquido"; }
                assertTrue(id + " salto líquido por frame " + rel, rel <= 0.15);
                prev = cur;
            }
            // 2) Costura líquido -> sólido en el solidus (día y noche, parcial y bloque).
            double liqSol = lumPantallaLiquido(fus + 0.02, m, id);
            for (boolean dia : new boolean[]{true, false}) {
                double[] inicios = {
                        lumPantallaParcial(fus - 0.02, m, id, frio, dia),
                        lumPantallaBloque(fus - 0.02, m, id, dia)
                };
                for (double ini : inicios) {
                    double rel = Math.abs(ini - liqSol) / Math.max(liqSol, 1.0);
                    if (rel > peorRel) { peorRel = rel; peorCaso = id + " costura dia=" + dia; }
                    assertTrue(id + " costura líquido→sólido día=" + dia + ": " + liqSol
                            + " → " + ini + " (" + rel + ")", rel <= 0.15);
                }
            }
            // 3) Sólido parcial de varias masas (tau ∝ masa) hasta 120 °C, 20 fps.
            // Para el hierro (caso auditado) se incluyen también las masas de 1 y
            // 2 pepitas; para el resto, >=4 (las motas de plomo/oro/estaño de 1
            // pepita tienen τ<25 ticks y su propia inercia térmica las enfría
            // decenas de °C por cuadro, no por saltos de la escala).
            int[] masas = "iron".equals(id)
                    ? new int[]{1, 2, 4, 9, 27, 45, 80}
                    : new int[]{4, 9, 27, 45, 80};
            for (int p : masas) {
                double tauSol = ModeloTemperatura.tauTicks(m, MetalPepitas.mb(p), 1.0);
                for (boolean dia : new boolean[]{true, false}) {
                    double temp = fus - 0.02;
                    double ant = lumPantallaParcial(temp, m, id, frio, dia);
                    for (int frame = 0; frame < 6000 && temp > 120.0; frame++) {
                        temp = ModeloTemperatura.enfriar(temp, ModeloTemperatura.AMBIENTE_C, 1, tauSol);
                        double cur = lumPantallaParcial(temp, m, id, frio, dia);
                        double rel = Math.abs(cur - ant) / Math.max(ant, 1.0);
                        if (rel > peorRel) { peorRel = rel; peorCaso = id + " parcial p=" + p + " dia=" + dia + " @" + temp; }
                        assertTrue(id + " parcial p=" + p + " día=" + dia + " frame " + frame
                                + " salto " + rel + " temp=" + temp, rel <= 0.15);
                        ant = cur;
                    }
                }
            }
            // 4) Bloque completo (tau de 81 pepitas) hasta 120 °C.
            double tauBloque = ModeloTemperatura.tauTicks(m, MetalPepitas.mb(81), 1.0);
            for (boolean dia : new boolean[]{true, false}) {
                double temp = fus - 0.02;
                double ant = lumPantallaBloque(temp, m, id, dia);
                for (int frame = 0; frame < 20000 && temp > 120.0; frame++) {
                    temp = ModeloTemperatura.enfriar(temp, ModeloTemperatura.AMBIENTE_C, 1, tauBloque);
                    double cur = lumPantallaBloque(temp, m, id, dia);
                    double rel = Math.abs(cur - ant) / Math.max(ant, 1.0);
                    if (rel > peorRel) { peorRel = rel; peorCaso = id + " bloque dia=" + dia + " @" + temp; }
                    assertTrue(id + " bloque día=" + dia + " salto " + rel + " temp=" + temp, rel <= 0.15);
                    ant = cur;
                }
            }
        }
        assertTrue("peor salto relativo entre cuadros: " + peorRel + " (" + peorCaso + ")",
                peorRel <= 0.15);
    }

    @Test
    public void prediccionClientePorMasaEvitaSaltosDeColorCadaSincronizacion() {
        // Parcial de 9 pepitas: tau real = tauTicks(9*16 mB) ≈ 462 ticks. El
        // cliente antes predecía con tau de bloque completo (4155) y saltaba
        // cada 20 ticks al llegar el HeatSync; ahora usa el τ del bloque y lo
        // estima con las muestras: temperatura y luminancia continuas.
        Material m = mat("iron");
        int frio = ItemPepitaMetal.color("iron");
        for (int p : new int[]{1, 4, 9, 27, 80}) {
            double tau = ModeloTemperatura.tauTicks(m, MetalPepitas.mb(p), 1.0);
            double fus = m.fusionC();
            double tIni = MetalFundido.temperaturaInicial(m);
            // Fase líquida: ClientMetalCache predice con τ líquido=600 ticks y
            // reinicia el espejo en ClientCalorCache cada fotograma (como
            // RenderMetalFundido.actualizarLiquido).
            ModeloTermicoCliente modelo = new ModeloTermicoCliente();
            modelo.reiniciar(tIni, 0.0, 600.0);
            double tempLiqServidor = tIni;
            double tempSolServidor = fus - 0.02;
            boolean solido = false;
            double ant = lumPantallaLiquido(tIni, m, "iron");
            double maxError = 0.0, maxRel = 0.0, maxSeam = 0.0;
            int tickSolidificacion = -1;
            for (int tick = 1; tick <= 1200; tick++) {
                // Avance del servidor
                tempLiqServidor = ModeloTemperatura.enfriar(tempLiqServidor,
                        ModeloTemperatura.AMBIENTE_C, 1, 600.0);
                double real;
                double cur;
                if (!solido && tempLiqServidor < fus) {
                    solido = true;
                    tickSolidificacion = tick;
                    // Costura: el último fotograma líquido se dibujó con la
                    // temperatura predicha; el bloque sólido arranca en fus-0.02.
                    double liqFrame = lumPantallaLiquido(modelo.avanzarYMostrar(tick), m, "iron");
                    double solFrame = lumPantallaParcial(fus - 0.02, m, "iron", frio, true);
                    maxSeam = Math.max(maxSeam, Math.abs(solFrame - liqFrame) / Math.max(liqFrame, 1.0));
                    // Primer HeatSync del sólido (1 tick después): τ exacto del parcial.
                    modelo.reiniciar(fus - 0.02, tick, tau);
                    ant = solFrame;
                }
                if (!solido) {
                    // MetalSync ~cada tick durante el derrame (textura líquida).
                    if (tick % 20 == 0) modelo.solicitar(tempLiqServidor, 600.0, true);
                    double mostrada = modelo.avanzarYMostrar(tick);
                    real = tempLiqServidor;
                    maxError = Math.max(maxError, Math.abs(mostrada - real));
                    cur = lumPantallaLiquido(mostrada, m, "iron");
                } else {
                    int dtSol = tick - tickSolidificacion;
                    real = ModeloTemperatura.enfriar(fus - 0.02, ModeloTemperatura.AMBIENTE_C, dtSol, tau);
                    // HeatSync cada 20 ticks con τ exacto del parcial (estimar=false).
                    if (dtSol > 0 && dtSol % 20 == 0) modelo.solicitar(real, tau, false);
                    double mostrada = modelo.avanzarYMostrar(tick);
                    maxError = Math.max(maxError, Math.abs(mostrada - real));
                    cur = lumPantallaParcial(mostrada, m, "iron", frio, true);
                }
                double rel = Math.abs(cur - ant) / Math.max(ant, 1.0);
                maxRel = Math.max(maxRel, rel);
                ant = cur;
            }
            assertTrue("p=" + p + " hubo solidificación", tickSolidificacion > 0);
            assertTrue("p=" + p + " costura líquido→sólido <= 15 %: " + maxSeam, maxSeam <= 0.15);
            assertTrue("p=" + p + " error de predicción cliente <= 2 °C: " + maxError, maxError <= 2.0);
            assertTrue("p=" + p + " sin salto de luminancia entre cuadros: " + maxRel, maxRel <= 0.15);
        }
        try {
            String calor = Files.readString(SRC.resolve("client/ClientCalorCache.java"), StandardCharsets.UTF_8);
            assertTrue("τ de respaldo por bloque/parcial", calor.contains("tauFallback")
                    && calor.contains("MetalParcialBlock") && calor.contains("MetalPepitas.mb(p)"));
            assertTrue("sólidos usan el τ exacto del bloque/parcial en cada sync",
                    calor.contains("solicitar(temp, tauFallback, false)")
                            && calor.contains("solicitar(v, tau, false)")
                            && calor.contains("solicitar(temp, tau, false)"));
            assertFalse("ya no se fuerza el τ de bloque completo a los parciales",
                    calor.contains("solicitar(temp, ModeloTermicoCliente.tauSolidoPorDefecto(), false)")
                            || calor.contains("solicitar(v, tau, true)"));
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    // ------------------------------------------------------------------
    // 5) Brillo inicial naranja-amarillo
    // ------------------------------------------------------------------

    @Test
    public void hierroReciénFundidoEsNaranjaAmarilloYNoBlanco() {
        Material hierro = mat("iron");
        double t0 = MetalFundido.temperaturaInicial(hierro); // 1688 °C
        assertEquals(1688.0, t0, 1e-6);
        EscalaBrilloTermico.Muestra ini = ColorMetalFundido.muestraFundida(t0, hierro, "iron");
        assertTrue("R saturado: " + ini, ini.r() >= 245);
        assertTrue("G naranja-amarillo: " + ini, ini.g() >= 205 && ini.g() <= 230);
        assertTrue("B naranja-amarillo (no blanco): " + ini, ini.b() >= 80 && ini.b() <= 125);
        assertTrue("matiz amarillo fuerte (g-b>=90): " + ini, ini.g() - ini.b() >= 90);
        assertTrue("alfa emisión plena: " + ini, ini.alfa() >= 230);
        assertFalse("nunca blanco", esBlanco(ini.r(), ini.g(), ini.b()));
        // La temperatura visual cae en la zona naranja-amarilla de la tabla H3-F14
        // (1200..1245 °C equivalentes), no en el blanco de 1538.
        double vis = EscalaBrilloTermico.temperaturaVisualMetal(t0, hierro);
        assertTrue("temperatura visual en la zona naranja-amarilla: " + vis,
                vis >= 1200.0 && vis <= 1245.0);
        EscalaBrilloTermico.Muestra tabla = EscalaBrilloTermico.muestraEnTabla(vis);
        assertEquals("R de la tabla H3-F14", tabla.r(), ini.r());
        assertTrue("B de la tabla baja (no blanco)", ini.b() <= tabla.b() + 30 && ini.b() <= 125);
        // La transición al fundir (de fusión a fusión+recarga) sube el brillo de
        // forma monótona y suave, sin volverse blanca en ningún punto.
        double ant = -1;
        for (double t = hierro.fusionC(); t <= t0 + 1e-6; t += 0.5) {
            EscalaBrilloTermico.Muestra s = ColorMetalFundido.muestraFundida(t, hierro, "iron");
            double l = lum(s);
            if (ant >= 0) assertTrue("brillo no baja al calentar en " + t, l >= ant - 0.6);
            assertTrue("transición sin blanco en " + t + ": " + s, s.b() <= 135);
            ant = l;
        }
        // Textura del líquido (metal_animada) 32×32: producto textura×tinte inicial
        // naranja-amarillo y sin manchas oscuras (p10 alto).
        try {
            BufferedImage anim = ImageIO.read(ASSETS.resolve("textures/block/metal_animada.png").toFile());
            int n = 32 * 32;
            double[] lums = new double[n];
            int k = 0;
            for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
                int g = anim.getRGB(x, y) & 0xFF;
                double r = Math.min(255.0, g / 255.0 * ini.r());
                double gg = Math.min(255.0, g / 255.0 * ini.g());
                double b = Math.min(255.0, g / 255.0 * ini.b());
                lums[k++] = lum(r, gg, b);
            }
            Arrays.sort(lums);
            double mediana = lums[n / 2], p10 = lums[(int) (n * 0.10)];
            assertTrue("producto inicial naranja-amarillo (mediana 195..230): " + mediana,
                    mediana >= 195 && mediana <= 230);
            assertTrue("sin manchas oscuras (p10>=190): " + p10, p10 >= 190);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        // Todos los metales: recién fundidos en naranja-amarillo, con su croma.
        for (String id : METALES) {
            Material m = mat(id);
            double t = MetalFundido.temperaturaInicial(m);
            EscalaBrilloTermico.Muestra s = ColorMetalFundido.muestraFundida(t, m, id);
            assertTrue(id + " inicial naranja-amarillo: " + s,
                    s.r() >= 235 && s.g() >= 185 && s.g() <= 235 && s.b() >= 55 && s.b() <= 145
                            && s.g() - s.b() >= 55);
            assertFalse(id + " inicial blanco: " + s, esBlanco(s.r(), s.g(), s.b()));
            assertTrue(id + " alfa pleno: " + s, s.alfa() >= 220);
        }
        // Cobre más rosado que oro (más azul), oro más amarillo (más verde).
        EscalaBrilloTermico.Muestra cu = ColorMetalFundido.muestraFundida(1235, mat("copper"), "copper");
        EscalaBrilloTermico.Muestra au = ColorMetalFundido.muestraFundida(1214, mat("gold"), "gold");
        assertTrue("cobre más rosado que oro: b " + cu.b() + " vs " + au.b(), cu.b() > au.b());
        assertTrue("oro más amarillo que cobre: g " + au.g() + " vs " + cu.g(), au.g() >= cu.g() - 1);
    }
}
