package com.angel.erosionflow.materiales;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Aleación definida por composición (H1-F3): materiales de entrada con sus
 * proporciones enteras mínimas, material de salida (el mismo que se obtiene
 * de la tabla), cantidad y temperatura de trabajo.
 *
 * @param id             id de la aleación (bronze, brass, steel)
 * @param nombre         nombre legible en español
 * @param composicion    proporciones mínimas por material de entrada (id → partes)
 * @param materialSalida id del material de salida en {@link Materiales}
 * @param temperaturaC   temperatura de fusión/colada de referencia en °C
 * @param notas          nota breve de documentación
 */
public record Aleacion(
        String id,
        String nombre,
        Map<String, Integer> composicion,
        String materialSalida,
        double temperaturaC,
        String notas) {

    public Aleacion {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("id de aleación vacío");
        if (nombre == null || nombre.isBlank()) throw new IllegalArgumentException("nombre vacío en " + id);
        if (composicion == null || composicion.isEmpty()) {
            throw new IllegalArgumentException("composición vacía en " + id);
        }
        composicion = Collections.unmodifiableMap(new LinkedHashMap<>(composicion));
        for (var e : composicion.entrySet()) {
            if (e.getKey() == null || e.getKey().isBlank()) {
                throw new IllegalArgumentException("componente sin id en " + id);
            }
            if (e.getValue() == null || e.getValue() <= 0) {
                throw new IllegalArgumentException("proporción inválida en " + id + ": " + e);
            }
            if (!Materiales.porDefecto().containsKey(e.getKey())) {
                throw new IllegalArgumentException("componente inexistente en " + id + ": " + e.getKey());
            }
        }
        if (materialSalida == null || !Materiales.porDefecto().containsKey(materialSalida)) {
            throw new IllegalArgumentException("material de salida inexistente en " + id + ": " + materialSalida);
        }
        if (!Double.isFinite(temperaturaC) || temperaturaC <= 0) {
            throw new IllegalArgumentException("temperatura inválida en " + id + ": " + temperaturaC);
        }
        notas = notas == null ? "" : notas;
    }

    /** Número de partes totales de la receta mínima (p. ej. 9 + 1 = 10 para bronce). */
    public int partesMinimas() {
        int total = 0;
        for (int p : composicion.values()) total += p;
        return total;
    }

    /** Proporción mínima de un componente (0 si no forma parte de la aleación). */
    public int proporcionDe(String materialId) {
        return composicion.getOrDefault(materialId, 0);
    }
}
