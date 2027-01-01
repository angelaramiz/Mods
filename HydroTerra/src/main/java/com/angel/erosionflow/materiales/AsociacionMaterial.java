package com.angel.erosionflow.materiales;

/**
 * Asocia un ítem o bloque existente (id de recurso, sin cambiar el id) con su
 * material de la tabla y la forma en que lo presenta.
 *
 * @param objetoId    id del ítem o bloque, p. ej. {@code erosionflow:tin_powder}
 * @param materialId  id del material en {@link Materiales}, p. ej. {@code tin}
 * @param forma       forma concreta (mena, polvo, lingote, bloque, lámina…)
 */
public record AsociacionMaterial(String objetoId, String materialId, FormaMaterial forma) {

    public AsociacionMaterial {
        if (objetoId == null || objetoId.isBlank()) {
            throw new IllegalArgumentException("objetoId vacío");
        }
        if (materialId == null || materialId.isBlank()) {
            throw new IllegalArgumentException("materialId vacío en " + objetoId);
        }
        if (forma == null) {
            throw new IllegalArgumentException("forma nula en " + objetoId);
        }
    }

    public boolean esMena() {
        return forma.esMena();
    }

    public boolean esMetalElaborado() {
        return forma.esMetalElaborado();
    }
}
