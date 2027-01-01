package com.angel.erosionflow.materiales;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

/** Formato legible de aleaciones y resultados de mezcla (comando y tests). */
public final class FormatoAleacion {

    private FormatoAleacion() {}

    /** Nombre en español del material en la tabla activa (o su id si no está). */
    public static String nombreMaterial(String id) {
        return Materiales.tablaActiva().porId(id).map(Material::nombre).orElse(id);
    }

    /** "9× Cobre + 1× Estaño" con las proporciones mínimas de la aleación. */
    public static String proporciones(Aleacion a) {
        StringJoiner sj = new StringJoiner(" + ");
        for (var e : a.composicion().entrySet()) {
            sj.add(e.getValue() + "× " + nombreMaterial(e.getKey()));
        }
        return sj.toString();
    }

    /** Mezcla concreta evaluada, p. ej. "9× Cobre + 2× Estaño". */
    public static String mezcla(java.util.Map<String, Integer> entrada) {
        StringJoiner sj = new StringJoiner(" + ");
        for (var e : entrada.entrySet()) {
            sj.add(e.getValue() + "× " + nombreMaterial(e.getKey()));
        }
        return sj.length() == 0 ? "(vacía)" : sj.toString();
    }

    /** Texto multilínea del resultado de evaluar una mezcla. */
    public static String describir(ResultadoMezcla r) {
        StringBuilder sb = new StringBuilder();
        if (r.valida()) {
            Aleacion a = r.aleacion();
            int k = r.cantidad() / a.partesMinimas();
            sb.append("Mezcla válida: ").append(mezcla(r.entrada())).append('\n');
            sb.append("  → ").append(r.cantidad()).append("× ").append(nombreMaterial(a.materialSalida()))
                    .append(" (aleación ").append(a.id()).append(", ")
                    .append(FormatoMaterial.numero(a.temperaturaC())).append(" °C)\n");
            sb.append("  Proporción: ").append(proporciones(a)).append(" (múltiplo ×").append(k)
                    .append("); se conserva la cantidad: ").append(r.partesEntrada())
                    .append(" → ").append(r.cantidad()).append('.');
        } else {
            sb.append("Mezcla rechazada (").append(r.motivo()).append("): ").append(r.detalle());
            if (!r.entrada().isEmpty()) {
                sb.append("\n  Mezcla: ").append(mezcla(r.entrada()));
            }
        }
        return sb.toString();
    }

    /** Listado de todas las aleaciones definidas. */
    public static String listarTodas() {
        List<String> lineas = new ArrayList<>();
        for (Aleacion a : Aleaciones.todas()) {
            lineas.add(a.nombre() + " [" + a.id() + "]: " + proporciones(a) + " → "
                    + a.partesMinimas() + "× " + nombreMaterial(a.materialSalida())
                    + " a " + FormatoMaterial.numero(a.temperaturaC()) + " °C");
        }
        return "Aleaciones (" + lineas.size() + "):\n  " + String.join("\n  ", lineas);
    }
}
