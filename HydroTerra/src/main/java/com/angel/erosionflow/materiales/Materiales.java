package com.angel.erosionflow.materiales;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import com.angel.erosionflow.cobre.Grado;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Tabla común de materiales de ErosionFlow (H1-F1) y asociaciones entre los
 * ítems/bloques existentes y su material (sin cambiar ningún id).
 *
 * <p>Todos los valores son datos puros (sin clases de Minecraft), de modo que
 * la tabla se prueba en JUnit sin arrancar el juego y puede recargarse desde
 * datapack en H1-F4.</p>
 */
public final class Materiales {

    private Materiales() {}

    private static final Pattern ID_VALIDO = Pattern.compile("[a-z][a-z0-9_]*");

    /** Valores por defecto (los mismos que los JSON de {@code data/erosionflow/materiales/}). */
    private static final Map<String, Material> DEFECTOS = construirDefectos();

    /** Alias en español (y sin tilde) para consultar por nombre desde el comando. */
    private static final Map<String, String> ALIAS = Map.ofEntries(
            Map.entry("piedra", "stone"),
            Map.entry("arcilla", "clay"),
            Map.entry("arcilla_refractaria", "fire_clay"),
            Map.entry("ladrillo_refractario", "fire_brick"),
            Map.entry("cobre", "copper"),
            Map.entry("estaño", "tin"),
            Map.entry("estano", "tin"),
            Map.entry("plomo", "lead"),
            Map.entry("zinc", "zinc"),
            Map.entry("plata", "silver"),
            Map.entry("oro", "gold"),
            Map.entry("hierro", "iron"),
            Map.entry("aluminio", "aluminum"),
            Map.entry("bronce", "bronze"),
            Map.entry("latón", "brass"),
            Map.entry("laton", "brass"),
            Map.entry("acero", "steel"),
            Map.entry("carbono", "carbon"));

    private static final Map<String, AsociacionMaterial> ASOCIACIONES = construirAsociaciones();

    /** Tabla activa en el servidor; se sustituye al recargar (H1-F4). */
    private static volatile TablaMateriales activa = TablaMateriales.de(DEFECTOS);

    private static Map<String, Material> construirDefectos() {
        Map<String, Material> m = new LinkedHashMap<>();
        // No metales y refractarios (punto de fusión aproximado; ver notas).
        add(m, new Material("stone", "Piedra", 1200, 1300, 0.84, 1.7, 6.0,
                TipoMaterial.NO_METAL, false, false,
                "Roca silicatada; rango típico de fusión 1200–1300 °C."));
        add(m, new Material("clay", "Arcilla", 1150, 1300, 0.92, 0.9, 2.0,
                TipoMaterial.NO_METAL, true, true,
                "Sinteriza hacia 900 °C; fusión 1150–1300 °C. Aislante y refractaria."));
        add(m, new Material("fire_clay", "Arcilla refractaria", 1600, 1750, 0.95, 0.8, 2.5,
                TipoMaterial.NO_METAL, true, true,
                "Arcilla refractaria para crisoles y hornos; aislante térmico."));
        add(m, new Material("fire_brick", "Ladrillo refractario", 1650, 1800, 0.90, 0.7, 3.0,
                TipoMaterial.NO_METAL, true, true,
                "Ladrillo refractario cocido; aislante térmico de hornos."));
        // Metales ya elaborados (puntos de fusión reales).
        add(m, new Material("copper", "Cobre", 1085, 1085, 0.385, 401.0, 3.0,
                TipoMaterial.METAL_ELABORADO, false, false,
                "Cobre puro (Cu); funde a 1,085 °C.",
                new OxidacionMaterial(300.0, 0.0070, 0x141416)));
        add(m, new Material("tin", "Estaño", 232, 232, 0.228, 66.8, 1.5,
                TipoMaterial.METAL_ELABORADO, false, false,
                "Estaño puro (Sn); funde a 232 °C.",
                new OxidacionMaterial(250.0, 0.0050, 0xC9CCD0)));
        add(m, new Material("lead", "Plomo", 327, 327, 0.129, 35.3, 1.5,
                TipoMaterial.METAL_ELABORADO, false, false,
                "Plomo puro (Pb); funde a 327 °C.",
                new OxidacionMaterial(300.0, 0.0040, 0xA9ADB2)));
        add(m, new Material("zinc", "Zinc", 420, 420, 0.388, 116.0, 2.5,
                TipoMaterial.METAL_ELABORADO, false, false,
                "Zinc puro (Zn); funde a 420 °C.",
                new OxidacionMaterial(250.0, 0.0045, 0xD7DCE1)));
        add(m, new Material("silver", "Plata", 962, 962, 0.235, 429.0, 2.5,
                TipoMaterial.METAL_ELABORADO, false, false,
                "Plata pura (Ag); funde a 962 °C.",
                new OxidacionMaterial(800.0, 0.00005, 0x8A8D91)));
        add(m, new Material("gold", "Oro", 1064, 1064, 0.129, 318.0, 2.5,
                TipoMaterial.METAL_ELABORADO, false, false,
                "Oro puro (Au); funde a 1,064 °C.",
                new OxidacionMaterial(1064.0, 0.0, 0x3A3520)));
        add(m, new Material("iron", "Hierro", 1538, 1538, 0.449, 80.4, 4.0,
                TipoMaterial.METAL_ELABORADO, false, false,
                "Hierro puro (Fe); funde a 1,538 °C. Forma cascarilla apreciable sobre ~570 °C.",
                new OxidacionMaterial(570.0, 0.0050, 0x2F3740)));
        add(m, new Material("aluminum", "Aluminio", 660, 660, 0.897, 237.0, 2.5,
                TipoMaterial.METAL_ELABORADO, false, false,
                "Aluminio (Al); funde a 660 °C. Se obtiene por electrólisis (Hall–Héroult). Capa pasiva casi nula.",
                new OxidacionMaterial(500.0, 0.0001, 0xB8BEC4)));
        // Aleaciones (su composición vive en Aleaciones, H1-F3).
        add(m, new Material("bronze", "Bronce", 913, 1040, 0.38, 60.0, 3.0,
                TipoMaterial.METAL_ELABORADO, false, false,
                "Aleación cobre-estaño; rango típico de fusión 913–1040 °C. Se oxida más lento que el cobre.",
                new OxidacionMaterial(320.0, 0.0035, 0x2B2420)));
        add(m, new Material("brass", "Latón", 900, 940, 0.38, 109.0, 3.0,
                TipoMaterial.METAL_ELABORADO, false, false,
                "Aleación cobre-zinc; rango típico de fusión 900–940 °C. Se oxida más lento que el cobre.",
                new OxidacionMaterial(320.0, 0.0030, 0x33291F)));
        add(m, new Material("steel", "Acero", 1370, 1510, 0.466, 45.0, 5.0,
                TipoMaterial.METAL_ELABORADO, false, false,
                "Aleación hierro-carbono; rango típico 1370–1510 °C según el carbono. Forma cascarilla como el hierro.",
                new OxidacionMaterial(570.0, 0.0045, 0x2C343D)));
        add(m, new Material("carbon", "Carbono", 3550, 3550, 0.709, 129.0, 1.5,
                TipoMaterial.NO_METAL, true, false,
                "No metal; sublima hacia 3,550 °C (no funde a presión atmosférica)."));
        return Collections.unmodifiableMap(m);
    }

    private static void add(Map<String, Material> m, Material material) {
        String error = motivoInvalido(material);
        if (error != null) throw new IllegalStateException("Material por defecto inválido: " + error);
        m.put(material.id(), material);
    }

    /**
     * Valida una entrada. Devuelve {@code null} si es válida o una descripción
     * legible del primer problema encontrado.
     */
    public static String motivoInvalido(Material m) {
        if (m == null) return "material nulo";
        if (m.id() == null || !ID_VALIDO.matcher(m.id()).matches()) {
            return "id inválido (se espera [a-z][a-z0-9_]*): " + m.id();
        }
        if (m.nombre() == null || m.nombre().isBlank() || m.nombre().length() > 64) {
            return m.id() + ": nombre vacío o demasiado largo";
        }
        if (m.tipo() == null) return m.id() + ": tipo nulo";
        if (!Double.isFinite(m.fusionC()) || m.fusionC() <= 0 || m.fusionC() > 5000) {
            return m.id() + ": punto de fusión fuera de rango (0, 5000] °C: " + m.fusionC();
        }
        if (!Double.isFinite(m.fusionMaxC()) || m.fusionMaxC() < m.fusionC() || m.fusionMaxC() > 5000) {
            return m.id() + ": punto de fusión máximo inválido: " + m.fusionMaxC();
        }
        if (!Double.isFinite(m.capacidadCalorifica()) || m.capacidadCalorifica() <= 0
                || m.capacidadCalorifica() > 10) {
            return m.id() + ": capacidad calorífica fuera de rango (0, 10] J/(g·K): "
                    + m.capacidadCalorifica();
        }
        if (!Double.isFinite(m.conduccionTermica()) || m.conduccionTermica() <= 0
                || m.conduccionTermica() > 1000) {
            return m.id() + ": conducción térmica fuera de rango (0, 1000] W/(m·K): "
                    + m.conduccionTermica();
        }
        if (!Double.isFinite(m.dureza()) || m.dureza() <= 0 || m.dureza() > 10) {
            return m.id() + ": dureza fuera de rango (0, 10] Mohs: " + m.dureza();
        }
        if (m.notas() == null || m.notas().length() > 200) {
            return m.id() + ": notas nulas o demasiado largas (máx. 200)";
        }
        OxidacionMaterial ox = m.oxidacion();
        if (ox != null && ox.configurada()) {
            if (!Double.isFinite(ox.umbralC()) || ox.umbralC() < 0 || ox.umbralC() > 5000) {
                return m.id() + ": oxidacion.umbralC fuera de rango [0, 5000] °C: " + ox.umbralC();
            }
            if (!Double.isFinite(ox.velocidad()) || ox.velocidad() < 0 || ox.velocidad() > 10) {
                return m.id() + ": oxidacion.velocidad fuera de rango [0, 10]: " + ox.velocidad();
            }
            if ((ox.color() & ~0xFFFFFF) != 0) {
                return m.id() + ": oxidacion.color fuera de rango RGB";
            }
        }
        return null;
    }

    /** Mapa ordenado e inmutable de los valores por defecto. */
    public static Map<String, Material> porDefecto() {
        return DEFECTOS;
    }

    /** Tabla por defecto como instantánea inmutable. */
    public static TablaMateriales tablaPorDefecto() {
        return TablaMateriales.de(DEFECTOS);
    }

    /** Tabla activa actualmente (por defecto, o la última recargada del datapack). */
    public static TablaMateriales tablaActiva() {
        return activa;
    }

    /** Sustituye la tabla activa de forma atómica (la usa el recargador de H1-F4). */
    public static void reemplazarActiva(TablaMateriales nueva) {
        if (nueva == null) throw new IllegalArgumentException("tabla nula");
        activa = nueva;
    }

    /** Restaura los valores por defecto (tests y arranque limpio). */
    public static void reiniciarActiva() {
        activa = TablaMateriales.de(DEFECTOS);
    }

    /** Tabla activa serializada como JSON para sincronizarla con el cliente (H1-F4). */
    public static String jsonActivo() {
        return CargadorMateriales.serializar(activa);
    }

    /**
     * Normaliza una consulta (id canónico o alias español) al id de la tabla
     * activa. Devuelve vacío si no corresponde a ningún material cargado.
     */
    public static Optional<String> normalizarId(String entrada) {
        if (entrada == null) return Optional.empty();
        String clave = entrada.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        if (clave.isEmpty()) return Optional.empty();
        if (activa.contiene(clave)) return Optional.of(clave);
        String alias = ALIAS.get(clave);
        if (alias != null && activa.contiene(alias)) return Optional.of(alias);
        return Optional.empty();
    }

    /** Busca un material en la tabla activa por id o alias. Nunca lanza excepción. */
    public static Optional<Material> porId(String entrada) {
        return normalizarId(entrada).flatMap(activa::porId);
    }

    /** Asociación de un ítem o bloque con su material y forma (vacío si es una mezcla o no tiene material). */
    public static Optional<AsociacionMaterial> asociacionDe(String objetoId) {
        return Optional.ofNullable(ASOCIACIONES.get(objetoId));
    }

    /** Todas las asociaciones, en orden de declaración. */
    public static Map<String, AsociacionMaterial> asociaciones() {
        return ASOCIACIONES;
    }

    private static Map<String, AsociacionMaterial> construirAsociaciones() {
        Map<String, AsociacionMaterial> a = new LinkedHashMap<>();
        // Piedra y arcilla (bloques e ítems existentes, también de Minecraft).
        asociar(a, "minecraft:stone", "stone", FormaMaterial.NO_METAL);
        asociar(a, "minecraft:cobblestone", "stone", FormaMaterial.NO_METAL);
        asociar(a, "minecraft:stone_bricks", "stone", FormaMaterial.NO_METAL);
        asociar(a, "minecraft:deepslate", "stone", FormaMaterial.NO_METAL);
        asociar(a, "minecraft:cobbled_deepslate", "stone", FormaMaterial.NO_METAL);
        asociar(a, "erosionflow:stone_dust", "stone", FormaMaterial.POLVO);
        asociar(a, "erosionflow:coarse_gravel", "stone", FormaMaterial.NO_METAL);
        asociar(a, "minecraft:clay", "clay", FormaMaterial.NO_METAL);
        asociar(a, "minecraft:clay_ball", "clay", FormaMaterial.NO_METAL);
        asociar(a, "minecraft:terracotta", "clay", FormaMaterial.NO_METAL);
        asociar(a, "minecraft:brick", "clay", FormaMaterial.NO_METAL);
        asociar(a, "minecraft:bricks", "clay", FormaMaterial.NO_METAL);
        // Cobre: mena, polvo, laminado y metal ya elaborado.
        asociar(a, "minecraft:copper_ore", "copper", FormaMaterial.MENA);
        asociar(a, "minecraft:deepslate_copper_ore", "copper", FormaMaterial.MENA);
        asociar(a, "minecraft:raw_copper", "copper", FormaMaterial.MENA);
        asociar(a, "erosionflow:copper_powder", "copper", FormaMaterial.POLVO);
        asociar(a, "erosionflow:copper_plate", "copper", FormaMaterial.LAMINA);
        asociar(a, "minecraft:copper_ingot", "copper", FormaMaterial.LINGOTE);
        asociar(a, "minecraft:copper_block", "copper", FormaMaterial.BLOQUE);
        // Hierro.
        asociar(a, "minecraft:iron_ore", "iron", FormaMaterial.MENA);
        asociar(a, "minecraft:deepslate_iron_ore", "iron", FormaMaterial.MENA);
        asociar(a, "minecraft:raw_iron", "iron", FormaMaterial.MENA);
        asociar(a, "erosionflow:iron_powder", "iron", FormaMaterial.POLVO);
        asociar(a, "erosionflow:iron_plate", "iron", FormaMaterial.LAMINA);
        asociar(a, "minecraft:iron_ingot", "iron", FormaMaterial.LINGOTE);
        asociar(a, "minecraft:iron_block", "iron", FormaMaterial.BLOQUE);
        // Oro (el polvo impuro es concentrado: se afina antes de fundir).
        asociar(a, "minecraft:gold_ore", "gold", FormaMaterial.MENA);
        asociar(a, "minecraft:deepslate_gold_ore", "gold", FormaMaterial.MENA);
        asociar(a, "minecraft:nether_gold_ore", "gold", FormaMaterial.MENA);
        asociar(a, "minecraft:raw_gold", "gold", FormaMaterial.MENA);
        asociar(a, "erosionflow:impure_gold_powder", "gold", FormaMaterial.POLVO);
        asociar(a, "minecraft:gold_ingot", "gold", FormaMaterial.LINGOTE);
        asociar(a, "minecraft:gold_block", "gold", FormaMaterial.BLOQUE);
        // Metales con polvo, lingote y bloque (H1-F2): las formas elaboradas
        // (lingote/bloque) son las fundibles; el polvo conserva su forma POLVO.
        asociar(a, "erosionflow:tin_powder", "tin", FormaMaterial.POLVO);
        asociar(a, "erosionflow:tin_ingot", "tin", FormaMaterial.LINGOTE);
        asociar(a, "erosionflow:tin_block", "tin", FormaMaterial.BLOQUE);
        asociar(a, "erosionflow:lead_powder", "lead", FormaMaterial.POLVO);
        asociar(a, "erosionflow:lead_ingot", "lead", FormaMaterial.LINGOTE);
        asociar(a, "erosionflow:lead_block", "lead", FormaMaterial.BLOQUE);
        asociar(a, "erosionflow:zinc_powder", "zinc", FormaMaterial.POLVO);
        asociar(a, "erosionflow:zinc_ingot", "zinc", FormaMaterial.LINGOTE);
        asociar(a, "erosionflow:zinc_block", "zinc", FormaMaterial.BLOQUE);
        asociar(a, "erosionflow:silver_powder", "silver", FormaMaterial.POLVO);
        asociar(a, "erosionflow:silver_ingot", "silver", FormaMaterial.LINGOTE);
        asociar(a, "erosionflow:silver_block", "silver", FormaMaterial.BLOQUE);
        // Aleaciones (H1-F3): lingote y bloque de bronce, latón y acero.
        asociar(a, "erosionflow:bronze_ingot", "bronze", FormaMaterial.LINGOTE);
        asociar(a, "erosionflow:bronze_block", "bronze", FormaMaterial.BLOQUE);
        asociar(a, "erosionflow:brass_ingot", "brass", FormaMaterial.LINGOTE);
        asociar(a, "erosionflow:brass_block", "brass", FormaMaterial.BLOQUE);
        asociar(a, "erosionflow:steel_ingot", "steel", FormaMaterial.LINGOTE);
        asociar(a, "erosionflow:steel_block", "steel", FormaMaterial.BLOQUE);
        // Bauxita: mena de aluminio (no se funde directamente; requiere electrólisis).
        asociar(a, "erosionflow:bauxite_powder", "aluminum", FormaMaterial.MENA);
        // H3-F3: los tres niveles de ladrillo refractario se asocian a los
        // materiales refractarios de H1 para conducción y pérdidas.
        asociar(a, "erosionflow:fire_clay_bricks", "fire_clay", FormaMaterial.NO_METAL);
        asociar(a, "erosionflow:silica_bricks", "fire_brick", FormaMaterial.NO_METAL);
        asociar(a, "erosionflow:magnesia_bricks", "fire_brick", FormaMaterial.NO_METAL);
        // H3-F7: láminas de todos los metales fundibles y aluminio (sin ruta desde bauxita).
        asociar(a, "erosionflow:gold_plate", "gold", FormaMaterial.LAMINA);
        asociar(a, "erosionflow:aluminum_plate", "aluminum", FormaMaterial.LAMINA);
        asociar(a, "erosionflow:bronze_plate", "bronze", FormaMaterial.LAMINA);
        asociar(a, "erosionflow:brass_plate", "brass", FormaMaterial.LAMINA);
        asociar(a, "erosionflow:steel_plate", "steel", FormaMaterial.LAMINA);
        asociar(a, "erosionflow:tin_plate", "tin", FormaMaterial.LAMINA);
        asociar(a, "erosionflow:lead_plate", "lead", FormaMaterial.LAMINA);
        asociar(a, "erosionflow:zinc_plate", "zinc", FormaMaterial.LAMINA);
        asociar(a, "erosionflow:silver_plate", "silver", FormaMaterial.LAMINA);
        asociar(a, "erosionflow:aluminum_ingot", "aluminum", FormaMaterial.LINGOTE);
        asociar(a, "erosionflow:aluminum_block", "aluminum", FormaMaterial.BLOQUE);
        // H18-F1: cobre nativo (metal natural) y malaquita (mena) con sus grados.
        for (Grado g : Grado.values()) {
            asociar(a, "erosionflow:native_copper_" + g.id(), "copper", FormaMaterial.METAL_NATIVO);
            asociar(a, "erosionflow:malachite_" + g.id(), "copper", FormaMaterial.MENA);
        }
        // H18-F4: rocas anfitrionas, menas con grado y manchas superficiales.
        asociar(a, "erosionflow:limestone", "stone", FormaMaterial.NO_METAL);
        asociar(a, "erosionflow:malachite_ore", "copper", FormaMaterial.MENA);
        asociar(a, "erosionflow:native_copper_ore", "copper", FormaMaterial.MENA);
        asociar(a, "erosionflow:malachite_stain", "copper", FormaMaterial.MENA);
        // H1-F6: resto de menas, piezas con grado e indicadores superficiales.
        asociar(a, "erosionflow:malachite_fragment", "copper", FormaMaterial.MENA);
        asociar(a, "erosionflow:native_copper_stain", "copper", FormaMaterial.MENA);
        asociar(a, "erosionflow:native_copper_fragment", "copper", FormaMaterial.MENA);
        String[][] nuevos = {
                {"cassiterite", "tin"}, {"hematite", "iron"}, {"coal", "carbon"},
                {"gold", "gold"}, {"galena", "lead"}, {"sphalerite", "zinc"},
                {"argentite", "silver"}, {"bauxite", "aluminum"}};
        for (String[] par : nuevos) {
            String id = par[0], mat = par[1];
            for (Grado g : Grado.values()) {
                asociar(a, "erosionflow:" + id + "_" + g.id(), mat, FormaMaterial.MENA);
            }
            asociar(a, "erosionflow:" + id + "_ore", mat, FormaMaterial.MENA);
            asociar(a, "erosionflow:" + id + "_stain", mat, FormaMaterial.MENA);
            asociar(a, "erosionflow:" + id + "_fragment", mat, FormaMaterial.MENA);
        }
        asociar(a, "erosionflow:fractured_rock", "stone", FormaMaterial.NO_METAL);
        asociar(a, "erosionflow:whetstone", "stone", FormaMaterial.NO_METAL);
        // H18-F5: marco de cobre (4 lingotes equivalentes de cobre, conduce como cobre).
        asociar(a, "erosionflow:copper_frame", "copper", FormaMaterial.MARCO);
        return Collections.unmodifiableMap(a);
    }

    private static void asociar(Map<String, AsociacionMaterial> a,
                                String objetoId, String materialId, FormaMaterial forma) {
        if (!DEFECTOS.containsKey(materialId)) {
            throw new IllegalStateException("Asociación a material inexistente: " + materialId);
        }
        a.put(objetoId, new AsociacionMaterial(objetoId, materialId, forma));
    }
}
