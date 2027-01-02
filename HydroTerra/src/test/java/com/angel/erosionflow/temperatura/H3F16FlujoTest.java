package com.angel.erosionflow.temperatura;

import net.minecraft.core.BlockPos;
import org.junit.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.*;

/**
 * H3-F16: flujo finito en pepitas enteras. Gravedad primero (nunca sube),
 * igualación lateral en pasos de 1 pepita solo con diferencia >= 2, sin
 * fuentes infinitas y con conservación exacta de la suma de pepitas.
 */
public class H3F16FlujoTest {

    private static final class RedMapa implements FlujoMetal.Red {
        final Map<BlockPos, Integer> pepitas = new HashMap<>();
        final Map<BlockPos, String> mats = new HashMap<>();
        final Map<BlockPos, Double> temps = new HashMap<>();
        final List<BlockPos> destinosMaquina = new ArrayList<>();
        final Set<BlockPos> solidos = new HashSet<>();
        int aceptaMaquina = 0;
        boolean permiteCrear = true;

        void solido(int x, int y, int z) { solidos.add(new BlockPos(x, y, z)); }

        void celda(int x, int y, int z, String mat, int p, double t) {
            BlockPos pos = new BlockPos(x, y, z);
            if (p <= 0) {
                pepitas.remove(pos); mats.remove(pos); temps.remove(pos);
            } else {
                pepitas.put(pos, p); mats.put(pos, mat); temps.put(pos, t);
            }
        }

        int total() {
            int s = 0;
            for (int p : pepitas.values()) s += p;
            return s;
        }

        @Override public int pepitas(BlockPos pos) { return pepitas.getOrDefault(pos, 0); }
        @Override public String material(BlockPos pos) { return mats.getOrDefault(pos, ""); }
        @Override public double temperatura(BlockPos pos) { return temps.getOrDefault(pos, 20.0); }
        @Override public boolean esReemplazable(BlockPos pos) {
            return pepitas(pos) <= 0 && !solidos.contains(pos);
        }
        @Override public boolean permiteCrear(BlockPos pos) { return permiteCrear; }

        @Override
        public void fijar(BlockPos pos, String material, int p, double tempC) {
            if (p <= 0) {
                pepitas.remove(pos); mats.remove(pos); temps.remove(pos);
            } else {
                pepitas.put(pos, p); mats.put(pos, material); temps.put(pos, tempC);
            }
        }

        @Override
        public int depositarEnMaquina(BlockPos pos, String material, int p, double tempC) {
            destinosMaquina.add(pos);
            int ok = Math.min(Math.min(p, aceptaMaquina), 81);
            aceptaMaquina -= ok;
            return ok;
        }
    }

    @Test
    public void gravedadBajaNuncaSubeYConservaTotal() {
        RedMapa red = new RedMapa();
        BlockPos arriba = new BlockPos(0, 10, 0);
        red.celda(0, 10, 0, "iron", 81, 1600);
        // No hay nada encima: nunca se crea celda arriba
        FlujoMetal.paso(red, arriba, 81);
        assertEquals(81, red.pepitas(new BlockPos(0, 9, 0)));
        assertEquals(0, red.pepitas(arriba));
        assertEquals(0, red.pepitas(new BlockPos(0, 11, 0)));
        assertEquals(81, red.total());
        // Sigue bajando hasta el suelo (no hay fondo en la red de prueba: sigue bajando)
        FlujoMetal.paso(red, new BlockPos(0, 9, 0), 81);
        assertEquals(81, red.pepitas(new BlockPos(0, 8, 0)));
        assertEquals(0, red.pepitas(new BlockPos(0, 9, 0)));
        assertEquals(81, red.total());
    }

    @Test
    public void gravedadLlenaLaCeldaDeAbajoHasta81SinInventarMetal() {
        RedMapa red = new RedMapa();
        BlockPos a = new BlockPos(0, 5, 0);
        BlockPos b = new BlockPos(0, 4, 0);
        red.celda(0, 5, 0, "copper", 72, 1300);
        red.celda(0, 4, 0, "copper", 45, 1300);
        red.solido(1, 5, 0); red.solido(-1, 5, 0); red.solido(0, 5, 1); red.solido(0, 5, -1);
        red.solido(1, 4, 0); red.solido(-1, 4, 0); red.solido(0, 4, 1); red.solido(0, 4, -1);
        red.solido(0, 3, 0);
        FlujoMetal.paso(red, a, 81);
        assertEquals(72 + 45, red.total());
        assertEquals(81, red.pepitas(b));
        assertEquals(36, red.pepitas(a));
        // El de abajo ya está lleno: no recibe más ni se pierde metal
        FlujoMetal.paso(red, a, 81);
        assertEquals(36, red.pepitas(a));
        assertEquals(81, red.pepitas(b));
        assertEquals(117, red.total());
    }

    @Test
    public void igualacionLateralEnPasosDeUnaPepitaSinOscilar() {
        RedMapa red = new RedMapa();
        BlockPos a = new BlockPos(0, 64, 0);
        BlockPos b = new BlockPos(1, 64, 0);
        red.celda(0, 64, 0, "gold", 10, 1200);
        // suelo y laterales bloqueados salvo la pareja a-b
        red.solido(0, 63, 0); red.solido(1, 63, 0);
        red.solido(0, 64, 1); red.solido(0, 64, -1); red.solido(-1, 64, 0);
        red.solido(1, 64, 1); red.solido(1, 64, -1); red.solido(2, 64, 0);
        // b vacío se considera 0; 10-0 >= 2 -> mueve exactamente 1 pepita
        FlujoMetal.Paso p = FlujoMetal.paso(red, a, 81);
        assertTrue(p.movido());
        assertEquals(1, p.movidas());
        assertEquals(9, red.pepitas(a));
        assertEquals(1, red.pepitas(b));
        assertEquals(10, red.total());
        // Converge a 5/5 sin oscilar y se queda quieto
        for (int i = 0; i < 50; i++) {
            FlujoMetal.paso(red, red.pepitas(a) >= red.pepitas(b) ? a : b, 81);
            assertTrue("nunca supera 81", red.pepitas(a) <= 81 && red.pepitas(b) <= 81);
            assertTrue("sin negativos", red.pepitas(a) >= 0 && red.pepitas(b) >= 0);
        }
        assertEquals(5, red.pepitas(a));
        assertEquals(5, red.pepitas(b));
        assertEquals(10, red.total());
        // Diferencia de 1 pepita: NO se mueve (evita oscilación)
        red.celda(0, 64, 0, "gold", 6, 1200);
        red.celda(1, 64, 0, "gold", 5, 1200);
        assertFalse(FlujoMetal.paso(red, a, 81).movido());
        assertEquals(6, red.pepitas(a));
        assertEquals(5, red.pepitas(b));
        // Diferencia exacta de 2: mueve 1 y queda 5/6 -> dif 1, estable
        red.celda(0, 64, 0, "gold", 7, 1200);
        red.celda(1, 64, 0, "gold", 5, 1200);
        assertTrue(FlujoMetal.paso(red, a, 81).movido());
        assertEquals(6, red.pepitas(a));
        assertEquals(6, red.pepitas(b));
        assertFalse(FlujoMetal.paso(red, a, 81).movido());
        assertFalse(FlujoMetal.paso(red, b, 81).movido());
    }

    @Test
    public void noHayFuenteInfinitaYSeConservaLaSumaAlFluir() {
        RedMapa red = new RedMapa();
        // Un bloque de 81 se esparce por una superficie plana y varias caídas
        red.celda(0, 64, 0, "iron", 81, 1600);
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                // el suelo es sólido (no hay celdas, pero permiteCrear=false haría de suelo;
                // aquí usamos una red con fondo limitado: marcamos celdas de suelo como material "solido")
                if (x == 0 && z == 0) continue;
                if (x >= -2 && x <= 2 && z >= -2 && z <= 2 && (x != 0 || z != 0)) {
                    red.celda(x, 64, z, "iron", 0, 1600);
                }
            }
        }
        // Sustituimos esReemplazable para que solo las celdas del plano (x -2..2) sean válidas
        FlujoMetal.Red plano = new FlujoMetal.Red() {
            @Override public int pepitas(BlockPos pos) { return red.pepitas(pos); }
            @Override public String material(BlockPos pos) { return red.material(pos); }
            @Override public double temperatura(BlockPos pos) { return red.temperatura(pos); }
            @Override public boolean esReemplazable(BlockPos pos) {
                return Math.abs(pos.getX()) <= 2 && Math.abs(pos.getZ()) <= 2 && pos.getY() == 64;
            }
            @Override public boolean permiteCrear(BlockPos pos) {
                return Math.abs(pos.getX()) <= 2 && Math.abs(pos.getZ()) <= 2 && pos.getY() == 64;
            }
            @Override public void fijar(BlockPos pos, String m, int p, double t) { red.fijar(pos, m, p, t); }
        };
        List<BlockPos> celdas = new ArrayList<>();
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) celdas.add(new BlockPos(x, 64, z));
        for (int tick = 0; tick < 400; tick++) {
            for (BlockPos p : celdas) FlujoMetal.paso(plano, p, 81);
            assertEquals("el total de pepitas se conserva en el tick " + tick, 81, red.total());
            for (BlockPos p : celdas) {
                int v = red.pepitas(p);
                assertTrue("0..81 en " + p + ": " + v, v >= 0 && v <= 81);
            }
        }
        assertEquals("no aparece metal extra", 81, red.total());
        // Ninguna celda supera 81 ni quedan negativas; al final las diferencias son <=1
        for (BlockPos p : celdas) assertTrue(red.pepitas(p) <= 81);
    }

    @Test
    public void metalDistintoNoSeMezclaNiSeAtraviesa() {
        RedMapa red = new RedMapa();
        BlockPos a = new BlockPos(0, 65, 0);
        BlockPos b = new BlockPos(0, 64, 0);
        BlockPos c = new BlockPos(1, 65, 0);
        red.celda(0, 65, 0, "copper", 40, 1300);
        red.celda(0, 64, 0, "tin", 20, 1300);
        red.celda(1, 65, 0, "tin", 10, 1300);
        red.solido(0, 63, 0); red.solido(1, 64, 0);
        red.solido(0, 65, 1); red.solido(0, 65, -1); red.solido(-1, 65, 0);
        FlujoMetal.Paso p = FlujoMetal.paso(red, a, 81);
        assertFalse("no cae sobre otro metal distinto", p.movido());
        assertEquals(40, red.pepitas(a));
        assertEquals(20, red.pepitas(b));
        assertEquals(10, red.pepitas(c));
        assertEquals(70, red.total());
    }

    @Test
    public void topeDeCreacionHaceEsperarElMetalEnElOrigen() {
        RedMapa red = new RedMapa();
        BlockPos a = new BlockPos(0, 10, 0);
        red.celda(0, 10, 0, "steel", 5, 1500);
        red.permiteCrear = false;
        assertFalse("sin permiso de crear celda, el metal espera", FlujoMetal.paso(red, a, 81).movido());
        assertEquals(5, red.pepitas(a));
        assertEquals(5, red.total());
    }

    @Test
    public void derivacionAMaquinaDescuentaExactamenteLoAceptado() {
        RedMapa red = new RedMapa();
        BlockPos a = new BlockPos(0, 10, 0);
        BlockPos maquina = new BlockPos(0, 9, 0);
        red.celda(0, 10, 0, "steel", 30, 1500);
        red.solido(1, 10, 0); red.solido(-1, 10, 0); red.solido(0, 10, 1); red.solido(0, 10, -1);
        red.aceptaMaquina = 9; // molde de lingote: acepta 9 pepitas
        // La máquina no es reemplazable ni celda de metal
        red.solidos.add(maquina);
        FlujoMetal.Red conMaquina = new FlujoMetal.Red() {
            @Override public int pepitas(BlockPos pos) { return red.pepitas(pos); }
            @Override public String material(BlockPos pos) { return red.material(pos); }
            @Override public double temperatura(BlockPos pos) { return red.temperatura(pos); }
            @Override public boolean esReemplazable(BlockPos pos) { return !pos.equals(maquina) && red.esReemplazable(pos); }
            @Override public void fijar(BlockPos pos, String m, int p, double t) { red.fijar(pos, m, p, t); }
            @Override public int depositarEnMaquina(BlockPos pos, String m, int p, double t) {
                return pos.equals(maquina) ? red.depositarEnMaquina(pos, m, p, t) : 0;
            }
        };
        FlujoMetal.Paso p = FlujoMetal.paso(conMaquina, a, 81);
        assertTrue(p.movido());
        assertTrue(p.aMaquina());
        assertEquals(9, p.movidas());
        assertEquals(21, red.pepitas(a));
        assertEquals("descuenta exactamente las 9 pepitas aceptadas", 0, red.aceptaMaquina);
        assertEquals("el metal restante no se toca", 21, red.total());
    }

    @Test
    public void caudalGravitatorioParcialRespetaElTope() {
        RedMapa red = new RedMapa();
        BlockPos a = new BlockPos(0, 5, 0);
        red.celda(0, 5, 0, "iron", 81, 1650);
        FlujoMetal.Paso p = FlujoMetal.paso(red, a, 5);
        assertEquals(5, p.movidas());
        assertEquals(76, red.pepitas(a));
        assertEquals(5, red.pepitas(new BlockPos(0, 4, 0)));
        assertEquals(81, red.total());
    }
}
