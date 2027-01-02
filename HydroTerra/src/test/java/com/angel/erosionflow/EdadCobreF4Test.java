package com.angel.erosionflow;

import com.angel.erosionflow.cobre.ApiVetas;
import com.angel.erosionflow.cobre.FracturaFuego;
import com.angel.erosionflow.cobre.GeneracionVetas;
import com.angel.erosionflow.cobre.Grado;
import com.angel.erosionflow.cobre.MineralesCobre;
import com.angel.erosionflow.cobre.Rocas;
import com.angel.erosionflow.materiales.FormaMaterial;
import com.angel.erosionflow.materiales.Materiales;
import net.minecraft.world.level.block.FallingBlock;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.*;

/** H18-F4: vetas de cobre, roca anfitriona, grados, manchas, cuaderno y fractura mínima. */
public class EdadCobreF4Test extends BootstrapTest {

    private static GeneracionVetas.Contexto ctx(int cx, int cz, long seed, boolean garant) {
        return new GeneracionVetas.Contexto(cx, cz, seed, -61, garant, -64);
    }

    @Test
    public void vetasDeterministasFinitasYPocoProfundas() {
        assertEquals("solo chunks nuevos", true, GeneracionVetas.debeGenerar(true));
        assertFalse("nunca en chunks ya generados", GeneracionVetas.debeGenerar(false));
        var a = GeneracionVetas.generarCobre(ctx(3, -2, 12345L, true));
        var b = GeneracionVetas.generarCobre(ctx(3, -2, 12345L, true));
        assertEquals(a, b);
        assertEquals("una veta como máximo por chunk", 1, a.size());
        GeneracionVetas.Veta v = a.get(0);
        assertTrue("veta finita y no vacía: " + v.menas().size(),
                v.menas().size() >= 4 && v.menas().size() <= 15);
        assertFalse("debe tener roca anfitriona alrededor", v.anfitrion().isEmpty());
        assertTrue("la roca anfitriona debe rodear la veta",
                v.anfitrion().size() >= v.menas().size());
        int cx = 3, cz = -2;
        for (GeneracionVetas.Celda c : v.menas()) {
            assertEquals("dentro del chunk X", cx, c.x() >> 4);
            assertEquals("dentro del chunk Z", cz, c.z() >> 4);
            assertTrue("poco profunda", c.y() <= -62 && c.y() >= -72);
            assertNotNull(c.grado());
            assertTrue("grado visible coherente", c.grado() == Grado.POBRE
                    || c.grado() == Grado.NORMAL || c.grado() == Grado.RICO);
        }
        Set<Grado> grados = EnumSet.noneOf(Grado.class);
        for (GeneracionVetas.Celda c : v.menas()) grados.add(c.grado());
        assertTrue("una veta tiene ricos y normales", grados.contains(Grado.RICO)
                && grados.contains(Grado.NORMAL));
        for (GeneracionVetas.Celda c : v.anfitrion()) {
            assertEquals(cx, c.x() >> 4);
            assertEquals(cz, c.z() >> 4);
            assertTrue("anfitrión bajo la superficie", c.y() < -61);
        }
        // H1-F6 ronda 1: densidad jugable; el cobre base está en todos los chunks (2-3 vetas).
        int conVeta = 0;
        for (int i = 0; i < 200; i++) {
            if (!GeneracionVetas.generarCobre(ctx(i, 5, 999L, false)).isEmpty()) conVeta++;
        }
        assertTrue("cobre presente en todos los chunks (ronda 1): " + conVeta, conVeta == 200);
        // distintas chunk/seed dan vetas distintas
        assertNotEquals(a, GeneracionVetas.generarCobre(ctx(4, -2, 12345L, true)));
    }

    @Test
    public void rocaAnfitrionaCorrectaYCoherenteConElCuaderno() {
        boolean vioMalaquita = false, vioNativo = false;
        for (int i = 0; i < 40; i++) {
            var vs = GeneracionVetas.generarCobre(ctx(i, 0, 777L + i, true));
            assertFalse(vs.isEmpty());
            for (var v : vs) {
                if (v.tipo() == MineralesCobre.Tipo.MALAQUITA) {
                    vioMalaquita = true;
                    assertEquals("erosionflow:limestone", v.bloqueAnfitrion());
                    assertEquals("erosionflow:malachite_ore", v.bloqueMena());
                    assertTrue(Rocas.mineralesEn("erosionflow:limestone").contains(Rocas.Mineral.MALAQUITA));
                } else {
                    vioNativo = true;
                    assertEquals("minecraft:basalt", v.bloqueAnfitrion());
                    assertEquals("erosionflow:native_copper_ore", v.bloqueMena());
                    assertTrue(Rocas.mineralesEn("minecraft:basalt").contains(Rocas.Mineral.COBRE_NATIVO));
                }
                assertEquals(Rocas.anfitrion(v.tipo() == MineralesCobre.Tipo.MALAQUITA
                        ? Rocas.Mineral.MALAQUITA : Rocas.Mineral.COBRE_NATIVO).orElseThrow(),
                        v.bloqueAnfitrion());
            }
        }
        assertTrue("deben generarse ambos tipos de veta de cobre", vioMalaquita && vioNativo);
        // casiterita en granito: H1-F6 ya la genera (misma API que el cobre)
        assertTrue(Rocas.mineralesEn("minecraft:granite").contains(Rocas.Mineral.CASITERITA));
        assertEquals("minecraft:granite", Rocas.anfitrion(Rocas.Mineral.CASITERITA).orElseThrow());
        // API: cobre + los ocho minerales no-cobre de H1-F6
        assertTrue(ApiVetas.mineralesRegistrados().contains("cobre"));
        assertTrue(ApiVetas.mineralesRegistrados().contains("casiterita"));
        assertFalse(ApiVetas.mineralesRegistrados().contains("estaño"));
        assertEquals(9, ApiVetas.totalProveedores());
        assertEquals(GeneracionVetas.generarCobre(ctx(1, 1, 42L, true)),
                ApiVetas.generar(ctx(1, 1, 42L, true)));
    }

    @Test
    public void manchasSuperficialesAgrupadasSobreLaVeta() {
        for (int i = 0; i < 15; i++) {
            var vs = GeneracionVetas.generarCobre(ctx(i, 2, 100L + i, true));
            var v = vs.get(0);
            assertFalse("toda veta tiene manchas", v.manchas().isEmpty());
            assertTrue("manchas agrupadas (4–7): " + v.manchas().size(),
                    v.manchas().size() >= 4 && v.manchas().size() <= 7);
            for (var m : v.manchas()) {
                assertEquals("en el chunk de la veta", i, m.x() >> 4);
                assertEquals(2, m.z() >> 4);
                assertEquals("en la superficie", -61, m.y());
                assertTrue("cerca de la veta", Math.abs(m.x() - v.centroX()) <= 3
                        && Math.abs(m.z() - v.centroZ()) <= 3);
                assertTrue(Rocas.reemplazableEnSuperficie("minecraft:grass_block"));
            }
            // sin veta no hay manchas
            for (int k = 0; k < 30; k++) {
                var sin = GeneracionVetas.generarCobre(ctx(100 + k, 100, 55L, false));
                if (sin.isEmpty()) continue;
                assertFalse(sin.get(0).manchas().isEmpty());
            }
        }
    }

    @Test
    public void gradosDeterminanLaCantidadObtenida() {
        assertEquals("erosionflow:malachite_pobre",
                GeneracionVetas.botin(MineralesCobre.Tipo.MALAQUITA, Grado.POBRE));
        assertEquals("erosionflow:native_copper_rico",
                GeneracionVetas.botin(MineralesCobre.Tipo.NATIVO, Grado.RICO));
        assertEquals("erosionflow:malachite_normal",
                GeneracionVetas.botin(MineralesCobre.Tipo.MALAQUITA, null));
        assertTrue(Grado.POBRE.mB() < Grado.NORMAL.mB());
        assertTrue(Grado.NORMAL.mB() < Grado.RICO.mB());
        assertEquals(72.0, Grado.POBRE.mB(), 1e-9);
        assertEquals(144.0, Grado.NORMAL.mB(), 1e-9);
        assertEquals(216.0, Grado.RICO.mB(), 1e-9);
        // los tres grados son estados del bloque con nombre propio
        assertEquals(3, Grado.values().length);
        assertEquals("pobre", Grado.POBRE.getSerializedName());
        assertEquals("normal", Grado.NORMAL.getSerializedName());
        assertEquals("rico", Grado.RICO.getSerializedName());
    }

    @Test
    public void cuadernoConoceRocasYDesconocidasYLaPiedraComunNoDaMetal() {
        assertTrue(Rocas.conocida("erosionflow:limestone"));
        assertEquals(List.of(Rocas.Mineral.MALAQUITA), Rocas.mineralesEn("erosionflow:limestone"));
        assertTrue(Rocas.conocida("minecraft:basalt"));
        assertEquals(List.of(Rocas.Mineral.COBRE_NATIVO), Rocas.mineralesEn("minecraft:basalt"));
        assertTrue(Rocas.conocida("minecraft:granite"));
        assertEquals(List.of(Rocas.Mineral.CASITERITA), Rocas.mineralesEn("minecraft:granite"));
        assertTrue(Rocas.conocida("minecraft:stone"));
        assertTrue("la piedra común es estéril", Rocas.mineralesEn("minecraft:stone").isEmpty());
        assertFalse("obsidiana desconocida para el cuaderno", Rocas.conocida("minecraft:obsidian"));
        assertTrue(Rocas.definicion("minecraft:obsidian").isEmpty());
        // ninguna roca común da metal
        assertEquals(FormaMaterial.NO_METAL,
                Materiales.asociacionDe("minecraft:stone").orElseThrow().forma());
        assertNull("el polvo de piedra no es mineral de cobre",
                MineralesCobre.parsear("erosionflow:stone_dust"));
        // los minerales de cada roca documentada tienen su roca anfitriona coherente
        for (var def : Rocas.todas().values()) {
            for (var m : def.minerales()) {
                String host = Rocas.anfitrion(m).orElseThrow();
                assertTrue("coherencia anfitrión/mineral para " + m,
                        Rocas.mineralesEn(host).contains(m));
            }
        }
    }

    @Test
    public void fracturaPorFuegoSoloEnRocaComunYMenaDeCobreOEstanoExpuesta() {
        assertTrue(FracturaFuego.puedeFracturar("minecraft:stone", true));
        assertTrue(FracturaFuego.puedeFracturar("minecraft:cobblestone", true));
        assertTrue(FracturaFuego.puedeFracturar("erosionflow:limestone", true));
        assertTrue(FracturaFuego.puedeFracturar("minecraft:basalt", true));
        assertTrue(FracturaFuego.puedeFracturar("erosionflow:malachite_ore", true));
        assertTrue(FracturaFuego.puedeFracturar("erosionflow:native_copper_ore", true));
        assertTrue(FracturaFuego.puedeFracturar("minecraft:copper_ore", true));
        assertTrue(FracturaFuego.puedeFracturar("erosionflow:tin_ore", true));
        assertTrue(FracturaFuego.puedeFracturar("erosionflow:cassiterite_ore", true));
        // mena no expuesta: no
        assertFalse(FracturaFuego.puedeFracturar("erosionflow:malachite_ore", false));
        assertFalse(FracturaFuego.puedeFracturar("minecraft:stone", false));
        // otras menas, tierra, arena, madera o construcción: no
        assertFalse(FracturaFuego.puedeFracturar("minecraft:iron_ore", true));
        assertFalse(FracturaFuego.puedeFracturar("minecraft:gold_ore", true));
        assertFalse(FracturaFuego.puedeFracturar("minecraft:dirt", true));
        assertFalse(FracturaFuego.puedeFracturar("minecraft:sand", true));
        assertFalse(FracturaFuego.puedeFracturar("minecraft:oak_planks", true));
        assertFalse(FracturaFuego.puedeFracturar(null, true));
        assertEquals("erosionflow:fractured_rock", FracturaFuego.BLOQUE_FRACTURADO);
    }

    @Test
    public void bloquesNormalesSinDerrumbesNiDatosPorBloque() throws Exception {
        for (Class<?> cls : new Class[]{com.angel.erosionflow.blocks.OreCobreBlock.class}) {
            assertFalse("sin bloques que caen (H18-F4)", FallingBlock.class.isAssignableFrom(cls));
        }
        Path root = Paths.get("src", "main", "java", "com", "angel", "erosionflow");
        for (String rel : new String[]{"cobre/GeneracionVetas.java", "cobre/VetasMundo.java",
                "cobre/FracturaFuego.java", "blocks/OreCobreBlock.java"}) {
            String src = Files.readString(root.resolve(rel), StandardCharsets.UTF_8);
            assertFalse(rel + " no debe usar FallingBlock", src.contains("FallingBlock"));
        }
        String be = Files.readString(root.resolve("registry/EFBlockEntities.java"), StandardCharsets.UTF_8);
        for (String id : new String[]{"malachite_ore", "native_copper_ore", "limestone",
                "malachite_stain", "fractured_rock"}) {
            assertFalse("sin BlockEntity para " + id, be.contains(id));
        }
        // todas las celdas generadas son bloques normales de los permitidos
        Set<String> permitidos = new HashSet<>(Set.of("erosionflow:limestone", "minecraft:basalt",
                "erosionflow:malachite_ore", "erosionflow:native_copper_ore",
                "erosionflow:malachite_stain"));
        for (int i = 0; i < 20; i++) {
            for (var v : GeneracionVetas.generarCobre(ctx(i, 3, 9L + i, true))) {
                assertTrue(permitidos.contains(v.bloqueAnfitrion()));
                assertTrue(permitidos.contains(v.bloqueMena()));
            }
        }
    }
}
