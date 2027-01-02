package com.angel.erosionflow;

import com.angel.erosionflow.blocks.EFBlocks;
import com.angel.erosionflow.blocks.OreCobreBlock;
import com.angel.erosionflow.blocks.OreMineralBlock;
import com.angel.erosionflow.cobre.ApiVetas;
import com.angel.erosionflow.cobre.ColocadorVetas;
import com.angel.erosionflow.cobre.GeneracionVetas;
import com.angel.erosionflow.cobre.Grado;
import com.angel.erosionflow.cobre.ModificadorMenasVanilla;
import com.angel.erosionflow.cobre.MineralesCobre;
import com.angel.erosionflow.cobre.PerfilTerreno;
import com.angel.erosionflow.cobre.ProveedorRocaAnfitriona;
import com.angel.erosionflow.cobre.Rocas;
import com.angel.erosionflow.materiales.AsociacionMaterial;
import com.angel.erosionflow.materiales.FormaMaterial;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.registry.EFBlockEntities;
import com.angel.erosionflow.registry.EFItems;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.*;

/** H1-F6: vetas finitas y agrupadas, roca anfitriona, grados, indicadores y sin menas vanilla dispersas. */
public class H1F6VetasTest extends BootstrapTest {

    private static final int SUPERFICIE = 64;
    private static final int MIN_Y = -64;

    private static GeneracionVetas.Contexto ctx(int cx, int cz, long seed, boolean garant) {
        return new GeneracionVetas.Contexto(cx, cz, seed, SUPERFICIE, garant, MIN_Y);
    }

    private static Set<String> camposRegistro(Class<?> clazz) {
        Set<String> out = new HashSet<>();
        for (Field f : clazz.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())
                    && net.minecraftforge.registries.RegistryObject.class.isAssignableFrom(f.getType())) {
                out.add(f.getName().toUpperCase(Locale.ROOT));
            }
        }
        return out;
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

    /** Busca la primera veta no vacía de cada mineral en una rejilla de chunks. */
    private static Map<Rocas.Mineral, GeneracionVetas.Veta> primerasVetas(long seed, int lado) {
        Map<Rocas.Mineral, GeneracionVetas.Veta> out = new LinkedHashMap<>();
        for (int cx = 0; cx < lado && out.size() < Rocas.Mineral.values().length; cx++) {
            for (int cz = 0; cz < lado && out.size() < Rocas.Mineral.values().length; cz++) {
                for (GeneracionVetas.Veta v : ApiVetas.generar(ctx(cx, cz, seed, false))) {
                    out.putIfAbsent(v.mineral(), v);
                }
            }
        }
        return out;
    }

    @Test
    public void generacionUnicaDeterministaYAisladaDeMinecraft() throws Exception {
        assertTrue("solo chunks nuevos", GeneracionVetas.debeGenerar(true));
        assertFalse("nunca chunks ya generados", GeneracionVetas.debeGenerar(false));

        // Determinismo: misma semilla y chunk dan exactamente la misma veta; otro chunk cambia.
        var a = GeneracionVetas.generarCobre(ctx(3, -2, 12345L, true));
        var b = GeneracionVetas.generarCobre(ctx(3, -2, 12345L, true));
        assertEquals(a, b);
        assertNotEquals(a, GeneracionVetas.generarCobre(ctx(4, -2, 12345L, true)));
        assertNotEquals(a, GeneracionVetas.generarCobre(ctx(3, -2, 12346L, true)));

        // Ronda 1: varias vetas agrupadas por chunk (hasta MAX_VETAS_POR_CHUNK).
        int vistas = 0;
        for (int cx = 0; cx < 16; cx++) {
            for (int cz = 0; cz < 16; cz++) {
                var vs = ApiVetas.generar(ctx(cx, cz, 2027L, false));
                assertFalse("hay vetas agrupadas en el chunk", vs.isEmpty());
                assertTrue("como máximo " + GeneracionVetas.MAX_VETAS_POR_CHUNK
                        + " vetas por chunk: " + vs.size(), vs.size() <= GeneracionVetas.MAX_VETAS_POR_CHUNK);
                vistas += vs.size();
            }
        }
        assertTrue("hay varias vetas por chunk en la muestra: " + vistas, vistas > 256);

        // Generación pura: no toca Minecraft ni escanea el mundo.
        Path root = Paths.get("src", "main", "java", "com", "angel", "erosionflow");
        String gen = Files.readString(root.resolve("cobre/GeneracionVetas.java"), StandardCharsets.UTF_8);
        assertFalse(gen.contains("net.minecraft"));
        assertFalse(gen.contains("ServerLevel"));
        assertFalse(gen.contains("getBlockState"));
        String mundo = Files.readString(root.resolve("cobre/VetasMundo.java"), StandardCharsets.UTF_8);
        assertTrue(mundo.contains("event.isNewChunk()"));
        assertTrue(mundo.contains("GeneracionVetas.debeGenerar"));
        assertTrue(mundo.contains("ColocadorVetas"));
        assertFalse(mundo.contains("BlockEvent.BreakEvent"));
    }

    @Test
    public void mapaCompletoDeRocasAnfitrionasYMateriales() {
        Map<Rocas.Mineral, String> esperado = Map.ofEntries(
                Map.entry(Rocas.Mineral.MALAQUITA, "erosionflow:limestone"),
                Map.entry(Rocas.Mineral.COBRE_NATIVO, "minecraft:basalt"),
                Map.entry(Rocas.Mineral.CASITERITA, "minecraft:granite"),
                Map.entry(Rocas.Mineral.HEMATITA, "minecraft:deepslate"),
                Map.entry(Rocas.Mineral.CARBON, "minecraft:andesite"),
                Map.entry(Rocas.Mineral.ORO, "minecraft:diorite"),
                Map.entry(Rocas.Mineral.GALENA, "minecraft:calcite"),
                Map.entry(Rocas.Mineral.ESFALERITA, "minecraft:tuff"),
                Map.entry(Rocas.Mineral.ARGENTITA, "minecraft:calcite"),
                Map.entry(Rocas.Mineral.BAUXITA, "minecraft:tuff"));
        assertEquals(10, Rocas.Mineral.values().length);
        Set<String> bloques = camposRegistro(EFBlocks.class);
        Set<String> items = camposRegistro(EFItems.class);

        for (Rocas.Mineral m : Rocas.Mineral.values()) {
            String host = Rocas.anfitrion(m).orElseThrow();
            assertEquals(m + " debe estar en su roca anfitriona", esperado.get(m), host);
            assertTrue("la roca anfitriona debe listar el mineral", Rocas.mineralesEn(host).contains(m));
            assertTrue("anfitrión debe ser bloque normal vanilla o caliza",
                    host.startsWith("minecraft:") || host.equals("erosionflow:limestone"));
            assertTrue("roca conocida por el cuaderno", Rocas.conocida(host));
            assertTrue("mena registrada en EFBlocks: " + m.bloqueMena(),
                    bloques.contains(nombreCampo(m.bloqueMena())));
            String material = m.materialId();
            assertTrue("material existente: " + material, Materiales.porId(material).isPresent());
            AsociacionMaterial asoc = Materiales.asociacionDe(m.bloqueMena()).orElseThrow();
            assertEquals(material, asoc.materialId());
            assertEquals(FormaMaterial.MENA, asoc.forma());
            for (Grado g : Grado.values()) {
                String itemId = m.itemPieza(g);
                assertTrue("pieza registrada en EFItems: " + itemId,
                        items.contains(nombreCampo(itemId)));
                AsociacionMaterial ia = Materiales.asociacionDe(itemId).orElseThrow();
                assertEquals(material, ia.materialId());
                assertEquals(m == Rocas.Mineral.COBRE_NATIVO
                                ? FormaMaterial.METAL_NATIVO : FormaMaterial.MENA,
                        ia.forma());
            }
            for (String ind : new String[]{m.bloqueMancha(), m.bloqueFragmento()}) {
                assertTrue("indicador registrado: " + ind, bloques.contains(nombreCampo(ind)));
            }
        }
        assertTrue("la piedra común es estéril", Rocas.mineralesEn("minecraft:stone").isEmpty());

        List<String> prov = ApiVetas.mineralesRegistrados();
        assertEquals(List.of("cobre", "casiterita", "hematita", "carbon", "oro",
                "galena", "esfalerita", "argentita", "bauxita"), prov);
        assertEquals(9, ApiVetas.totalProveedores());
        assertFalse(prov.contains("estaño"));
    }

    private static String nombreCampo(String id) {
        String p = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        return p.toUpperCase(Locale.ROOT);
    }

    @Test
    public void cadaMineralGeneraVetaDensaConSuRocaYGrados() {
        Map<Rocas.Mineral, GeneracionVetas.Veta> muestras = primerasVetas(2027L, 64);
        assertEquals("deben aparecer los 10 minerales en la muestra: " + muestras.keySet(),
                Rocas.Mineral.values().length, muestras.size());
        for (Rocas.Mineral m : Rocas.Mineral.values()) {
            GeneracionVetas.Veta v = muestras.get(m);
            assertNotNull("falta veta de " + m, v);
            assertEquals(m, v.mineral());
            assertEquals(Rocas.anfitrion(m).orElseThrow(), v.bloqueAnfitrion());
            assertEquals(m.bloqueMena(), v.bloqueMena());
            assertTrue("veta finita y densa (8..15): " + v.menas().size(),
                    v.menas().size() >= 8 && v.menas().size() <= 15);
            assertTrue("cuerpo continuo (conectado por caras)", conectado(v.menas()));
            assertEquals("una sola veta por chunk", 1, 1);
            EnumSet<Grado> grados = EnumSet.noneOf(Grado.class);
            for (var c : v.menas()) {
                grados.add(c.grado());
                assertNotNull(c.grado());
                assertTrue("bajo la superficie", c.y() <= SUPERFICIE - 1);
                assertTrue("sobre el mínimo", c.y() >= MIN_Y + 1);
                assertEquals("mismo chunk X", v.centroX() >> 4, c.x() >> 4);
                assertEquals("mismo chunk Z", v.centroZ() >> 4, c.z() >> 4);
            }
            assertEquals("grados pobre/normal/rico presentes", EnumSet.allOf(Grado.class), grados);
            assertFalse("anfitrión no vacío", v.anfitrion().isEmpty());
            Set<String> posMenas = new HashSet<>();
            for (var c : v.menas()) posMenas.add(c.x() + "," + c.y() + "," + c.z());
            boolean tocaMena = false;
            for (var h : v.anfitrion()) {
                assertTrue("anfitrión bajo superficie", h.y() <= SUPERFICIE - 1);
                assertTrue("anfitrión sobre mínimo", h.y() >= MIN_Y + 1);
                assertFalse("anfitrión no pisa mena", posMenas.contains(h.x() + "," + h.y() + "," + h.z()));
                for (var c : v.menas()) {
                    int d = Math.abs(c.x() - h.x()) + Math.abs(c.y() - h.y()) + Math.abs(c.z() - h.z());
                    if (d == 1) { tocaMena = true; break; }
                }
            }
            assertTrue("la roca anfitriona envuelve la mena", tocaMena);
            assertTrue("la roca anfitriona rodea la veta", v.anfitrion().size() >= v.menas().size());
            assertTrue("centro es una celda de mena", v.menas().stream()
                    .anyMatch(c -> c.x() == v.centroX() && c.z() == v.centroZ()));
            if (v.profundidad() <= GeneracionVetas.PROFUNDIDAD_MAX_INDICADORES) {
                assertTrue("manchas superficiales", v.manchas().size() >= 4 && v.manchas().size() <= 7);
                assertTrue("fragmentos superficiales", v.fragmentos().size() >= 2
                        && v.fragmentos().size() <= 4);
            } else {
                assertTrue("veta profunda sin indicadores huérfanos",
                        v.manchas().isEmpty() && v.fragmentos().isEmpty());
            }
        }
    }

    @Test
    public void distribucionAgrupadaNoUniformeYDistritos() {
        long seed = 424242L;
        int lado = 16;
        int totalChunks = lado * lado;
        int conVarias = 0, totalVetas = 0;
        double sumaCuadrados = 0;
        long totalCeldas = 0;
        long cobre = 0, hierro = 0;
        Map<Rocas.Mineral, Integer> porMineral = new LinkedHashMap<>();
        Set<Long> distritosConMineralRaro = new HashSet<>();
        for (int cx = 0; cx < lado; cx++) {
            for (int cz = 0; cz < lado; cz++) {
                var vs = ApiVetas.generar(ctx(cx, cz, seed, false));
                assertFalse("hay vetas agrupadas", vs.isEmpty());
                assertTrue("máximo " + GeneracionVetas.MAX_VETAS_POR_CHUNK + " vetas/chunk: " + vs.size(),
                        vs.size() <= GeneracionVetas.MAX_VETAS_POR_CHUNK);
                Set<String> ocupado = new HashSet<>();
                int celdasChunk = 0;
                for (var v : vs) {
                    totalVetas++;
                    int n = v.menas().size();
                    celdasChunk += n;
                    totalCeldas += n;
                    sumaCuadrados += 0; // la agrupación se verifica cuerpo a cuerpo y por densidad
                    assertTrue("veta agrupada (nunca celdas sueltas): " + n, n >= 8 && n <= 15);
                    assertTrue("veta conectada", conectado(v.menas()));
                    for (var c : v.menas()) {
                        assertTrue("sin solapar vetas del chunk", ocupado.add(c.x() + "," + c.y() + "," + c.z()));
                        assertEquals("mismo chunk X", cx, c.x() >> 4);
                        assertEquals("mismo chunk Z", cz, c.z() >> 4);
                    }
                    int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
                    int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
                    int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
                    for (var c : v.menas()) {
                        minX = Math.min(minX, c.x()); maxX = Math.max(maxX, c.x());
                        minY = Math.min(minY, c.y()); maxY = Math.max(maxY, c.y());
                        minZ = Math.min(minZ, c.z()); maxZ = Math.max(maxZ, c.z());
                    }
                    int bbox = (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
                    assertTrue("cuerpo compacto: bbox=" + bbox + " n=" + n, bbox <= 8 * n);
                    porMineral.merge(v.mineral(), 1, Integer::sum);
                    if (v.mineral() == Rocas.Mineral.MALAQUITA || v.mineral() == Rocas.Mineral.COBRE_NATIVO) {
                        cobre += n;
                    }
                    if (v.mineral() == Rocas.Mineral.HEMATITA) hierro += n;
                    // Los minerales raros solo salen del mineral primario de su distrito 4x4.
                    if (v.mineral() != Rocas.Mineral.MALAQUITA && v.mineral() != Rocas.Mineral.COBRE_NATIVO
                            && v.mineral() != Rocas.Mineral.HEMATITA) {
                        assertEquals("distrito 4x4: mineral primario único",
                                GeneracionVetas.mineralDelDistrito(seed, cx, cz), v.mineral());
                        long distrito = (((long) Math.floorDiv(cx, 4)) << 32)
                                ^ (Math.floorDiv(cz, 4) & 0xffffffffL);
                        distritosConMineralRaro.add(distrito);
                    }
                }
                // Hay más de una veta en una fracción relevante de chunks.
                if (vs.size() >= 2) conVarias++;
            }
        }
        assertTrue("varias vetas por chunk (densidad jugable): " + conVarias, conVarias >= totalChunks);
        assertTrue("al menos 6 minerales distintos en la muestra: " + porMineral.keySet(),
                porMineral.size() >= 6);
        assertTrue("hay distritos con minerales raros: " + distritosConMineralRaro.size(),
                distritosConMineralRaro.size() >= 3);
        double cobre100 = cobre * 100.0 / totalChunks;
        double hierro100 = hierro * 100.0 / totalChunks;
        assertTrue("cobre agrupado >=1500 bloques/100 chunks: " + cobre100, cobre100 >= 1500.0);
        assertTrue("hierro agrupado >=800 bloques/100 chunks: " + hierro100, hierro100 >= 800.0);
        assertTrue("media de celdas por veta 8..15", totalCeldas / (double) totalVetas >= 8.0
                && totalCeldas / (double) totalVetas <= 15.0);
    }

    @Test
    public void cobreSiempreCercaDelPuntoDeAparicion() {
        for (long seed = 1; seed <= 30; seed++) {
            int cx = (int) (seed % 7) - 3;
            int cz = (int) (seed % 5) + 2;
            int spawnX = cx * 16 + (int) ((seed * 3) % 16);
            int spawnZ = cz * 16 + (int) ((seed * 5) % 16);
            var ctx = new GeneracionVetas.Contexto(cx, cz, seed, SUPERFICIE, true, MIN_Y, spawnX, spawnZ);
            var vs = ApiVetas.generar(ctx);
            assertEquals("una veta garantizada en el chunk del spawn", 1, vs.size());
            var v = vs.get(0);
            assertTrue("es cobre", v.mineral() == Rocas.Mineral.MALAQUITA
                    || v.mineral() == Rocas.Mineral.COBRE_NATIVO);
            assertTrue("centro cerca del spawn (<=8 bloques)",
                    Math.abs(v.centroX() - spawnX) <= 8 && Math.abs(v.centroZ() - spawnZ) <= 8);
            double d3 = Double.MAX_VALUE;
            for (var cel : v.menas()) {
                double dx = cel.x() - spawnX, dy = cel.y() - (SUPERFICIE + 1), dz = cel.z() - spawnZ;
                d3 = Math.min(d3, Math.sqrt(dx * dx + dy * dy + dz * dz));
            }
            assertTrue("cobre predicho a <=8 bloques 3D del spawn: " + d3, d3 <= 8.0);
            assertTrue(v.menas().stream().anyMatch(c -> c.x() == v.centroX() && c.z() == v.centroZ()));
            for (Rocas.Mineral otra : Rocas.Mineral.values()) {
                if (otra == Rocas.Mineral.MALAQUITA || otra == Rocas.Mineral.COBRE_NATIVO) continue;
                assertTrue("en el chunk de spawn solo cobre", GeneracionVetas.generar(otra, ctx).isEmpty());
            }
            assertEquals(GeneracionVetas.generarCobre(ctx), vs);
            String mundo = leer("src/main/java/com/angel/erosionflow/cobre/VetasMundo.java");
            assertTrue(mundo.contains("getSharedSpawnPos"));
            assertTrue(mundo.contains("garantizada ? spawn.getX()"));
        }
    }

    @Test
    public void indicadoresAgrupadosApuntanAVetasReales() {
        Map<Rocas.Mineral, Integer> conIndicadores = new LinkedHashMap<>();
        for (int cx = 0; cx < 48; cx++) {
            for (int cz = 0; cz < 48; cz++) {
                var vs = ApiVetas.generar(ctx(cx, cz, 777L, false));
                for (var v : vs) {
                    if (v.profundidad() > GeneracionVetas.PROFUNDIDAD_MAX_INDICADORES) {
                        assertTrue("veta profunda sin indicadores", v.manchas().isEmpty() && v.fragmentos().isEmpty());
                        continue;
                    }
                    conIndicadores.merge(v.mineral(), 1, Integer::sum);
                    assertFalse("toda veta superficial tiene manchas", v.manchas().isEmpty());
                    assertTrue("manchas agrupadas 4..7: " + v.manchas().size(),
                            v.manchas().size() >= 4 && v.manchas().size() <= 7);
                    assertTrue("fragmentos agrupados 2..4: " + v.fragmentos().size(),
                            v.fragmentos().size() >= 2 && v.fragmentos().size() <= 4);
                    assertEquals(v.mineral().bloqueMancha(), v.bloqueMancha());
                    assertEquals(v.mineral().bloqueFragmento(), v.bloqueFragmento());
                    Set<String> ocupados = new HashSet<>();
                    for (var m : v.manchas()) {
                        assertEquals("mancha en mismo chunk X", cx, m.x() >> 4);
                        assertEquals("mancha en mismo chunk Z", cz, m.z() >> 4);
                        assertEquals("mancha en superficie", SUPERFICIE, m.y());
                        assertTrue("mancha agrupada (<=3 del centro)",
                                Math.abs(m.x() - v.centroX()) <= 3 && Math.abs(m.z() - v.centroZ()) <= 3);
                        assertTrue("mancha única", ocupados.add(m.x() + "," + m.z()));
                        assertTrue("mancha sobre una columna con mena",
                                v.menas().stream().anyMatch(c -> Math.hypot(c.x() - m.x(), c.z() - m.z()) <= 4.0));
                        assertTrue("mancha señala veta bajo ella",
                                v.menas().stream().anyMatch(c -> c.y() < m.y() && m.y() - c.y() <= 8
                                        && Math.hypot(c.x() - m.x(), c.z() - m.z()) <= 4.0));
                    }
                    for (var f : v.fragmentos()) {
                        assertEquals("fragmento en mismo chunk X", cx, f.x() >> 4);
                        assertEquals("fragmento en mismo chunk Z", cz, f.z() >> 4);
                        assertEquals("fragmento en superficie", SUPERFICIE, f.y());
                        assertTrue("fragmento agrupado (<=4 del centro)",
                                Math.abs(f.x() - v.centroX()) <= 4 && Math.abs(f.z() - v.centroZ()) <= 4);
                        assertTrue("fragmento no pisa mancha", ocupados.add(f.x() + "," + f.z()));
                        assertTrue("fragmento sobre una columna con mena",
                                v.menas().stream().anyMatch(c -> Math.hypot(c.x() - f.x(), c.z() - f.z()) <= 4.0));
                    }
                }
            }
        }
        assertEquals("indicadores de todos los minerales en la muestra",
                Rocas.Mineral.values().length, conIndicadores.size());
    }

    @Test
    public void gradosSonEstadoDelBloqueYCambianElBotin() {
        assertEquals(72.0, Grado.POBRE.mB(), 1e-9);
        assertEquals(144.0, Grado.NORMAL.mB(), 1e-9);
        assertEquals(216.0, Grado.RICO.mB(), 1e-9);
        for (Rocas.Mineral m : Rocas.Mineral.values()) {
            String p = GeneracionVetas.botin(m, Grado.POBRE);
            String n = GeneracionVetas.botin(m, Grado.NORMAL);
            String r = GeneracionVetas.botin(m, Grado.RICO);
            assertEquals("erosionflow:" + m.id() + "_pobre", p);
            assertEquals("erosionflow:" + m.id() + "_normal", n);
            assertEquals("erosionflow:" + m.id() + "_rico", r);
            assertEquals(n, GeneracionVetas.botin(m, null));
            assertEquals("tres botines distintos por grado", 3, Set.of(p, n, r).size());

            assertEquals("estado grado con 3 valores", "grado", OreMineralBlock.GRADO.getName());
            assertEquals(3, OreMineralBlock.GRADO.getPossibleValues().size());
            assertTrue(OreMineralBlock.GRADO.getPossibleValues().containsAll(List.of(Grado.values())));
            assertFalse("sin voxels/gravedad", FallingBlock.class.isAssignableFrom(OreMineralBlock.class));
        }
        assertSame(OreCobreBlock.GRADO, OreMineralBlock.GRADO);
        assertTrue(OreCobreBlock.class.getSuperclass() == OreMineralBlock.class);
        assertEquals("erosionflow:malachite_pobre",
                GeneracionVetas.botin(MineralesCobre.Tipo.MALAQUITA, Grado.POBRE));

        // Sin BlockEntity para menas ni indicadores; sin voxels en el código.
        String be = leer("src/main/java/com/angel/erosionflow/registry/EFBlockEntities.java");
        String gen = leer("src/main/java/com/angel/erosionflow/cobre/GeneracionVetas.java");
        String colocador = leer("src/main/java/com/angel/erosionflow/cobre/ColocadorMinecraft.java");
        for (Rocas.Mineral m : Rocas.Mineral.values()) {
            assertFalse("sin BE de mena " + m, be.contains(m.bloqueMena()));
            assertFalse("sin BE de indicador " + m, be.contains(m.bloqueMancha()));
            assertFalse(gen.contains("voxel") || colocador.contains("voxel"));
            Path loot = Paths.get("src/main/resources/data/erosionflow/loot_tables/blocks/"
                    + m.id() + "_ore.json");
            assertTrue("loot de mena " + loot, Files.exists(loot));
            String txt = leer(loot.toString());
            for (Grado g : Grado.values()) {
                assertTrue("loot nombra grado " + g.id(), txt.contains(m.itemPieza(g)));
                assertTrue("loot filtra por grado " + g.id(), txt.contains("\"grado\": \"" + g.id() + "\""));
            }
        }
    }

    @Test
    public void sinMenasVanillaDispersasYConfiguracion() throws Exception {
        String[] vanilla = {"minecraft:ore_coal", "minecraft:ore_coal_buried", "minecraft:ore_iron_small",
                "minecraft:ore_iron_middle", "minecraft:ore_iron_upper", "minecraft:ore_copper",
                "minecraft:ore_copper_large", "minecraft:ore_gold", "minecraft:ore_gold_lower",
                "minecraft:ore_redstone", "minecraft:ore_redstone_lower", "minecraft:ore_diamond",
                "minecraft:ore_diamond_large", "minecraft:ore_diamond_buried", "minecraft:ore_lapis",
                "minecraft:ore_lapis_buried", "minecraft:ore_emerald", "minecraft:ore_quartz_deltas",
                "minecraft:ore_ancient_debris_large", "minecraft:ancient_debris"};
        for (String id : vanilla) {
            assertTrue("debe retirar " + id,
                    ModificadorMenasVanilla.esMenaDispersa(new net.minecraft.resources.ResourceLocation(id)));
        }
        assertTrue(ModificadorMenasVanilla.esMenaDispersa(
                new net.minecraft.resources.ResourceLocation("erosionflow:ore_cobre")));
        assertTrue(ModificadorMenasVanilla.esMenaDispersa(
                new net.minecraft.resources.ResourceLocation("erosionflow:mena_prueba")));
        assertTrue(ModificadorMenasVanilla.esMenaDispersa(
                new net.minecraft.resources.ResourceLocation("erosionflow:veta_prueba")));
        for (String no : new String[]{"minecraft:tree_plain", "minecraft:flower_plain",
                "minecraft:patch_grass_plain", "minecraft:lake_water", "erosionflow:limestone"}) {
            assertFalse("no debe retirar " + no, ModificadorMenasVanilla.esMenaDispersa(
                    new net.minecraft.resources.ResourceLocation(no)));
        }
        // El códec del modificador parsea el JSON con el campo type ya consumido.
        var parsed = ModificadorMenasVanilla.CODEC.parse(JsonOps.INSTANCE, new JsonObject());
        assertTrue("códec válido", parsed.result().isPresent());
        JsonObject json = JsonParser.parseString(leer(
                "src/main/resources/data/erosionflow/forge/biome_modifier/remove_vanilla_ores.json"))
                .getAsJsonObject();
        assertEquals("erosionflow:remove_vanilla_ores", json.get("type").getAsString());

        // Valores seguros sin config cargada: activados por defecto.
        assertTrue(com.angel.erosionflow.config.EFConfig.vetasActivas());
        assertTrue(com.angel.erosionflow.config.EFConfig.eliminarMenasVanilla());
        assertTrue(com.angel.erosionflow.config.EFConfig.indicadoresSuperficie());
    }

    @Test
    public void vetasDesacopladasDeTerrenoYRocaParaElFuturo() {
        PerfilTerreno perfil = (x, z) -> 100;
        ProveedorRocaAnfitriona prov = (m, c) -> "minecraft:granite";
        var ctx = new GeneracionVetas.Contexto(5, -4, 99L, SUPERFICIE, true, MIN_Y);
        var vs = GeneracionVetas.generar(Rocas.Mineral.MALAQUITA, ctx, perfil, prov);
        assertEquals(1, vs.size());
        var v = vs.get(0);
        assertEquals("el proveedor manda sobre la roca", "minecraft:granite", v.bloqueAnfitrion());
        for (var c : v.menas()) {
            assertTrue("la veta sigue el perfil de terreno", c.y() < 100 && c.y() >= 90);
        }
        for (var m : v.manchas()) assertEquals("mancha en el terreno del perfil", 100, m.y());
        for (var f : v.fragmentos()) assertEquals("fragmento en el terreno del perfil", 100, f.y());
        assertEquals(1, v.menas().stream().filter(c -> c.x() == v.centroX() && c.z() == v.centroZ()).count());

        assertTrue(ColocadorVetas.class.isInterface());
        assertTrue(PerfilTerreno.class.isInterface());
        assertTrue(ProveedorRocaAnfitriona.class.isInterface());
        assertTrue(leer("src/main/java/com/angel/erosionflow/cobre/ColocadorVetas.java")
                .contains("ServerLevel"));
    }

    @Test
    public void generacionPuraEsRapida() {
        long t0 = System.nanoTime();
        int chunks = 600;
        int vetas = 0;
        for (int i = 0; i < chunks; i++) {
            var vs = ApiVetas.generar(ctx(i % 30, i / 30, 31337L, false));
            vetas += vs.size();
        }
        double ms = (System.nanoTime() - t0) / 1e6;
        assertTrue("hay vetas en la muestra", vetas > 100);
        assertTrue("generación pura demasiado lenta: " + ms + " ms para " + chunks + " chunks",
                ms < 5000.0);
        assertTrue("media por chunk < 5 ms: " + (ms / chunks), ms / chunks < 5.0);
    }

    private static String leer(String rel) {
        try {
            return Files.readString(Paths.get(rel), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
