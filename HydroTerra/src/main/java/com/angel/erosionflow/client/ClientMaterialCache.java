package com.angel.erosionflow.client;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.materiales.CargadorMateriales;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.materiales.TablaMateriales;

import java.util.Optional;

/**
 * Copia en cliente de la tabla de materiales activa del servidor (H1-F4).
 * El servidor la envía al sincronizar datapacks y al entrar el jugador.
 */
public final class ClientMaterialCache {

    private static volatile TablaMateriales tabla = Materiales.tablaPorDefecto();

    private ClientMaterialCache() {}

    /** Aplica el JSON recibido; si viene corrupto conserva la tabla anterior y lo registra. */
    public static void update(String json) {
        Optional<TablaMateriales> nueva = CargadorMateriales.deserializar(json);
        if (nueva.isPresent()) {
            tabla = nueva.get();
        } else {
            ErosionFlow.LOGGER.error("ErosionFlow: tabla de materiales inválida recibida del servidor; se conserva la anterior");
        }
    }

    public static TablaMateriales tabla() {
        return tabla;
    }

    static void reiniciarParaPruebas() {
        tabla = Materiales.tablaPorDefecto();
    }
}
