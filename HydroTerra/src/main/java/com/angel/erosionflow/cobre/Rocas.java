package com.angel.erosionflow.cobre;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Catálogo único de rocas y minerales (H18-F4, ampliado en H1-F6). Lo leen la
 * generación de vetas (roca anfitriona), el cuaderno de rocas y los recursos
 * (mena, mancha y fragmento), para que nunca se contradigan.
 *
 * <p>El mapeo mena → roca anfitriona es único y explícito:
 * malaquita en caliza, cobre nativo en basalto, casiterita en granito,
 * hematita en pizarra, carbón mineral en andesita, oro en diorita, galena y
 * argentita en calcita, esfalerita y bauxita en toba. La piedra común es
 * estéril y no aloja ninguna mena.</p>
 */
public final class Rocas {
    private Rocas() {}

    public enum Mineral {
        MALAQUITA("malachite", "mineral.erosionflow.malachite", "cobre", "copper", "cobre", 0x74D6A8),
        COBRE_NATIVO("native_copper", "mineral.erosionflow.native_copper", "cobre", "copper", "cobre", 0xD9A56A),
        CASITERITA("cassiterite", "mineral.erosionflow.cassiterite", "estaño", "tin", "casiterita", 0xB9C4CC),
        HEMATITA("hematite", "mineral.erosionflow.hematite", "hierro", "iron", "hematita", 0xC98A76),
        CARBON("coal", "mineral.erosionflow.coal", "carbono", "carbon", "carbon", 0x6E747A),
        ORO("gold", "mineral.erosionflow.gold", "oro", "gold", "oro", 0xE3C25A),
        GALENA("galena", "mineral.erosionflow.galena", "plomo", "lead", "galena", 0x9AA3B5),
        ESFALERITA("sphalerite", "mineral.erosionflow.sphalerite", "zinc", "zinc", "esfalerita", 0xB6A58A),
        ARGENTITA("argentite", "mineral.erosionflow.argentite", "plata", "silver", "argentita", 0xD2D5DC),
        BAUXITA("bauxite", "mineral.erosionflow.bauxite", "aluminio", "aluminum", "bauxita", 0xD9B39B);

        private final String id;
        private final String nombreKey;
        private final String metal;
        private final String materialId;
        private final String claveApi;
        private final int color;

        Mineral(String id, String nombreKey, String metal, String materialId,
                String claveApi, int color) {
            this.id = id;
            this.nombreKey = nombreKey;
            this.metal = metal;
            this.materialId = materialId;
            this.claveApi = claveApi;
            this.color = color;
        }

        public String id() { return id; }
        public String nombreKey() { return nombreKey; }
        /** Nombre del metal en español (conservado de H18-F4). */
        public String metal() { return metal; }
        /** Id del material en {@code Materiales} (inglés). */
        public String materialId() { return materialId; }
        /** Clave del proveedor en {@code ApiVetas}. */
        public String claveApi() { return claveApi; }
        /** Color base del indicador superficial (para documentación y arte). */
        public int color() { return color; }

        public String bloqueMena() { return "erosionflow:" + id + "_ore"; }
        public String bloqueMancha() { return "erosionflow:" + id + "_stain"; }
        public String bloqueFragmento() { return "erosionflow:" + id + "_fragment"; }
        public String itemPieza(Grado grado) {
            return "erosionflow:" + id + "_" + (grado == null ? Grado.NORMAL : grado).id();
        }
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
        // Rocas anfitrionas (y la piedra común estéril).
        m.put("erosionflow:limestone", new RocaDef("erosionflow:limestone",
                "roca.erosionflow.limestone", List.of(Mineral.MALAQUITA), "nota.erosionflow.limestone"));
        m.put("minecraft:basalt", new RocaDef("minecraft:basalt",
                "roca.erosionflow.basalt", List.of(Mineral.COBRE_NATIVO), "nota.erosionflow.basalt"));
        m.put("minecraft:granite", new RocaDef("minecraft:granite",
                "roca.erosionflow.granite", List.of(Mineral.CASITERITA), "nota.erosionflow.granite"));
        m.put("minecraft:deepslate", new RocaDef("minecraft:deepslate",
                "roca.erosionflow.deepslate", List.of(Mineral.HEMATITA), "nota.erosionflow.deepslate"));
        m.put("minecraft:andesite", new RocaDef("minecraft:andesite",
                "roca.erosionflow.andesite", List.of(Mineral.CARBON), "nota.erosionflow.andesite"));
        m.put("minecraft:diorite", new RocaDef("minecraft:diorite",
                "roca.erosionflow.diorite", List.of(Mineral.ORO), "nota.erosionflow.diorite"));
        m.put("minecraft:calcite", new RocaDef("minecraft:calcite",
                "roca.erosionflow.calcite", List.of(Mineral.GALENA, Mineral.ARGENTITA),
                "nota.erosionflow.calcite"));
        m.put("minecraft:tuff", new RocaDef("minecraft:tuff",
                "roca.erosionflow.tuff", List.of(Mineral.ESFALERITA, Mineral.BAUXITA),
                "nota.erosionflow.tuff"));
        m.put("minecraft:stone", new RocaDef("minecraft:stone",
                "roca.erosionflow.stone", List.of(), "nota.erosionflow.stone"));
        // Menas, manchas y fragmentos de cada mineral (para el cuaderno).
        for (Mineral min : Mineral.values()) {
            String nota = "nota.erosionflow." + min.id();
            m.put(min.bloqueMena(), new RocaDef(min.bloqueMena(),
                    "roca.erosionflow." + min.id() + "_ore", List.of(min), nota));
            m.put(min.bloqueMancha(), new RocaDef(min.bloqueMancha(),
                    "roca.erosionflow." + min.id() + "_stain", List.of(min),
                    "nota.erosionflow.mancha"));
            m.put(min.bloqueFragmento(), new RocaDef(min.bloqueFragmento(),
                    "roca.erosionflow." + min.id() + "_fragment", List.of(min),
                    "nota.erosionflow.fragmento"));
        }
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
            case HEMATITA -> Optional.of("minecraft:deepslate");
            case CARBON -> Optional.of("minecraft:andesite");
            case ORO -> Optional.of("minecraft:diorite");
            case GALENA -> Optional.of("minecraft:calcite");
            case ESFALERITA -> Optional.of("minecraft:tuff");
            case ARGENTITA -> Optional.of("minecraft:calcite");
            case BAUXITA -> Optional.of("minecraft:tuff");
        };
    }

    /** Mineral por id de bloque de mena (null si no es una mena del mod). */
    public static Optional<Mineral> porBloqueMena(String bloqueId) {
        if (bloqueId == null) return Optional.empty();
        for (Mineral min : Mineral.values()) {
            if (min.bloqueMena().equals(bloqueId)) return Optional.of(min);
        }
        return Optional.empty();
    }

    /**
     * Bloques naturales que una veta completa (mena o su roca anfitriona) puede
     * sustituir sin dejar huecos (H1-F6 fix r1): incluye areniscas, agua, hielo,
     * arcilla, grava, tierra y todas las variantes naturales de roca. Nunca
     * incluye bedrock, bloques técnicos ni menas/indicadores ya existentes.
     */
    public static boolean reemplazableParaVeta(String bloqueId) {
        if (bloqueId == null) return false;
        if (bloqueId.equals("erosionflow:limestone")) return true;
        if (!bloqueId.startsWith("minecraft:")) return false;
        String p = bloqueId.substring("minecraft:".length());
        if (p.equals("bedrock") || p.equals("barrier") || p.equals("structure_block")
                || p.equals("jigsaw") || p.equals("command_block") || p.equals("light")
                || p.endsWith("_ore") || p.startsWith("raw_") || p.startsWith("chest")
                || p.equals("spawner") || p.startsWith("end_portal") || p.startsWith("nether_portal")) {
            return false;
        }
        return switch (p) {
            case "stone", "deepslate", "cobbled_deepslate", "andesite", "diorite", "granite",
                    "tuff", "dripstone_block", "dirt", "coarse_dirt", "rooted_dirt",
                    "grass_block", "podzol", "mycelium", "moss_block", "mud", "clay",
                    "gravel", "sand", "red_sand", "suspicious_sand", "suspicious_gravel",
                    "sandstone", "smooth_sandstone", "cut_sandstone", "chiseled_sandstone",
                    "red_sandstone", "smooth_red_sandstone", "cut_red_sandstone",
                    "chiseled_red_sandstone", "terracotta", "calcite", "basalt",
                    "smooth_basalt", "water", "ice", "packed_ice", "blue_ice",
                    "snow_block", "powder_snow", "air", "cave_air", "void_air" -> true;
            default -> p.endsWith("_terracotta");
        };
    }

    /** Compatibilidad H1-F6: bloques naturales del subsuelo que se pueden sustituir. */
    public static boolean reemplazableEnSubsuelo(String bloqueId) {
        if (bloqueId == null) return false;
        if (bloqueId.endsWith("_air")) return false;
        if (bloqueId.equals("minecraft:water") || bloqueId.equals("minecraft:ice")) return true;
        return reemplazableParaVeta(bloqueId);
    }

    /** Suelo superficial que la mancha o el fragmento pueden sustituir sin dejar huecos. */
    public static boolean reemplazableEnSuperficie(String bloqueId) {
        if (bloqueId == null) return false;
        return switch (bloqueId) {
            case "minecraft:grass_block", "minecraft:dirt", "minecraft:coarse_dirt",
                    "minecraft:rooted_dirt", "minecraft:podzol", "minecraft:moss_block",
                    "minecraft:stone", "minecraft:deepslate", "minecraft:andesite",
                    "minecraft:diorite", "minecraft:granite", "minecraft:sand",
                    "minecraft:red_sand", "minecraft:sandstone", "minecraft:red_sandstone",
                    "minecraft:gravel", "minecraft:clay", "minecraft:mud",
                    "minecraft:terracotta", "minecraft:calcite", "minecraft:tuff",
                    "minecraft:basalt", "erosionflow:limestone" -> true;
            default -> false;
        };
    }

    public static List<String> mineralesNombres(List<Mineral> minerales) {
        List<String> out = new ArrayList<>();
        for (Mineral m : minerales) out.add(m.nombreKey());
        return out;
    }
}
