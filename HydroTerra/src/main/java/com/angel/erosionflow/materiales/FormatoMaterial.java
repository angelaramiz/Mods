package com.angel.erosionflow.materiales;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.StringJoiner;

/**
 * Formato legible (comando {@code /erosionflow materiales} y pruebas) de la
 * tabla de materiales. Sin dependencias de Minecraft: se puede probar en JUnit.
 */
public final class FormatoMaterial {

    private FormatoMaterial() {}

    /** Números con separador de millar anglosajón (1,538) como en la documentación técnica. */
    public static String numero(double valor) {
        if (!Double.isFinite(valor)) return String.valueOf(valor);
        if (valor == Math.rint(valor) && Math.abs(valor) < 1_000_000) {
            return String.format(Locale.US, "%,.0f", valor);
        }
        return BigDecimal.valueOf(valor).stripTrailingZeros().toPlainString();
    }

    /** Punto de fusión: valor único o intervalo unido con guion. */
    public static String fusion(Material m) {
        if (m.rangoFusion()) {
            return numero(m.fusionC()) + "–" + numero(m.fusionMaxC()) + " °C";
        }
        return numero(m.fusionC()) + " °C";
    }

    /** Descripción multilínea de un material (una propiedad por línea). */
    public static String describir(Material m) {
        StringBuilder sb = new StringBuilder();
        sb.append("Material: ").append(m.nombre()).append(" [").append(m.id()).append("]\n");
        sb.append("  Tipo: ").append(m.tipo().etiqueta()).append('\n');
        sb.append("  Punto de fusión: ").append(fusion(m)).append('\n');
        sb.append("  Capacidad calorífica: ").append(numero(m.capacidadCalorifica()))
                .append(" J/(g·K)\n");
        sb.append("  Conducción térmica: ").append(numero(m.conduccionTermica()))
                .append(" W/(m·K)\n");
        sb.append("  Dureza: ").append(numero(m.dureza())).append(" Mohs\n");
        sb.append("  Refractario: ").append(m.refractario() ? "sí" : "no")
                .append(" · Aislante: ").append(m.aislante() ? "sí" : "no");
        if (m.oxidacion() != null && m.oxidacion().configurada()) {
            sb.append('\n').append("  Oxidación: umbral ").append(numero(m.oxidacion().umbralC()))
                    .append(" °C · velocidad ").append(numero(m.oxidacion().velocidad()))
                    .append(" · color ").append(m.oxidacion().colorHex());
        }
        if (!m.notas().isEmpty()) {
            sb.append('\n').append("  Notas: ").append(m.notas());
        }
        return sb.toString();
    }

    /** Mensaje claro para una consulta desconocida (no lanza excepción). */
    public static String describirDesconocido(String consulta, TablaMateriales tabla) {
        StringJoiner sj = new StringJoiner(", ");
        for (Material m : tabla.todos()) {
            sj.add(m.nombre() + " (" + m.id() + ")");
        }
        return "Material desconocido: \"" + (consulta == null ? "" : consulta.trim())
                + "\". Disponibles: " + sj;
    }

    /** Listado compacto de la tabla activa. */
    public static String listar(TablaMateriales tabla) {
        StringJoiner sj = new StringJoiner(", ");
        for (Material m : tabla.todos()) {
            sj.add(m.nombre() + " [" + m.id() + "]");
        }
        return "Materiales (" + tabla.tamano() + "): " + sj;
    }

    /** Línea de resumen (para listados y validaciones). */
    public static String resumen(Material m) {
        return m.nombre() + " [" + m.id() + "]: fusión " + fusion(m)
                + ", cp " + numero(m.capacidadCalorifica()) + " J/(g·K)"
                + ", k " + numero(m.conduccionTermica()) + " W/(m·K)"
                + ", dureza " + numero(m.dureza()) + " Mohs";
    }
}
