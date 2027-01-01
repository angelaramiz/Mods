package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.Materiales;

/** Mapeo puro material -> ids de lingote, lámina y bloque sólido (H3-F7). */
public final class FormasMetal {
    private FormasMetal() {}

    public static final String[] METALES = {
            "copper", "tin", "lead", "zinc", "silver", "gold",
            "iron", "aluminum", "bronze", "brass", "steel"
    };

    public static boolean esMetal(String materialId) {
        if (materialId == null) return false;
        for (String m : METALES) if (m.equals(materialId)) return true;
        return false;
    }

    public static String idLingote(String materialId) {
        if (!esMetal(materialId)) return "";
        return switch (materialId) {
            case "copper" -> "minecraft:copper_ingot";
            case "gold" -> "minecraft:gold_ingot";
            case "iron" -> "minecraft:iron_ingot";
            default -> "erosionflow:" + materialId + "_ingot";
        };
    }

    public static String idBloque(String materialId) {
        if (!esMetal(materialId)) return "";
        return switch (materialId) {
            case "copper" -> "minecraft:copper_block";
            case "gold" -> "minecraft:gold_block";
            case "iron" -> "minecraft:iron_block";
            default -> "erosionflow:" + materialId + "_block";
        };
    }

    public static String idLamina(String materialId) {
        if (!esMetal(materialId)) return "";
        return "erosionflow:" + materialId + "_plate";
    }

    public static boolean tieneLamina(String materialId) {
        return esMetal(materialId);
    }
}
