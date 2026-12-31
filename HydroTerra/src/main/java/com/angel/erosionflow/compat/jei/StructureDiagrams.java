package com.angel.erosionflow.compat.jei;

import java.util.List;

/**
 * Esquemas de las estructuras por capas (v4: marco + hatches). Puro y
 * testeable. Leyenda: F marco, S soporte, H complemento (puerto fluido
 * o soporte), C controlador, M módulo, ^ embudo (boca), v salida.
 */
public final class StructureDiagrams {
    private StructureDiagrams() {}

    public static List<String> basic() {
        return List.of(
                "y2",
                "FSF",
                "SHS",
                "FSF",
                "y1",
                "FCF",
                "HMH",
                "FHF",
                "y0",
                "FSF",
                "SvS",
                "FSF");
    }

    public static List<String> mid() {
        return List.of(
                "y2",
                "FSHSF",
                "SSSSS",
                "HS^SH",
                "SSSSS",
                "FSHSF",
                "y1",
                "FSCHF",
                "SSSSS",
                "HSMSH",
                "SSSSS",
                "FSHSF",
                "y0",
                "FSHSF",
                "SSSSS",
                "HSvvH",
                "SSSSS",
                "FSHSF");
    }
}
