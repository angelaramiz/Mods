package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;

/** Ventana de temperatura de forja (H3-F8). */
public final class VentanaForja {
    private VentanaForja() {}

    public record Ventana(double minC, double maxC) {
        public boolean contiene(double tempC) {
            return Double.isFinite(tempC) && tempC >= minC && tempC <= maxC;
        }
    }

    public static Ventana paraMaterial(String materialId) {
        if (!FormasMetal.esMetal(materialId)) return new Ventana(0, 0);
        return switch (materialId) {
            case "iron" -> new Ventana(800, 1250);
            case "steel" -> new Ventana(800, 1200);
            default -> {
                Material m = Materiales.tablaActiva().porId(materialId).orElse(null);
                if (m == null) yield new Ventana(0, 0);
                double fusion = m.fusionMaxC();
                yield new Ventana(fusion * 0.52, fusion * 0.81);
            }
        };
    }

    public static boolean enVentana(String materialId, double tempC) {
        return paraMaterial(materialId).contiene(tempC);
    }

    public static String descripcion(String materialId) {
        Ventana v = paraMaterial(materialId);
        return ModeloTemperatura.formatearCelsius(v.minC()) + "–"
                + ModeloTemperatura.formatearCelsius(v.maxC()) + " °C";
    }

    public static String motivoRechazo(String materialId, double tempC) {
        Ventana v = paraMaterial(materialId);
        if (tempC < v.minC()) return "demasiado frío";
        if (tempC > v.maxC()) return "demasiado caliente";
        return "temperatura fuera de ventana";
    }
}
