package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;

/**
 * H3-F17: regla pura de mezcla de dos metales distintos en celdas de metal
 * fundido. Solo se mezclan si existe receta de aleación (H1-F3), ambos siguen
 * líquidos y la cantidad resultante cabe en una celda (0..81 pepitas). Si no,
 * se separan sin tocarse.
 */
public final class MezclaMetal {
    private MezclaMetal() {}

    public record Resultado(boolean mezcla, String material, int pepitas, double tempC) {
        public static final Resultado NO = new Resultado(false, "", 0, 0);
    }

    public static Resultado evaluar(String matA, int pepA, double tempA,
                                    String matB, int pepB, double tempB) {
        if (matA == null || matB == null || matA.isEmpty() || matB.isEmpty()) return Resultado.NO;
        if (matA.equals(matB)) return Resultado.NO;
        if (pepA <= 0 || pepB <= 0) return Resultado.NO;
        int total = pepA + pepB;
        if (total > MetalPepitas.PEPITAS_BLOQUE) return Resultado.NO;
        Material a = Materiales.tablaActiva().porId(matA).orElse(null);
        Material b = Materiales.tablaActiva().porId(matB).orElse(null);
        if (a == null || b == null) return Resultado.NO;
        if (!(tempA >= a.fusionC()) || !(tempB >= b.fusionC())) return Resultado.NO;
        // Sólo proporciones exactas de lingotes completos (múltiplos de 9 pepitas).
        if (pepA % MetalPepitas.PEPITAS_LINGOTE != 0 || pepB % MetalPepitas.PEPITAS_LINGOTE != 0) {
            return Resultado.NO;
        }
        CrisolLogica.Mezcla m = CrisolLogica.agregarMetal(matA, MetalPepitas.mb(pepA),
                matB, MetalPepitas.mb(pepB));
        if (!m.aceptada()) return Resultado.NO;
        int totalRes = MetalPepitas.redondearPepitas(m.mB());
        if (totalRes <= 0 || totalRes > MetalPepitas.PEPITAS_BLOQUE) return Resultado.NO;
        double tempNueva = (pepA * tempA + pepB * tempB) / (double) total;
        return new Resultado(true, m.material(), totalRes, tempNueva);
    }
}
