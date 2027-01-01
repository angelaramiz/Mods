package com.angel.erosionflow.atmos;

import com.angel.erosionflow.config.EFConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/**
 * API pública de emisiones (H6-F1) para procesos futuros (H4, humo de leña,
 * fractura por fuego de H7-F6) y para el motor de H6. Todo pasa por el
 * mismo almacenamiento por chunk y respeta {@code enableAtmosphere} y el
 * ajuste general {@code contaminationScale}.
 */
public final class ApiEmisiones {
    private ApiEmisiones() {}

    /** ¿Está activa la simulación atmosférica? */
    public static boolean activo() {
        try {
            return EFConfig.ENABLE_ATMOSPHERE.get() && escala() > 0.0;
        } catch (RuntimeException | LinkageError sinConfig) {
            return true;
        }
    }

    /** Multiplicador general de contaminación (0 = desactivada). */
    public static double escala() {
        try {
            double v = EFConfig.ESCALA_CONTAMINACION.get();
            return Double.isFinite(v) && v > 0 ? v : 0.0;
        } catch (RuntimeException | LinkageError sinConfig) {
            return 1.0;
        }
    }

    /**
     * Emite una cantidad de un gas en el chunk de {@code pos}. API estable
     * para otros sistemas: {@code emitir(nivel, posición, tipo, cantidad)}.
     */
    public static void emitir(ServerLevel nivel, BlockPos pos, AtmosGas tipo, int cantidad) {
        if (nivel == null || pos == null || tipo == null || cantidad <= 0) return;
        if (!activo()) return;
        int n = (int) Math.round(cantidad * escala());
        if (n <= 0) n = 1;
        AtmosphereStorage.get(nivel).add(new ChunkPos(pos), tipo, n);
    }

    /** Emite una mezcla calculada por {@link Emisiones}. */
    public static void emitirTasa(ServerLevel nivel, BlockPos pos, Emisiones.Tasa tasa) {
        if (nivel == null || pos == null || tasa == null || tasa.vacia()) return;
        emitirTasaEnChunk(nivel, new ChunkPos(pos), tasa);
    }

    /** Emite una mezcla en un chunk concreto (chimeneas que dispersan). */
    public static void emitirTasaEnChunk(ServerLevel nivel, ChunkPos chunk, Emisiones.Tasa tasa) {
        if (nivel == null || chunk == null || tasa == null || tasa.vacia()) return;
        if (!activo()) return;
        double escala = escala();
        AtmosphereStorage storage = AtmosphereStorage.get(nivel);
        for (AtmosGas gas : AtmosGas.values()) {
            int v = tasa.get(gas);
            if (v <= 0) continue;
            int n = (int) Math.round(v * escala);
            if (n <= 0) n = 1;
            storage.add(chunk, gas, n);
        }
    }

    /** Variante en arreglo (compatibilidad con el ticker y pruebas). */
    public static void emitirArreglo(ServerLevel nivel, BlockPos pos, int[] tasas) {
        if (nivel == null || pos == null || tasas == null) return;
        emitirTasa(nivel, pos, Emisiones.Tasa.deArreglo(tasas));
    }
}
