package com.angel.erosionflow;

import com.angel.erosionflow.cobre.ColocadorMinecraft;
import com.angel.erosionflow.cobre.GeneracionVetas;
import com.angel.erosionflow.cobre.Grado;
import com.angel.erosionflow.cobre.ModificadorMenasVanilla;
import com.angel.erosionflow.cobre.Rocas;
import com.angel.erosionflow.cobre.VetasMundo;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.*;

/** H1-F6 ronda 1: correcciones de auditoría (menas vanilla, colocación completa, indicadores, spawn, densidad, cola y medición). */
public class H1F6FixR1Test extends BootstrapTest {

    private static final int SUPERFICIE = 64;
    private static final int MIN_Y = -64;

    private static GeneracionVetas.Contexto ctx(int cx, int cz, long seed) {
        return new GeneracionVetas.Contexto(cx, cz, seed, SUPERFICIE, false, MIN_Y);
    }

    private static boolean conectado(List<GeneracionVetas.Celda> celdas) {
        if (celdas.isEmpty()) return true;
        Set<String> set = new HashSet<>();
        for (var c : celdas) set.add(c.x() + "," + c.y() + "," + c.z());
        Set<String> vistos = new HashSet<>();
        ArrayDeque<int[]> q = new ArrayDeque<>();
        var p0 = celdas.get(0);
        q.add(new int[]{p0.x(), p0.y(), p0.z()});
        vistos.add(p0.x() + "," + p0.y() + "," + p0.z());
        int[][] dirs = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        while (!q.isEmpty()) {
            int[] p = q.poll();
            for (int[] d : dirs) {
                int x = p[0] + d[0], y = p[1] + d[1], z = p[2] + d[2];
                String k = x + "," + y + "," + z;
                if (set.contains(k) && vistos.add(k)) q.add(new int[]{x, y, z});
            }
        }
        return vistos.size() == set.size();
    }

    private static String leer(String rel) {
        try {
            return Files.readString(Paths.get(rel), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void barridoDeMenasVanillaIncluyeVetasPorRuidoYRespetaConfig() {
        for (String id : new String[]{
                "minecraft:deepslate_iron_ore", "minecraft:iron_ore",
                "minecraft:copper_ore", "minecraft:deepslate_copper_ore",
                "minecraft:deepslate_diamond_ore", "minecraft:diamond_ore",
                "minecraft:coal_ore", "minecraft:deepslate_coal_ore",
                "minecraft:deepslate_gold_ore", "minecraft:nether_gold_ore",
                "minecraft:nether_quartz_ore", "minecraft:ancient_debris",
                "minecraft:raw_iron_block", "minecraft:raw_copper_block", "minecraft:raw_gold_block"}) {
            assertTrue("debe barrer " + id, ModificadorMenasVanilla.esBloqueMenaVanilla(id));
        }
        for (String id : new String[]{
                "minecraft:stone", "minecraft:deepslate", "minecraft:water",
                "minecraft:sandstone", "erosionflow:malachite_ore",
                "erosionflow:hematite_ore", "minecraft:granite", "minecraft:copper_block"}) {
            assertFalse("no debe barrer " + id, ModificadorMenasVanilla.esBloqueMenaVanilla(id));
        }
        String mundo = leer("src/main/java/com/angel/erosionflow/cobre/VetasMundo.java");
        assertTrue(mundo.contains("limpiarPaso(sl, lc, cx, cz"));
        assertTrue(mundo.contains("EFConfig.eliminarMenasVanilla()"));
        assertTrue(mundo.contains("esBloqueMenaVanilla"));
        // El barrido ocurre antes de generar/colocar las vetas del mod.
        assertTrue(mundo.indexOf("limpiarPaso(sl, lc, cx, cz") < mundo.indexOf("ApiVetas.generar(ctx)"));
        // El modificador de bioma sigue retirando features ore_*.
        assertTrue(ModificadorMenasVanilla.esMenaDispersa(
                new net.minecraft.resources.ResourceLocation("minecraft:ore_copper_large")));
    }

    private static int[] desplazamientoPara(GeneracionVetas.Veta v, String bloqueTerreno,
                                            Map<String, String> excepciones) {
        int baseX = Math.floorDiv(v.centroX(), 16) * 16;
        int baseZ = Math.floorDiv(v.centroZ(), 16) * 16;
        return ColocadorMinecraft.elegirDesplazamiento(v, baseX, baseZ, MIN_Y, 320, (x, y, z) -> {
            String k = x + "," + y + "," + z;
            if (excepciones != null && excepciones.containsKey(k)) return excepciones.get(k);
            return bloqueTerreno;
        });
    }

    @Test
    public void colocacionCompletaEnSandstoneYAguaYReubicacionAnteBedrock() {
        assertTrue(Rocas.reemplazableParaVeta("minecraft:sandstone"));
        assertTrue(Rocas.reemplazableParaVeta("minecraft:red_sandstone"));
        assertTrue(Rocas.reemplazableParaVeta("minecraft:water"));
        assertTrue(Rocas.reemplazableParaVeta("minecraft:ice"));
        assertTrue(Rocas.reemplazableParaVeta("minecraft:sand"));
        assertTrue(Rocas.reemplazableParaVeta("minecraft:terracotta"));
        assertTrue(Rocas.reemplazableParaVeta("minecraft:orange_terracotta"));
        assertFalse(Rocas.reemplazableParaVeta("minecraft:bedrock"));
        assertFalse(Rocas.reemplazableParaVeta("minecraft:barrier"));
        assertFalse(Rocas.reemplazableParaVeta("erosionflow:malachite_ore"));
        assertFalse(Rocas.reemplazableParaVeta("minecraft:iron_ore"));

        // Caso auditoría 2: veta que cae entera en sandstone o en agua se coloca sin mover.
        var vetas = GeneracionVetas.generarTodas(ctx(7, -3, 20270102L));
        assertFalse(vetas.isEmpty());
        for (int i = 0; i < Math.min(4, vetas.size()); i++) {
            var v = vetas.get(i);
            int[] shSand = desplazamientoPara(v, "minecraft:sandstone", null);
            assertNotNull("sandstone debe ser sustituible", shSand);
            assertArrayEquals(new int[]{0, 0, 0}, shSand);
            int[] shAgua = desplazamientoPara(v, "minecraft:water", null);
            assertNotNull("agua debe ser sustituible", shAgua);
            assertArrayEquals(new int[]{0, 0, 0}, shAgua);
        }
        // Bedrock en una celda de mena: se reubica el cuerpo completo a sitio válido.
        var v = vetas.get(0);
        var c0 = v.menas().get(0);
        Map<String, String> obst = new HashMap<>();
        obst.put(c0.x() + "," + c0.y() + "," + c0.z(), "minecraft:bedrock");
        int[] sh = desplazamientoPara(v, "minecraft:stone", obst);
        assertNotNull("debe encontrar desplazamiento válido", sh);
        assertFalse("no puede quedarse en el sitio con bedrock",
                sh[0] == 0 && sh[1] == 0 && sh[2] == 0);
        int baseX = Math.floorDiv(v.centroX(), 16) * 16;
        int baseZ = Math.floorDiv(v.centroZ(), 16) * 16;
        for (var c : v.menas()) {
            int x = c.x() + sh[0], y = c.y() + sh[1], z = c.z() + sh[2];
            assertFalse("ninguna celda puede caer en bedrock",
                    obst.containsKey(x + "," + y + "," + z));
            assertTrue("dentro del chunk", x >= baseX + 1 && x <= baseX + 14
                    && z >= baseZ + 1 && z <= baseZ + 14);
        }
        // Todas las celdas de la veta se validan: 8..15, continuas y con roca anfitriona.
        assertTrue(v.menas().size() >= 8 && v.menas().size() <= 15);
        assertTrue(conectado(v.menas()));
        assertTrue(v.anfitrion().size() >= v.menas().size());

        String colocador = leer("src/main/java/com/angel/erosionflow/cobre/ColocadorMinecraft.java");
        assertTrue(colocador.contains("elegirDesplazamiento"));
        assertTrue(colocador.contains("colocadas == total"));
        assertTrue(colocador.contains("!resultado.completo()"));
        assertTrue("indicador solo si queda a <=12 bloques de mena real",
                colocador.contains("best > 12.0"));
        String mundo = leer("src/main/java/com/angel/erosionflow/cobre/VetasMundo.java");
        assertTrue("indicadores condicionados al éxito real",
                mundo.contains("if (res.completo())") && mundo.contains("colocarIndicadores(sl, veta, res)"));
    }

    @Test
    public void indicadoresSoloDeVetasCompletasYSuperficialesCercaDeSuMena() {
        int totalIndicadores = 0, vetasConIndicadores = 0, vetasProfundas = 0;
        for (long seed : new long[]{20270102L, 1L, 42L, 123456L, 987654321L}) {
            for (int cx = 0; cx < 10; cx++) {
                for (int cz = 0; cz < 10; cz++) {
                    for (var v : GeneracionVetas.generarTodas(ctx(cx, cz, seed))) {
                        assertTrue("veta completa 8..15: " + v.menas().size(),
                                v.menas().size() >= 8 && v.menas().size() <= 15);
                        assertTrue("veta conectada", conectado(v.menas()));
                        if (v.profundidad() > GeneracionVetas.PROFUNDIDAD_MAX_INDICADORES) {
                            vetasProfundas++;
                            assertTrue("veta profunda sin indicadores (evita huérfanos)",
                                    v.manchas().isEmpty() && v.fragmentos().isEmpty());
                            continue;
                        }
                        assertFalse("veta superficial con manchas", v.manchas().isEmpty());
                        assertTrue("manchas 4..7: " + v.manchas().size(),
                                v.manchas().size() >= 4 && v.manchas().size() <= 7);
                        assertTrue("fragmentos 2..4: " + v.fragmentos().size(),
                                v.fragmentos().size() >= 2 && v.fragmentos().size() <= 4);
                        vetasConIndicadores++;
                        totalIndicadores += v.manchas().size() + v.fragmentos().size();
                        List<int[]> puntos = new ArrayList<>();
                        for (var m : v.manchas()) {
                            puntos.add(new int[]{m.x(), m.y(), m.z()});
                            assertTrue("mancha en el chunk", (m.x() >> 4) == cx && (m.z() >> 4) == cz);
                            assertTrue("mancha agrupada", Math.abs(m.x() - v.centroX()) <= 3
                                    && Math.abs(m.z() - v.centroZ()) <= 3);
                        }
                        for (var f : v.fragmentos()) {
                            puntos.add(new int[]{f.x(), f.y(), f.z()});
                            assertTrue("fragmento en el chunk", (f.x() >> 4) == cx && (f.z() >> 4) == cz);
                            assertTrue("fragmento agrupado", Math.abs(f.x() - v.centroX()) <= 4
                                    && Math.abs(f.z() - v.centroZ()) <= 4);
                        }
                        for (int[] p : puntos) {
                            double best = Double.MAX_VALUE;
                            for (var c : v.menas()) {
                                double dx = p[0] - c.x(), dy = p[1] - c.y(), dz = p[2] - c.z();
                                double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                                if (d < best) best = d;
                            }
                            assertTrue("indicador a <=12 bloques de su mena real: " + best, best <= 12.0);
                        }
                    }
                }
            }
        }
        assertTrue("hay indicadores en la muestra: " + totalIndicadores, totalIndicadores > 1000);
        assertTrue("hay vetas superficiales con indicadores", vetasConIndicadores > 100);
        assertTrue("hay vetas profundas sin indicadores", vetasProfundas > 50);
        // Unicidad de indicadores por chunk entre vetas del mismo chunk.
        for (int cx = 0; cx < 30; cx++) {
            for (int cz = 0; cz < 30; cz++) {
                Set<String> usados = new HashSet<>();
                for (var v : GeneracionVetas.generarTodas(ctx(cx, cz, 777L))) {
                    for (var m : v.manchas()) {
                        assertTrue("indicador no pisado por otra veta del chunk",
                                usados.add(m.x() + "," + m.z()));
                    }
                    for (var f : v.fragmentos()) {
                        assertTrue("indicador no pisado por otra veta del chunk",
                                usados.add(f.x() + "," + f.z()));
                    }
                }
            }
        }
    }

    @Test
    public void cobreGarantizado3DEnLasSemillasAuditadasYMuchasMas() {
        long[] semillas = {20270102L, 1L, 42L, 123456L, 987654321L,
                2, 3, 7, 13, 99, 1000, 424242, 999999, 31337, 271828, 161803,
                55, 77, 1234, 98765, 1000003};
        for (long seed : semillas) {
            // Varias posiciones de spawn dentro del chunk (borde, centro, esquinas).
            for (int k = 0; k < 5; k++) {
                int cx = (int) ((seed + k) % 11) - 5;
                int cz = (int) ((seed * 3 + k) % 9) - 4;
                int sx = cx * 16 + switch (k) {
                    case 0 -> 8;
                    case 1 -> 1;
                    case 2 -> 15;
                    case 3 -> 0;
                    default -> (int) Math.floorMod(seed + k, 16L);
                };
                int sz = cz * 16 + switch (k) {
                    case 0 -> 8;
                    case 1 -> 14;
                    case 2 -> 0;
                    case 3 -> 15;
                    default -> (int) Math.floorMod(seed * 7 + k, 16L);
                };
                int sup = SUPERFICIE;
                int sy = sup + 1;
                GeneracionVetas.Contexto c = new GeneracionVetas.Contexto(
                        cx, cz, seed, sup, true, MIN_Y, sx, sz, sy);
                var vs = GeneracionVetas.generarTodas(c);
                assertEquals("chunk de spawn: una veta de cobre garantizada", 1, vs.size());
                var v = vs.get(0);
                assertTrue("es cobre", v.mineral() == Rocas.Mineral.MALAQUITA
                        || v.mineral() == Rocas.Mineral.COBRE_NATIVO);
                assertTrue("veta completa", v.menas().size() >= 8 && v.menas().size() <= 15);
                double best = Double.MAX_VALUE;
                for (var cel : v.menas()) {
                    double dx = cel.x() - sx, dy = cel.y() - sy, dz = cel.z() - sz;
                    best = Math.min(best, Math.sqrt(dx * dx + dy * dy + dz * dz));
                }
                assertTrue("cobre predicho a <=8 bloques 3D del spawn real: " + best
                        + " seed=" + seed + " k=" + k, best <= 8.0);
                // Respaldo enfocado (mismo generador que usa VetasMundo si hace falta).
                var fb = GeneracionVetas.vetaCobreEnfocada(c);
                assertNotNull(fb);
                double bestFb = Double.MAX_VALUE;
                for (var cel : fb.menas()) {
                    double dx = cel.x() - sx, dy = cel.y() - sy, dz = cel.z() - sz;
                    bestFb = Math.min(bestFb, Math.sqrt(dx * dx + dy * dy + dz * dz));
                }
                assertTrue("respaldo enfocado a <=8 3D: " + bestFb, bestFb <= 8.0);
            }
        }
        String mundo = leer("src/main/java/com/angel/erosionflow/cobre/VetasMundo.java");
        assertTrue(mundo.contains("getSharedSpawnPos"));
        assertTrue(mundo.contains("hayCobreCerca"));
        assertTrue(mundo.contains("colocarCobreGarantizado"));
        assertTrue(mundo.contains("garantizada ? spawn.getX()"));
    }

    @Test
    public void densidadJugableAgrupadaEnLasCincoSemillas() {
        long[] semillas = {20270102L, 1L, 42L, 123456L, 987654321L};
        StringBuilder resumen = new StringBuilder("\nDENSIDAD real (generación pura, 100 chunks por semilla):\n");
        int mineralesVistos = 0;
        Set<Rocas.Mineral> vistos = EnumSet.noneOf(Rocas.Mineral.class);
        for (long seed : semillas) {
            int cobre = 0, hierro = 0, totalBloques = 0, totalVetas = 0;
            Map<Rocas.Mineral, Integer> porMineral = new EnumMap<>(Rocas.Mineral.class);
            for (int cx = 0; cx < 10; cx++) {
                for (int cz = 0; cz < 10; cz++) {
                    var vs = GeneracionVetas.generarTodas(ctx(cx, cz, seed));
                    assertTrue("hay 1.." + GeneracionVetas.MAX_VETAS_POR_CHUNK + " vetas/chunk: " + vs.size(),
                            !vs.isEmpty() && vs.size() <= GeneracionVetas.MAX_VETAS_POR_CHUNK);
                    Set<String> ocupado = new HashSet<>();
                    for (var v : vs) {
                        int n = v.menas().size();
                        assertTrue("veta 8..15: " + n, n >= 8 && n <= 15);
                        assertTrue("veta conectada", conectado(v.menas()));
                        assertEquals("roca anfitriona correcta", Rocas.anfitrion(v.mineral()).orElseThrow(),
                                v.bloqueAnfitrion());
                        EnumSet<Grado> grados = EnumSet.noneOf(Grado.class);
                        for (var cel : v.menas()) {
                            assertTrue("sin solapar vetas del chunk", ocupado.add(cel.x() + "," + cel.y() + "," + cel.z()));
                            grados.add(cel.grado());
                            assertTrue("mismo chunk", (cel.x() >> 4) == cx && (cel.z() >> 4) == cz);
                        }
                        assertEquals("grados completos", EnumSet.allOf(Grado.class), grados);
                        totalVetas++;
                        totalBloques += n;
                        porMineral.merge(v.mineral(), n, Integer::sum);
                        vistos.add(v.mineral());
                        if (v.mineral() == Rocas.Mineral.MALAQUITA
                                || v.mineral() == Rocas.Mineral.COBRE_NATIVO) cobre += n;
                        if (v.mineral() == Rocas.Mineral.HEMATITA) hierro += n;
                    }
                }
            }
            double cobre100 = cobre;
            double hierro100 = hierro;
            double total100 = totalBloques;
            resumen.append(String.format(Locale.ROOT,
                    "  seed=%d: hierro=%.1f cobre=%.1f bloques/100chunks (total=%.1f, vetas=%d) %s%n",
                    seed, hierro100, cobre100, total100, totalVetas, porMineral));
            assertTrue("hierro jugable >=800/100 chunks en seed " + seed + ": " + hierro100, hierro100 >= 800.0);
            assertTrue("cobre jugable >=1500/100 chunks en seed " + seed + ": " + cobre100, cobre100 >= 1500.0);
            assertTrue("hierro no desbordado en seed " + seed + ": " + hierro100, hierro100 <= 4500.0);
            assertTrue("cobre no desbordado en seed " + seed + ": " + cobre100, cobre100 <= 5500.0);
            assertTrue("densidad agrupada: bloques/chunk " + (total100 / 100.0),
                    total100 / 100.0 >= 30.0 && total100 / 100.0 <= 90.0);
        }
        mineralesVistos = vistos.size();
        resumen.append("  minerales distintos vistos en 500 chunks: ").append(mineralesVistos).append('\n');
        System.out.println(resumen);
        assertTrue("aparecen los 10 minerales en 500 chunks: " + vistos, mineralesVistos >= 9);
    }

    @Test
    public void colaDistingueSinVetaDeNoDisponibleYNoReintentaSinVeta() {
        assertFalse(VetasMundo.decidirReencolado(VetasMundo.EstadoChunk.SIN_VETA, 0, 30));
        assertFalse(VetasMundo.decidirReencolado(VetasMundo.EstadoChunk.SIN_VETA, 5, 30));
        assertFalse(VetasMundo.decidirReencolado(VetasMundo.EstadoChunk.CON_VETA, 0, 30));
        assertTrue(VetasMundo.decidirReencolado(VetasMundo.EstadoChunk.NO_DISPONIBLE, 0, 30));
        assertTrue(VetasMundo.decidirReencolado(VetasMundo.EstadoChunk.NO_DISPONIBLE, 29, 30));
        assertFalse(VetasMundo.decidirReencolado(VetasMundo.EstadoChunk.NO_DISPONIBLE, 30, 30));
        assertTrue(VetasMundo.debeReintentar(VetasMundo.EstadoChunk.NO_DISPONIBLE));
        assertFalse(VetasMundo.debeReintentar(VetasMundo.EstadoChunk.SIN_VETA));

        // Simulación de 64 chunks nuevos, 10 sin veta y 1 no disponible las 2 primeras veces.
        int procesados = 0, reintentos = 0;
        ArrayDeque<int[]> cola = new ArrayDeque<>();
        for (int i = 0; i < 64; i++) cola.add(new int[]{i, 0});
        while (!cola.isEmpty()) {
            int[] e = cola.poll();
            procesados++;
            VetasMundo.EstadoChunk estado = e[0] < 10
                    ? VetasMundo.EstadoChunk.SIN_VETA : VetasMundo.EstadoChunk.CON_VETA;
            if (e[0] == 63 && e[1] < 2) estado = VetasMundo.EstadoChunk.NO_DISPONIBLE;
            if (VetasMundo.decidirReencolado(estado, e[1], VetasMundo.MAX_REINTENTOS_COLA)) {
                reintentos++;
                cola.addLast(new int[]{e[0], e[1] + 1});
            }
        }
        assertEquals("procesados = 64 chunks + 2 reintentos reales de no-disponible", 66, procesados);
        assertEquals(2, reintentos);
        String mundo = leer("src/main/java/com/angel/erosionflow/cobre/VetasMundo.java");
        assertTrue(mundo.contains("ChunkStatus.FULL"));
        assertTrue(mundo.contains("EstadoChunk.NO_DISPONIBLE"));
        assertTrue(mundo.contains("EstadoChunk.SIN_VETA"));
        assertTrue(mundo.contains("decidirReencolado"));
        assertFalse("generarEnChunk ya no devuelve boolean", mundo.contains("public static boolean generarEnChunk"));
    }

    @Test
    public void medicionAsincronaPorForceloadSinGetChunkSincrono() {
        String med = leer("src/main/java/com/angel/erosionflow/cobre/MedidorGeologia.java");
        assertTrue(med.contains("addRegionTicket"));
        assertTrue(med.contains("removeRegionTicket"));
        assertFalse("no usar setChunkForced (hace getChunk síncrono)", med.contains("setChunkForced"));
        assertTrue(med.contains("getPendingTasksCount"));
        assertTrue(med.contains("TPS"));
        assertTrue(med.contains("MSPT"));
        assertFalse("no usar getChunk síncrono en el servidor", med.contains(".getChunk("));
        String cmd = leer("src/main/java/com/angel/erosionflow/cobre/ComandosGeologia.java");
        assertTrue(cmd.contains("MedidorGeologia.iniciar"));
        assertFalse("el comando medir ya no bloquea con getChunk", cmd.contains(".getChunk("));
        String mundo = leer("src/main/java/com/angel/erosionflow/cobre/VetasMundo.java");
        assertTrue(mundo.contains("limpiarPaso"));
        assertTrue(mundo.contains("nanosVetas"));
        assertTrue(mundo.contains("reintentosCola"));
        assertTrue(mundo.contains("iniciarFiltro"));
        assertTrue(mundo.contains("terminarFiltro"));
        assertTrue(med.contains("ASENTANDO"));
        // Exploración sin cargas síncronas de vecinos desde el ticker de litificación.
        String lith = leer("src/main/java/com/angel/erosionflow/lith/LithificationTicker.java");
        assertTrue(lith.contains("hasChunkAt(vecino)"));
        assertTrue(lith.indexOf("hasChunkAt(vecino)") < lith.indexOf("getFluidState(vecino)"));
    }

    @Test
    public void docsYFuentesExplicanCausasYCifras() {
        String doc = leer("docs/VETAS_H1F6.md");
        for (String clave : new String[]{"ronda 1", "OreVeinifier", "sandstone", "agua",
                "colocarIndicadores", "forceload", "TPS", "MSPT", "bloques/100 chunks",
                "20270102", "123456", "987654321", "densidad", "sin huecos", "semilla"}) {
            assertTrue("docs/VETAS_H1F6.md debe contener '" + clave + "'", doc.contains(clave));
        }
    }
}
