package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.Material;

/** Daño al sostener un ítem caliente en la mano y protección con tenazas/guantes (H3-F8). */
public final class ProteccionCalor {
    private ProteccionCalor() {}

    public static boolean protegido(boolean tenazas, boolean guantes) {
        return tenazas || guantes;
    }

    /** Daño por segundo (puntos de vida) al sostener el ítem. */
    public static double danioManoPorSegundo(double tempC, Material material,
                                             boolean tenazas, boolean guantes, boolean creativo) {
        if (creativo || protegido(tenazas, guantes)) return 0.0;
        if (!(tempC > ModeloTemperatura.SEGURO_C)) return 0.0;
        EstadoTermico e = ModeloTemperatura.estado(tempC, material);
        return switch (e) {
            case FRIO -> 0.0;
            case TIBIO -> 1.0;
            case CALIENTE -> 2.0;
            case AL_ROJO -> 3.0;
            case FUNDIDO -> 4.0;
        };
    }

    public static double danioManoPorSegundo(double tempC) {
        return danioManoPorSegundo(tempC, null, false, false, false);
    }
}
