package com.angel.erosionflow.cobre;

/**
 * Destino de metal fundido que puede recibir vertidos conservando los mB
 * (H3-F11): lo implementan los moldes abiertos y, a través de la API de
 * canales, los cucharones de colada y el convertidor Bessemer (H12-F2).
 */
public interface DestinoFundido {
    /** mB que aceptaría de ese material ahora mismo (0 si no acepta nada). */
    double espacioPara(String materialNuevo);

    /**
     * Recibe hasta {@code mbNuevo} de metal fundido a {@code tempC}. Devuelve
     * los mB realmente aceptados (nunca más de lo disponible ni de la
     * capacidad).
     */
    double recibirFundido(String materialNuevo, double mbNuevo, double tempNuevo,
                          String estadoAcero, long ahora);
}
