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

    /** H3-F12: una sola textura uniforme blanca 32x32, tintada por vértice. */
    public static final String CAPA_UNIFORME =
            "erosionflow:textures/block/metal_overlay_brillo.png";

    /** @deprecated H3-F12 usa una única capa tintada; se conserva por compatibilidad. */
    @Deprecated
    public static final String[] CAPAS = {"", CAPA_UNIFORME};

    /** Textura única de la capa térmica (vacía si el estado es frío). */
    public static String capaParaEstado(EstadoTermico estado) {
        if (estado == null || estado == EstadoTermico.FRIO) return "";
        return CAPA_UNIFORME;
    }

    /** Textura única si la temperatura produce algo de brillo; vacía si no. */
    public static String capaPara(double tempC, Material material) {
        return EscalaBrilloTermico.argb(tempC, material) == 0 ? "" : CAPA_UNIFORME;
    }

    /** ¿Hay brillo visible (alfa > 0) a esta temperatura? */
    public static boolean brilla(double tempC, Material material) {
        return EscalaBrilloTermico.argb(tempC, material) != 0;
    }

    /** ¿El id es un bloque de metal ya elaborado asociado en la tabla? */
    public static boolean esBloqueMetal(String bloqueId) {
        if (bloqueId == null) return false;
        AsociacionMaterial a = Materiales.asociacionDe(bloqueId).orElse(null);
        if (a == null || (a.forma() != FormaMaterial.BLOQUE && a.forma() != FormaMaterial.MARCO)) {
            return false;
        }
        Material m = Materiales.tablaActiva().porId(a.materialId()).orElse(null);
        return m != null && m.esMetalElaborado();
    }

    /** ¿El id corresponde a un ítem de metal elaborado que debe teñirse? */
    public static boolean esItemMetal(String itemId) {
        if (itemId == null) return false;
        AsociacionMaterial a = Materiales.asociacionDe(itemId).orElse(null);
        if (a == null) return false;
        FormaMaterial forma = a.forma();
        if (forma != FormaMaterial.LINGOTE && forma != FormaMaterial.LAMINA
                && forma != FormaMaterial.BLOQUE && forma != FormaMaterial.MARCO) {
            return false;
        }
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
