package com.angel.erosionflow.materiales;

/** Motivos por los que una mezcla no produce una aleación (H1-F3). */
public enum MotivoRechazo {
    MEZCLA_VACIA,
    CANTIDAD_INVALIDA,
    MATERIAL_DESCONOCIDO,
    COMPONENTE_DUPLICADO,
    COMPONENTE_FALTANTE,
    COMPONENTE_AJENO,
    PROPORCION_INVALIDA
}
