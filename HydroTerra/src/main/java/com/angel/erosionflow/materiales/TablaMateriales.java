package com.angel.erosionflow.materiales;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Instantánea inmutable y ordenada de la tabla de materiales.
 *
 * <p>Se construye con {@link #de(Map)} (copia defensiva) y se sustituye
 * entera al recargar el datapack (H1-F4), nunca se muta en sitio.</p>
 */
public final class TablaMateriales {

    private static final TablaMateriales VACIA = new TablaMateriales(Map.of());

    private final Map<String, Material> materiales;

    private TablaMateriales(Map<String, Material> materiales) {
        this.materiales = materiales;
    }

    /** Copia defensiva preservando el orden de inserción. */
    public static TablaMateriales de(Map<String, Material> mapa) {
        if (mapa == null || mapa.isEmpty()) return VACIA;
        return new TablaMateriales(Collections.unmodifiableMap(new LinkedHashMap<>(mapa)));
    }

    public static TablaMateriales vacia() {
        return VACIA;
    }

    public int tamano() {
        return materiales.size();
    }

    public boolean contiene(String id) {
        return id != null && materiales.containsKey(id);
    }

    public Optional<Material> porId(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(materiales.get(id));
    }

    public Collection<Material> todos() {
        return materiales.values();
    }

    public Set<String> ids() {
        return materiales.keySet();
    }

    /** Vista inmutable ordenada id → material. */
    public Map<String, Material> mapa() {
        return materiales;
    }

    @Override
    public boolean equals(Object otro) {
        return otro instanceof TablaMateriales t && materiales.equals(t.materiales);
    }

    @Override
    public int hashCode() {
        return materiales.hashCode();
    }

    @Override
    public String toString() {
        return "TablaMateriales" + materiales.keySet();
    }
}
