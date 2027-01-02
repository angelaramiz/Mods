package com.angel.erosionflow.oxidacion;

import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * H3-F20: puente entre el paso térmico y la oxidación. Se llama únicamente
 * para bloques/celdas calientas ya activas (dispersas), nunca recorre el
 * mundo ni crea entradas para bloques fríos o limpios.
 */
public final class OxidacionTermica {

    private OxidacionTermica() {}

    /** Pérdida máxima configurable (fracción 0..0.5), segura sin config cargada. */
    public static double perdidaMaxima() {
        try {
            return Oxidacion.fraccionSegura(EFConfig.perdidaMaximaOxidacion());
        } catch (RuntimeException | LinkageError sinConfig) {
            return Oxidacion.PERDIDA_MAXIMA_DEFECTO;
        }
    }

    /**
     * Avanza la oxidación de un bloque/celda activa durante {@code dtTicks}.
     * {@code expuesto} = hay aire en alguna cara; {@code bajoAgua} = sumergido
     * (no oxida). Devuelve la oxidación resultante o {@code -1} si el material
     * no tiene oxidación declarada.
     */
    public static double paso(ServerLevel sl, BlockPos pos, String materialId, double masaMb,
                              double tempC, long dtTicks, boolean expuesto, boolean bajoAgua) {
        if (sl == null || pos == null || dtTicks <= 0) return -1.0;
        Material mat = materialId == null || materialId.isEmpty() ? null
                : Materiales.tablaActiva().porId(materialId).orElse(null);
        if (mat == null || mat.oxidacion() == null || !mat.oxidacion().configurada()) return -1.0;
        OxidacionMundo mundo = OxidacionMundo.get(sl);
        double actual = mundo.oxidacion(pos);
        double dtSeg = dtTicks / 20.0;
        double nueva = Oxidacion.avanzar(actual, mat, tempC, dtSeg, expuesto, bajoAgua);
        if (nueva > actual + 1e-9) {
            mundo.actualizar(pos, nueva, masaMb, perdidaMaxima());
            return nueva;
        }
        return actual;
    }
}
