package com.angel.erosionflow.materiales;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Resultado de evaluar una mezcla de materiales (H1-F3).
 *
 * <p>Si es válida: {@code aleacion} no nula, {@code cantidad} = total de
 * partes de entrada (se conserva la cantidad) y {@code motivo} nulo. Si se
 * rechaza: {@code aleacion} nula, {@code cantidad} = 0 y {@code motivo} con
 * la causa; {@code detalle} es el mensaje legible para el jugador.</p>
 */
public record ResultadoMezcla(
        boolean valida,
        Aleacion aleacion,
        int cantidad,
        Map<String, Integer> entrada,
        MotivoRechazo motivo,
        String detalle) {

    public ResultadoMezcla {
        entrada = Collections.unmodifiableMap(new LinkedHashMap<>(entrada == null ? Map.of() : entrada));
        detalle = detalle == null ? "" : detalle;
    }

    public static ResultadoMezcla ok(Aleacion aleacion, int cantidad, Map<String, Integer> entrada) {
        if (aleacion == null || cantidad <= 0) {
            throw new IllegalArgumentException("resultado válido mal formado");
        }
        return new ResultadoMezcla(true, aleacion, cantidad, entrada, null, "");
    }

    public static ResultadoMezcla rechazo(MotivoRechazo motivo, String detalle, Map<String, Integer> entrada) {
        if (motivo == null) throw new IllegalArgumentException("motivo nulo");
        return new ResultadoMezcla(false, null, 0, entrada, motivo, detalle);
    }

    public Optional<Aleacion> optAleacion() {
        return Optional.ofNullable(aleacion);
    }

    /** Total de partes de entrada (suma de cantidades). */
    public int partesEntrada() {
        int total = 0;
        for (int v : entrada.values()) total += v;
        return total;
    }

    /** En un resultado válido la cantidad de salida debe igualar la entrada. */
    public boolean conservaCantidad() {
        return valida && cantidad == partesEntrada();
    }
}
