package com.angel.erosionflow.cobre;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * API mínima de vetas (H18-F4) para que H1-F6 añada las demás menas sin
 * rehacer la generación. H18 registra solo el proveedor de cobre; no se
 * generan otras menas todavía.
 */
public final class ApiVetas {
    private ApiVetas() {}

    @FunctionalInterface
    public interface Proveedor {
        List<GeneracionVetas.Veta> generar(GeneracionVetas.Contexto ctx);
    }

    private static final Map<String, Proveedor> PROVEEDORES = new LinkedHashMap<>();

    static {
        registrar("cobre", GeneracionVetas::generarCobre);
    }

    public static synchronized void registrar(String mineralId, Proveedor proveedor) {
        if (mineralId == null || mineralId.isBlank() || proveedor == null) {
            throw new IllegalArgumentException("proveedor de vetas inválido");
        }
        PROVEEDORES.put(mineralId, proveedor);
    }

    public static synchronized List<String> mineralesRegistrados() {
        return List.copyOf(PROVEEDORES.keySet());
    }

    /** Genera todas las vetas registradas para el chunk (en H18 solo cobre). */
    public static List<GeneracionVetas.Veta> generar(GeneracionVetas.Contexto ctx) {
        if (ctx == null) return List.of();
        List<GeneracionVetas.Veta> out = new ArrayList<>();
        Map<String, Proveedor> copia;
        synchronized (ApiVetas.class) {
            copia = new LinkedHashMap<>(PROVEEDORES);
        }
        for (Proveedor p : copia.values()) {
            List<GeneracionVetas.Veta> vs = p.generar(ctx);
            if (vs != null) out.addAll(vs);
        }
        return Collections.unmodifiableList(out);
    }

    /** Los proveedores registrados: "cobre" (consumido); H1-F6 añade los demás. */
    public static synchronized int totalProveedores() {
        return PROVEEDORES.size();
    }
}
