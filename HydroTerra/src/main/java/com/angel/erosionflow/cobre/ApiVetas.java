package com.angel.erosionflow.cobre;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * API de vetas (H18-F4, ampliada en H1-F6). Cada mineral registra su
 * proveedor; el cobre conserva la clave {@code "cobre"} y el resto usa la
 * clave documentada de {@link Rocas.Mineral#claveApi()}. Todos comparten el
 * mismo sorteo por chunk, así que como máximo sale una veta por chunk.
 */
public final class ApiVetas {
    private ApiVetas() {}

    @FunctionalInterface
    public interface Proveedor {
        List<GeneracionVetas.Veta> generar(GeneracionVetas.Contexto ctx);
    }

    public static final Set<Rocas.Mineral> MINERALES = Collections.unmodifiableSet(
            EnumSet.allOf(Rocas.Mineral.class));

    private static final Map<String, Proveedor> PROVEEDORES = new LinkedHashMap<>();

    static {
        registrar("cobre", GeneracionVetas::generarCobre);
        Set<String> vistos = new java.util.HashSet<>();
        vistos.add("cobre");
        for (Rocas.Mineral mineral : Rocas.Mineral.values()) {
            String clave = mineral.claveApi();
            if (!vistos.add(clave)) continue;
            final Rocas.Mineral m = mineral == Rocas.Mineral.MALAQUITA
                    || mineral == Rocas.Mineral.COBRE_NATIVO ? null : mineral;
            if (m == null) continue;
            registrar(clave, ctx -> GeneracionVetas.generar(m, ctx));
        }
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

    /** Genera todas las vetas registradas para el chunk (como máximo una por chunk). */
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

    /** Los proveedores registrados: cobre y los ocho minerales no-cobre de H1-F6. */
    public static synchronized int totalProveedores() {
        return PROVEEDORES.size();
    }
}
