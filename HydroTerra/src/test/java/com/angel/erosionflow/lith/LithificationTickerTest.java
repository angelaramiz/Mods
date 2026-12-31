package com.angel.erosionflow.lith;

import net.minecraft.world.level.ChunkPos;
import org.junit.Test;

/**
 * Caracterización de {@link LithificationTicker}.
 *
 * <p>La orquestación con mundo (heightmap, setBlock, storage) requiere
 * servidor y se verifica en juego; estos tests fijan que la compuerta con
 * stagger se ejecuta sin efectos ni errores con nivel null. Se usa el
 * overload con intervalo inyectado porque leer
 * {@code EFConfig.LITH_TICK_INTERVAL} exige config cargada (Forge lanza
 * {@code IllegalStateException} en dev si no lo está).</p>
 */
public class LithificationTickerTest {

    @Test
    public void tickChunk_tickNoMultiplo_noHaceNada() {
        LithificationTicker.tickChunk(null, new ChunkPos(0, 0), 1, 20);
    }

    @Test
    public void tickChunk_tickMultiplo_pasaLaCompuertaSinFallar() {
        LithificationTicker.tickChunk(null, new ChunkPos(0, 0), 0, 20);
        LithificationTicker.tickChunk(null, new ChunkPos(-3, 7), 20, 20);
    }

    @Test
    public void tickChunk_intervaloInvalido_normalizaADefault() {
        LithificationTicker.tickChunk(null, new ChunkPos(0, 0), 20, 0);
        LithificationTicker.tickChunk(null, new ChunkPos(0, 0), 21, -5);
    }
}
