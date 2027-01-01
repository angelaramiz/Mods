package com.angel.erosionflow.materiales;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Definiciones de aleaciones de H1-F3 y evaluación pura de mezclas.
 *
 * <p>Una mezcla es válida solo si sus componentes son exactamente los de una
 * aleación y sus cantidades son un múltiplo entero positivo de la proporción
 * mínima. La cantidad de salida es la suma de las partes de entrada (se
 * conserva la cantidad). La producción jugable con crisoles y hornos llegará
 * en hitos posteriores; aquí solo se definen los datos y su consulta.</p>
 */
public final class Aleaciones {

    private Aleaciones() {}

    private static final Map<String, Integer> COMP_BRONCE = composicion("copper", 9, "tin", 1);
    private static final Map<String, Integer> COMP_LATON = composicion("copper", 3, "zinc", 1);
    private static final Map<String, Integer> COMP_ACERO = composicion("iron", 99, "carbon", 1);

    /** Aleaciones registradas en orden de documentación. */
    private static final List<Aleacion> TODAS = List.of(
            new Aleacion("bronze", "Bronce", COMP_BRONCE, "bronze", 1000,
                    "Cobre y estaño en proporción 9:1; 10 partes dan 10 de bronce."),
            new Aleacion("brass", "Latón", COMP_LATON, "brass", 950,
                    "Cobre y zinc en proporción 3:1 (75/25); 4 partes dan 4 de latón."),
            new Aleacion("steel", "Acero", COMP_ACERO, "steel", 1500,
                    "Hierro y carbono en proporción 99:1 (1 % C); 100 partes dan 100 de acero."));

    private static final Map<String, String> ALIAS_ALEACION = Map.of(
            "bronce", "bronze",
            "latón", "brass",
            "laton", "brass",
            "acero", "steel");

    private static Map<String, Integer> composicion(Object... pares) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (int i = 0; i < pares.length; i += 2) {
            m.put((String) pares[i], (Integer) pares[i + 1]);
        }
        return Collections.unmodifiableMap(m);
    }

    public static List<Aleacion> todas() {
        return TODAS;
    }

    public static Optional<Aleacion> porId(String entrada) {
        if (entrada == null) return Optional.empty();
        String clave = entrada.trim().toLowerCase(Locale.ROOT);
        String id = ALIAS_ALEACION.getOrDefault(clave, clave);
        return TODAS.stream().filter(a -> a.id().equals(id)).findFirst();
    }

    /**
     * Evalúa una mezcla (id o alias de material → cantidad en partes).
     * Nunca lanza excepción: cualquier mezcla sin aleación válida devuelve un
     * {@link ResultadoMezcla} con {@code valida == false} y su motivo.
     */
    public static ResultadoMezcla evaluar(Map<String, Integer> mezcla) {
        if (mezcla == null || mezcla.isEmpty()) {
            return ResultadoMezcla.rechazo(MotivoRechazo.MEZCLA_VACIA,
                    "La mezcla está vacía: indica al menos un componente.", Map.of());
        }
        Map<String, Integer> norm = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : mezcla.entrySet()) {
            Optional<String> opt = Materiales.normalizarId(e.getKey());
            if (opt.isEmpty()) {
                return ResultadoMezcla.rechazo(MotivoRechazo.MATERIAL_DESCONOCIDO,
                        "Material desconocido: \"" + e.getKey() + "\".", norm);
            }
            String id = opt.get();
            Integer cantidad = e.getValue();
            if (cantidad == null || cantidad <= 0) {
                return ResultadoMezcla.rechazo(MotivoRechazo.CANTIDAD_INVALIDA,
                        "Cantidad inválida para " + id + ": " + cantidad
                                + " (se requiere un entero positivo).", norm);
            }
            if (norm.containsKey(id)) {
                return ResultadoMezcla.rechazo(MotivoRechazo.COMPONENTE_DUPLICADO,
                        "Componente repetido en la mezcla: " + id + " (" + e.getKey() + ").", norm);
            }
            norm.put(id, cantidad);
        }

        // 1) ¿Coincide exactamente con la composición de alguna aleación y es múltiplo entero?
        for (Aleacion a : TODAS) {
            if (!norm.keySet().equals(a.composicion().keySet())) continue;
            Integer k = null;
            boolean multiplo = true;
            for (Map.Entry<String, Integer> e : a.composicion().entrySet()) {
                int cantidad = norm.get(e.getKey());
                int parte = e.getValue();
                if (cantidad % parte != 0) {
                    multiplo = false;
                    break;
                }
                int cociente = cantidad / parte;
                if (cociente <= 0 || (k != null && k != cociente)) {
                    multiplo = false;
                    break;
                }
                k = cociente;
            }
            if (multiplo && k != null) {
                int totalEntrada = norm.values().stream().mapToInt(Integer::intValue).sum();
                int totalEsperado = k * a.partesMinimas();
                if (totalEntrada == totalEsperado) {
                    return ResultadoMezcla.ok(a, totalEntrada, norm);
                }
            }
        }

        // 2) Rechazo con el motivo más preciso posible.
        Set<String> desconocidos = new LinkedHashSet<>();
        for (String id : norm.keySet()) {
            if (TODAS.stream().noneMatch(a -> a.composicion().containsKey(id))) {
                desconocidos.add(id);
            }
        }
        if (!desconocidos.isEmpty()) {
            return ResultadoMezcla.rechazo(MotivoRechazo.COMPONENTE_AJENO,
                    "Componente(s) que no pertenecen a ninguna aleación: " + nombres(desconocidos) + ".", norm);
        }

        Aleacion masCercana = null;
        int mejoresComunes = -1;
        for (Aleacion a : TODAS) {
            int comunes = 0;
            for (String id : norm.keySet()) {
                if (a.composicion().containsKey(id)) comunes++;
            }
            if (comunes > mejoresComunes) {
                mejoresComunes = comunes;
                masCercana = a;
            }
        }
        if (masCercana != null) {
            Set<String> faltan = new LinkedHashSet<>(masCercana.composicion().keySet());
            faltan.removeAll(norm.keySet());
            if (!faltan.isEmpty()) {
                return ResultadoMezcla.rechazo(MotivoRechazo.COMPONENTE_FALTANTE,
                        "Faltan componentes para " + masCercana.nombre() + ": " + nombres(faltan)
                                + ". Se esperaba " + FormatoAleacion.proporciones(masCercana) + ".", norm);
            }
            Set<String> sobran = new LinkedHashSet<>(norm.keySet());
            sobran.removeAll(masCercana.composicion().keySet());
            if (!sobran.isEmpty()) {
                return ResultadoMezcla.rechazo(MotivoRechazo.COMPONENTE_AJENO,
                        "Sobran componentes para " + masCercana.nombre() + ": " + nombres(sobran)
                                + ". Se esperaba " + FormatoAleacion.proporciones(masCercana) + ".", norm);
            }
            return ResultadoMezcla.rechazo(MotivoRechazo.PROPORCION_INVALIDA,
                    "Proporción inválida para " + masCercana.nombre() + ": se esperaba "
                            + FormatoAleacion.proporciones(masCercana) + " (o un múltiplo exacto).", norm);
        }
        return ResultadoMezcla.rechazo(MotivoRechazo.COMPONENTE_AJENO,
                "La mezcla no corresponde a ninguna aleación conocida.", norm);
    }

    private static String nombres(Set<String> ids) {
        StringBuilder sb = new StringBuilder();
        for (String id : ids) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(FormatoAleacion.nombreMaterial(id));
        }
        return sb.toString();
    }

    /**
     * Parsea una mezcla escrita como {@code material:cantidad} separada por
     * espacios (también acepta {@code material=cantidad}). Lanza
     * {@link IllegalArgumentException} con un mensaje claro si la sintaxis o
     * una cantidad no es válida.
     */
    public static Map<String, Integer> parsear(String texto) {
        if (texto == null || texto.trim().isEmpty()) {
            throw new IllegalArgumentException("mezcla vacía; usa por ejemplo: cobre:9 estaño:1");
        }
        Map<String, Integer> out = new LinkedHashMap<>();
        for (String token : texto.trim().split("\\s+")) {
            int sep = token.indexOf(':');
            if (sep < 0) sep = token.indexOf('=');
            if (sep <= 0 || sep == token.length() - 1) {
                throw new IllegalArgumentException("componente mal formado: \"" + token
                        + "\" (se espera material:cantidad)");
            }
            String material = token.substring(0, sep).trim();
            String cantTexto = token.substring(sep + 1).trim();
            int cantidad;
            try {
                cantidad = Integer.parseInt(cantTexto);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("cantidad no entera para \"" + material
                        + "\": \"" + cantTexto + "\"");
            }
            if (cantidad <= 0) {
                throw new IllegalArgumentException("cantidad inválida para \"" + material
                        + "\": " + cantidad + " (se requiere un entero positivo)");
            }
            String clave = material.toLowerCase(Locale.ROOT);
            if (out.containsKey(clave)) {
                throw new IllegalArgumentException("componente repetido: \"" + material + "\"");
            }
            out.put(material, cantidad);
        }
        return out;
    }
}
