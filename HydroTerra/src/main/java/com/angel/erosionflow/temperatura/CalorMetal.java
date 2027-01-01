package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.AsociacionMaterial;
import com.angel.erosionflow.materiales.FormaMaterial;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;

/**
 * Reglas de H3-F5 para bloques de metal: estado visual, capa emisiva y daño
 * por contacto según temperatura. Sin datos permanentes en bloques fríos.
 */
public final class CalorMetal {

    private CalorMetal() {}

    /** Textura de capa emisiva (32x32) por estado; índice 0 = frío (sin capa). */
    public static final String[] CAPAS = {
            "",
            "erosionflow:textures/block/metal_overlay_tibio.png",
            "erosionflow:textures/block/metal_overlay_caliente.png",
            "erosionflow:textures/block/metal_overlay_al_rojo.png",
            "erosionflow:textures/block/metal_overlay_fundido.png"
    };

    public static String capaParaEstado(EstadoTermico estado) {
        if (estado == null) return CAPAS[0];
        return CAPAS[Math.max(0, Math.min(CAPAS.length - 1, estado.indice()))];
    }

    public static String capaPara(double tempC, Material material) {
        return capaParaEstado(ModeloTemperatura.estado(tempC, material));
    }

    /** ¿El id es un bloque de metal ya elaborado asociado en la tabla? */
    public static boolean esBloqueMetal(String bloqueId) {
        if (bloqueId == null) return false;
        AsociacionMaterial a = Materiales.asociacionDe(bloqueId).orElse(null);
        if (a == null || a.forma() != FormaMaterial.BLOQUE) return false;
        Material m = Materiales.tablaActiva().porId(a.materialId()).orElse(null);
        return m != null && m.esMetalElaborado();
    }

    public static boolean esBloqueMetal(EstadoTermico estado) {
        return estado != null;
    }

    /**
     * Daño de contacto por intervalo de 20 ticks (puntos de vida): nada a
     * ≤50 °C; crece por estado hasta 6 PV/s en fundido. Creativo o inmune al
     * fuego: 0 (se comprueba en el llamador).
     */
    public static double danioPorIntervalo(double tempC, Material material,
                                           boolean creativo, boolean inmuneFuego) {
        if (creativo || inmuneFuego) return 0.0;
        if (!(tempC > ModeloTemperatura.SEGURO_C)) return 0.0;
        EstadoTermico e = ModeloTemperatura.estado(tempC, material);
        return switch (e) {
            case FRIO -> 0.0;
            case TIBIO -> 1.0;
            case CALIENTE -> 2.0;
            case AL_ROJO -> 4.0;
            case FUNDIDO -> 6.0;
        };
    }

    public static double danioPorIntervalo(double tempC) {
        return danioPorIntervalo(tempC, null, false, false);
    }
}
