package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import org.junit.Test;

import static org.junit.Assert.*;

/** H3-F7: solidificación del fluido e ignición de inflamables. */
public class MetalFundidoTest extends BootstrapTest {

    private static Material mat(String id) { return Materiales.porId(id).orElseThrow(); }

    @Test
    public void fluidoSeEnfriaYSolidificaBajoSuPuntoDeSolidificacion() {
        Material cobre = mat("copper");
        MetalFundido.Parametros p = MetalFundido.Parametros.POR_DEFECTO;
        double t0 = MetalFundido.temperaturaInicial(cobre, p);
        assertEquals(cobre.fusionMaxC() + 150.0, t0, 1e-9);
        assertFalse(MetalFundido.solidificado(t0, cobre));
        assertFalse(MetalFundido.solidificado(cobre.fusionC() + 0.1, cobre));
        assertFalse("solidifica al bajar del punto", MetalFundido.solidificado(cobre.fusionC(), cobre));
        assertTrue(MetalFundido.solidificado(cobre.fusionC() - 0.1, cobre));
        // con τ=600 ticks tarda unos segundos (pocos cientos de ticks)
        double ticks = MetalFundido.tiempoSolidificacionTicks(cobre, 1.0, p);
        assertTrue("solidifica en 1-10 s: " + ticks, ticks >= 20 && ticks <= 300);
        double tras = MetalFundido.enfriar(t0, cobre, (int) Math.ceil(ticks) + 5, 1.0, p);
        assertTrue(MetalFundido.solidificado(tras, cobre));
        // multiplicador global 2 acelera (mitad de ticks)
        double ticks2 = MetalFundido.tiempoSolidificacionTicks(cobre, 2.0, p);
        assertEquals(ticks / 2.0, ticks2, 1.0);
        // bloque sólido correcto
        assertEquals("minecraft:copper_block", MetalFundido.idBloqueAlSolidificar("copper"));
        assertEquals("erosionflow:bronze_block", MetalFundido.idBloqueAlSolidificar("bronze"));
        // parámetros inválidos saneados
        MetalFundido.Parametros seg = new MetalFundido.Parametros(-5, Double.NaN).seguros();
        assertTrue(seg.recargaC() > 0 && seg.tauTicks() > 0);
    }

    @Test
    public void bloquesInflamablesSeReconocenParaEncenderse() {
        assertTrue(FuegoMetal.esInflamable(
                net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState()));
        assertTrue(FuegoMetal.esInflamable(
                net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState()));
        assertTrue(FuegoMetal.esInflamable(
                net.minecraft.world.level.block.Blocks.WHITE_WOOL.defaultBlockState()));
        assertFalse(FuegoMetal.esInflamable(
                net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()));
        assertFalse(FuegoMetal.esInflamable(
                net.minecraft.world.level.block.Blocks.WATER.defaultBlockState()));
        assertFalse(FuegoMetal.esInflamable(
                net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState()));
    }
}
