package com.angel.erosionflow.cobre;

import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.temperatura.ModeloTemperatura;

/**
 * Constantes y reglas del marco de cobre (H18-F5): 4 lingotes equivalentes
 * (576 mB) de cobre, conduce como cobre (tabla H1: 401 W/(m·K), dureza 3.0),
 * tolera 300 °C por defecto y se funde a 1,085 °C conservando 576 mB.
 */
public final class MarcoCobreLogica {
    private MarcoCobreLogica() {}

    public static final String MATERIAL = "copper";
    public static final double MASA_MB = 4.0 * 144.0; // 576 mB = 4 lingotes
    public static final int BARRAS_POR_MARCO = 4;      // 3 barras + 4 remaches (1 barra -> 4 remaches)
    public static final int REMACHES_POR_BARRA = 4;
    public static final double TEMP_MAX_DEFECTO_C = 300.0;
    public static final int ALTURA_MAX_DEFECTO = 10;
    public static final int CARGA_MAX_DEFECTO = 64;
    public static final double TEMP_FUNDICION_DEFECTO_C = 1085.0;

    /** Masa de cobre del marco (576 mB = cuatro lingotes de 144 mB). */
    public static double masaMb() {
        return ModeloTemperatura.MASA_MARCO_MB;
    }

    public static double fusionCobre() {
        Material cobre = Materiales.tablaActiva().porId(MATERIAL).orElse(null);
        return cobre != null ? cobre.fusionMaxC() : TEMP_FUNDICION_DEFECTO_C;
    }

    /** Se funde a 1,085 °C (o al punto de fusión activo del cobre en H1). */
    public static boolean debeFundirse(double tempC) {
        return Double.isFinite(tempC) && tempC >= fusionCobre();
    }

    public static double limiteTemperatura() {
        try {
            return Math.max(1.0, EFConfig.MARCO_TEMP_MAX_C.get());
        } catch (RuntimeException | LinkageError sinConfig) {
            return TEMP_MAX_DEFECTO_C;
        }
    }

    public static int alturaMaxima() {
        try {
            return Math.max(1, EFConfig.MARCO_ALTURA_MAX.get());
        } catch (RuntimeException | LinkageError sinConfig) {
            return ALTURA_MAX_DEFECTO;
        }
    }

    public static int cargaMaxima() {
        try {
            return Math.max(1, EFConfig.MARCO_CARGA_MAX.get());
        } catch (RuntimeException | LinkageError sinConfig) {
            return CARGA_MAX_DEFECTO;
        }
    }

    /** Conductividad del cobre según H1 (401 W/(m·K)) para el marco asociado. */
    public static double conduccionCobre() {
        Material cobre = Materiales.tablaActiva().porId(MATERIAL).orElse(null);
        return cobre != null ? cobre.conduccionTermica() : 401.0;
    }

    /** El marco se fabrica desde la Edad del Cobre (nunca antes). */
    public static boolean eraPermiteFabricar(com.angel.erosionflow.edad.Era era) {
        return era != null && era.esAlMenos(com.angel.erosionflow.edad.Era.COBRE);
    }
}
