package com.angel.erosionflow.materiales;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Carga y validación de la tabla de materiales desde datapack (H1-F4).
 *
 * <p>Formato: un fichero JSON por material en
 * {@code data/<namespace>/materiales/<id>.json}. La tabla base (los valores
 * por defecto del mod) siempre está presente; un fichero válido con el mismo
 * id la sobrescribe y uno con id nuevo añade el material. Un fichero inválido
 * se registra con un error claro y se conserva el valor válido de la base (o
 * no se añade si era un alta nueva); nunca se lanza una excepción hacia el
 * servidor.</p>
 *
 * <p>Claves del JSON (todas las numéricas en las unidades de
 * {@code docs/MATERIALES.md}): {@code id} (opcional, debe coincidir con el
 * nombre del fichero), {@code nombre}, {@code puntoFusionC},
 * {@code puntoFusionMaxC} (opcional, por defecto igual al anterior),
 * {@code capacidadCalorifica}, {@code conduccionTermica}, {@code dureza},
 * {@code tipo} ({@code MENA}, {@code METAL_ELABORADO} o {@code NO_METAL}),
 * {@code refractario}, {@code aislante} y {@code notas} (opcional).</p>
 */
public final class CargadorMateriales {

    private CargadorMateriales() {}

    /** Resultado de una carga: tabla resultante, errores legibles y contadores. */
    public record Resultado(
            TablaMateriales tabla,
            List<String> errores,
            int aplicados,
            int rechazados,
            int totalRecursos) {

        public Resultado {
            errores = Collections.unmodifiableList(new ArrayList<>(errores));
        }

        public boolean sinErrores() {
            return errores.isEmpty();
        }
    }

    /** Error de validación de un campo, con mensaje legible para el registro. */
    private static final class CampoInvalido extends RuntimeException {
        CampoInvalido(String message) {
            super(message);
        }
    }

    /**
     * Carga los recursos indicados sobre la tabla base.
     *
     * @param base     tabla válida de partida (normalmente {@link Materiales#tablaPorDefecto()})
     * @param recursos mapa nombre/id de recurso → texto JSON
     */
    public static Resultado cargar(TablaMateriales base, Map<String, String> recursos) {
        TablaMateriales partida = base == null ? TablaMateriales.vacia() : base;
        Map<String, Material> actuales = new LinkedHashMap<>(partida.mapa());
        List<String> errores = new ArrayList<>();
        int aplicados = 0;
        int rechazados = 0;

        Map<String, String> ordenados = new TreeMap<>(recursos == null ? Map.of() : recursos);
        for (Map.Entry<String, String> recurso : ordenados.entrySet()) {
            String clave = recurso.getKey();
            String idFichero = idDesdeRecurso(clave);
            if (idFichero.isEmpty()) {
                errores.add(clave + ": nombre de recurso sin id de material");
                rechazados++;
                continue;
            }
            try {
                JsonElement parsed = JsonParser.parseString(recurso.getValue());
                if (parsed == null || !parsed.isJsonObject()) {
                    throw new CampoInvalido("la raíz debe ser un objeto JSON");
                }
                Material material = leerMaterial(idFichero, parsed.getAsJsonObject());
                String motivo = Materiales.motivoInvalido(material);
                if (motivo != null) {
                    throw new CampoInvalido(motivo);
                }
                actuales.put(material.id(), material);
                aplicados++;
            } catch (JsonParseException e) {
                errores.add(clave + ": JSON inválido: " + mensajeSeguro(e));
                rechazados++;
            } catch (CampoInvalido e) {
                errores.add(clave + ": " + e.getMessage() + " (se conserva el valor válido previo)");
                rechazados++;
            } catch (RuntimeException e) {
                errores.add(clave + ": dato inválido: " + mensajeSeguro(e));
                rechazados++;
            }
        }
        return new Resultado(TablaMateriales.de(actuales), errores, aplicados, rechazados, ordenados.size());
    }

    private static String mensajeSeguro(Throwable e) {
        String m = e.getMessage();
        return m == null || m.isBlank() ? e.getClass().getSimpleName() : m;
    }

    /** {@code data/erosionflow/materiales/iron.json} o {@code erosionflow:iron} → {@code iron}. */
    public static String idDesdeRecurso(String clave) {
        if (clave == null) return "";
        String s = clave.trim();
        int barra = s.lastIndexOf('/');
        if (barra >= 0) s = s.substring(barra + 1);
        else {
            int dosPuntos = s.lastIndexOf(':');
            if (dosPuntos >= 0) s = s.substring(dosPuntos + 1);
        }
        if (s.endsWith(".json")) s = s.substring(0, s.length() - ".json".length());
        return s;
    }

    private static Material leerMaterial(String idFichero, JsonObject obj) {
        if (obj.has("id")) {
            String idDeclarado = textoRequerido(obj, "id");
            if (!idDeclarado.equals(idFichero)) {
                throw new CampoInvalido("el campo 'id' (\"" + idDeclarado
                        + "\") no coincide con el nombre del fichero (\"" + idFichero + "\")");
            }
        }
        String nombre = textoRequerido(obj, "nombre");
        double fusion = numeroRequerido(obj, "puntoFusionC");
        double fusionMax = obj.has("puntoFusionMaxC")
                ? numeroRequerido(obj, "puntoFusionMaxC") : fusion;
        double capacidad = numeroRequerido(obj, "capacidadCalorifica");
        double conduccion = numeroRequerido(obj, "conduccionTermica");
        double dureza = numeroRequerido(obj, "dureza");
        String tipoTexto = textoRequerido(obj, "tipo");
        TipoMaterial tipo;
        try {
            tipo = TipoMaterial.valueOf(tipoTexto.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new CampoInvalido("tipo inválido: \"" + tipoTexto
                    + "\" (valores: MENA, METAL_ELABORADO, NO_METAL)");
        }
        boolean refractario = booleanoOpcional(obj, "refractario", false);
        boolean aislante = booleanoOpcional(obj, "aislante", false);
        String notas = obj.has("notas") ? textoRequerido(obj, "notas") : "";
        OxidacionMaterial oxidacion = oxidacionOpcional(obj);
        return new Material(idFichero, nombre, fusion, fusionMax, capacidad, conduccion,
                dureza, tipo, refractario, aislante, notas, oxidacion);
    }

    /** Bloque opcional {@code oxidacion}: umbralC, velocidad y color #RRGGBB. */
    private static OxidacionMaterial oxidacionOpcional(JsonObject obj) {
        if (!obj.has("oxidacion")) return OxidacionMaterial.NINGUNA;
        JsonElement e = obj.get("oxidacion");
        if (e == null || !e.isJsonObject()) {
            throw new CampoInvalido("el campo 'oxidacion' debe ser un objeto JSON");
        }
        JsonObject o = e.getAsJsonObject();
        double umbral = numeroRequerido(o, "umbralC");
        double velocidad = numeroRequerido(o, "velocidad");
        if (!o.has("color")) throw new CampoInvalido("falta el campo obligatorio 'color' en oxidacion");
        JsonElement ce = o.get("color");
        int color;
        if (ce != null && ce.isJsonPrimitive() && ce.getAsJsonPrimitive().isString()) {
            color = colorDesdeTexto(ce.getAsString());
        } else if (ce != null && ce.isJsonPrimitive() && ce.getAsJsonPrimitive().isNumber()) {
            color = ce.getAsInt() & 0xFFFFFF;
        } else {
            throw new CampoInvalido("el campo 'oxidacion.color' debe ser texto #RRGGBB o número RGB");
        }
        return new OxidacionMaterial(umbral, velocidad, color);
    }

    private static int colorDesdeTexto(String texto) {
        String s = texto == null ? "" : texto.trim();
        if (s.startsWith("#")) s = s.substring(1);
        if (s.startsWith("0x") || s.startsWith("0X")) s = s.substring(2);
        if (s.length() != 6 || !s.matches("[0-9a-fA-F]{6}")) {
            throw new CampoInvalido("color de oxidación inválido (se espera #RRGGBB): \"" + texto + "\"");
        }
        return Integer.parseInt(s, 16) & 0xFFFFFF;
    }

    private static String textoRequerido(JsonObject obj, String campo) {
        if (!obj.has(campo)) throw new CampoInvalido("falta el campo obligatorio '" + campo + "'");
        JsonElement e = obj.get(campo);
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) {
            throw new CampoInvalido("el campo '" + campo + "' debe ser texto");
        }
        return e.getAsString();
    }

    private static double numeroRequerido(JsonObject obj, String campo) {
        if (!obj.has(campo)) throw new CampoInvalido("falta el campo obligatorio '" + campo + "'");
        JsonElement e = obj.get(campo);
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) {
            throw new CampoInvalido("el campo '" + campo + "' debe ser numérico");
        }
        try {
            return e.getAsDouble();
        } catch (NumberFormatException ex) {
            throw new CampoInvalido("el campo '" + campo + "' no es un número válido");
        }
    }

    private static boolean booleanoOpcional(JsonObject obj, String campo, boolean porDefecto) {
        if (!obj.has(campo)) return porDefecto;
        JsonElement e = obj.get(campo);
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isBoolean()) {
            throw new CampoInvalido("el campo '" + campo + "' debe ser booleano (true/false)");
        }
        return e.getAsBoolean();
    }

    /** Representación JSON canónica de un material (la misma que usa el datapack). */
    public static JsonObject aJson(Material m) {
        JsonObject o = new JsonObject();
        o.addProperty("id", m.id());
        o.addProperty("nombre", m.nombre());
        o.addProperty("puntoFusionC", m.fusionC());
        o.addProperty("puntoFusionMaxC", m.fusionMaxC());
        o.addProperty("capacidadCalorifica", m.capacidadCalorifica());
        o.addProperty("conduccionTermica", m.conduccionTermica());
        o.addProperty("dureza", m.dureza());
        o.addProperty("tipo", m.tipo().name());
        o.addProperty("refractario", m.refractario());
        o.addProperty("aislante", m.aislante());
        o.addProperty("notas", m.notas());
        if (m.oxidacion() != null && m.oxidacion().configurada()) {
            JsonObject ox = new JsonObject();
            ox.addProperty("umbralC", m.oxidacion().umbralC());
            ox.addProperty("velocidad", m.oxidacion().velocidad());
            ox.addProperty("color", m.oxidacion().colorHex());
            o.add("oxidacion", ox);
        }
        return o;
    }

    /** Serializa la tabla completa como objeto JSON id → material (para sincronizar al cliente). */
    public static String serializar(TablaMateriales tabla) {
        JsonObject root = new JsonObject();
        if (tabla != null) {
            for (Material m : tabla.todos()) {
                root.add(m.id(), aJson(m));
            }
        }
        return root.toString();
    }

    /**
     * Inversa estricta de {@link #serializar}: devuelve vacío si el JSON está
     * mal formado o algún material es inválido.
     */
    public static Optional<TablaMateriales> deserializar(String json) {
        if (json == null || json.isBlank()) return Optional.empty();
        try {
            JsonElement parsed = JsonParser.parseString(json);
            if (!parsed.isJsonObject()) return Optional.empty();
            JsonObject root = parsed.getAsJsonObject();
            Map<String, String> recursos = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> e : root.entrySet()) {
                if (!e.getValue().isJsonObject()) return Optional.empty();
                recursos.put(e.getKey(), e.getValue().toString());
            }
            Resultado r = cargar(TablaMateriales.vacia(), recursos);
            if (!r.errores().isEmpty()) return Optional.empty();
            return Optional.of(r.tabla());
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
