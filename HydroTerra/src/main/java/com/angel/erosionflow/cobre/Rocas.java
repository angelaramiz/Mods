package com.angel.erosionflow.cobre;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Catálogo único de rocas y minerales de H18-F4. Lo leen la generación de
 * vetas (roca anfitriona) y el cuaderno de rocas, para que nunca se
 * contradigan. La casiterita en granito queda documentada aquí; su mena
 * completa pertenece a H8 y H18 no la genera.
 */
public final class Rocas {
    private Rocas() {}

    public enum Mineral {
        MALAQUITA("malachite", "mineral.erosionflow.malachite", "cobre"),
        COBRE_NATIVO("native_copper", "mineral.erosionflow.native_copper", "cobre"),
        CASITERITA("cassiterite", "mineral.erosionflow.cassiterite", "estaño");

        private final String id;
        private final String nombreKey;
        private final String metal;

        Mineral(String id, String nombreKey, String metal) {
            this.id = id;
            this.nombreKey = nombreKey;
            this.metal = metal;
        }

        public String id() { return id; }
        public String nombreKey() { return nombreKey; }
        public String metal() { return metal; }
    }

    public record RocaDef(String id, String nombreKey, List<Mineral> minerales, String notaKey) {
        public RocaDef {
            minerales = List.copyOf(minerales);
        }
        public boolean esteril() { return minerales.isEmpty(); }
    }

    private static final Map<String, RocaDef> ROCAS = construir();

    private static Map<String, RocaDef> construir() {
        Map<String, RocaDef> m = new LinkedHashMap<>();
        m.put("erosionflow:limestone", new RocaDef("erosionflow:limestone",
                "roca.erosionflow.limestone", List.of(Mineral.MALAQUITA), "nota.erosionflow.limestone"));
        m.put("minecraft:basalt", new RocaDef("minecraft:basalt",
                "roca.erosionflow.basalt", List.of(Mineral.COBRE_NATIVO), "nota.erosionflow.basalt"));
        m.put("minecraft:granite", new RocaDef("minecraft:granite",
                "roca.erosionflow.granite", List.of(Mineral.CASITERITA), "nota.erosionflow.granite"));
        m.put("minecraft:stone", new RocaDef("minecraft:stone",
                "roca.erosionflow.stone", List.of(), "nota.erosionflow.stone"));
        // Las propias menas y la mancha también se reconocen al usar el cuaderno.
        m.put("erosionflow:malachite_ore", new RocaDef("erosionflow:malachite_ore",
                "roca.erosionflow.malachite_ore", List.of(Mineral.MALAQUITA), "nota.erosionflow.limestone"));
        m.put("erosionflow:native_copper_ore", new RocaDef("erosionflow:native_copper_ore",
                "roca.erosionflow.native_copper_ore", List.of(Mineral.COBRE_NATIVO), "nota.erosionflow.basalt"));
        m.put("erosionflow:malachite_stain", new RocaDef("erosionflow:malachite_stain",
                "roca.erosionflow.malachite_stain", List.of(Mineral.MALAQUITA), "nota.erosionflow.mancha"));
        return Collections.unmodifiableMap(m);
    }

    public static Map<String, RocaDef> todas() {
        return ROCAS;
    }

    public static Optional<RocaDef> definicion(String bloqueId) {
        return Optional.ofNullable(bloqueId == null ? null : ROCAS.get(bloqueId));
    }

    public static boolean conocida(String bloqueId) {
        return definicion(bloqueId).isPresent();
    }

    public static List<Mineral> mineralesEn(String bloqueId) {
        return definicion(bloqueId).map(RocaDef::minerales).orElse(List.of());
    }

    /** Roca anfitriona oficial de cada mineral (la usada por la generación). */
    public static Optional<String> anfitrion(Mineral mineral) {
        if (mineral == null) return Optional.empty();
        return switch (mineral) {
            case MALAQUITA -> Optional.of("erosionflow:limestone");
            case COBRE_NATIVO -> Optional.of("minecraft:basalt");
            case CASITERITA -> Optional.of("minecraft:granite");
        };
    }

    /** Bloques que la generación puede sustituir por roca anfitriona o mena. */
    public static boolean reemplazableEnSubsuelo(String bloqueId) {
        if (bloqueId == null) return false;
        return switch (bloqueId) {
            case "minecraft:stone", "minecraft:deepslate", "minecraft:andesite",
                    "minecraft:diorite", "minecraft:granite", "minecraft:tuff",
                    "minecraft:dirt", "minecraft:coarse_dirt", "minecraft:gravel",
                    "minecraft:sand", "minecraft:red_sand", "minecraft:terracotta",
                    "minecraft:calcite", "erosionflow:limestone" -> true;
            default -> false;
        };
    }

    /** Suelo superficial que la mancha puede sustituir sin dejar huecos. */
    public static boolean reemplazableEnSuperficie(String bloqueId) {
        if (bloqueId == null) return false;
        return switch (bloqueId) {
            case "minecraft:grass_block", "minecraft:dirt", "minecraft:coarse_dirt",
                    "minecraft:stone", "minecraft:sand", "minecraft:red_sand",
                    "minecraft:gravel", "minecraft:terracotta", "erosionflow:limestone" -> true;
            default -> false;
        };
    }

    public static List<String> mineralesNombres(List<Mineral> minerales) {
        List<String> out = new ArrayList<>();
        for (Mineral m : minerales) out.add(m.nombreKey());
        return out;
    }
}
