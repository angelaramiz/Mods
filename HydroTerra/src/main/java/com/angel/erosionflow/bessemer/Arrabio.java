package com.angel.erosionflow.bessemer;

/**
 * API mínima del arrabio líquido (H12-F2): sustituto hasta que exista el
 * alto horno de H12/H9. Se identifica con el id {@code pig_iron} y el fluido
 * Forge {@code erosionflow:molten_pig_iron}. No tiene ficha en la tabla de
 * materiales H1 para no alterar su tamaño (16); su punto de fusión vive aquí.
 */
public final class Arrabio {
    private Arrabio() {}

    public static final String ID = "pig_iron";
    /** Punto de fusión (solidus) del arrabio, °C. */
    public static final double FUSION_C = 1150.0;
    public static final double FUSION_MAX_C = 1250.0;
    /** Carbono inicial aproximado del arrabio, % en peso. */
    public static final double CARBONO_INICIAL_PCT = 4.0;
    /** Temperatura con la que sale de un cucharón llenado por comando de operador. */
    public static final double TEMP_ENTREGA_C = 1300.0;

    /** Un material es arrabio si su id es {@code pig_iron}. */
    public static boolean esArrabio(String materialId) {
        return ID.equals(materialId);
    }

    /** El arrabio debe entrar ya líquido y caliente: por encima de su fusión. */
    public static boolean estaLiquidoYCaliente(double tempC) {
        return Double.isFinite(tempC) && tempC >= FUSION_C;
    }

    /** Nombre traducible del arrabio. */
    public static String claveTraduccion() {
        return "fluid.erosionflow.molten_pig_iron";
    }
}
