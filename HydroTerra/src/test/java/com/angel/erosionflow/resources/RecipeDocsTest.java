package com.angel.erosionflow.resources;

import com.google.gson.JsonParser;
import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Los esquemas de {@code docs/chains/} son verdad obligatoria: toda
 * receta de proceso debe aparecer nombrada en algún fichero, o el
 * build falla. Así los docs no se pudren al añadir recetas.
 */
public class RecipeDocsTest {

    private static final Path RECETAS = Paths.get("src", "main", "resources",
            "data", "erosionflow", "recipes");
    private static final Path DOCS = Paths.get("docs", "chains");

    private static List<String> proceso() throws IOException {
        List<String> out = new ArrayList<>();
        try (var archivos = Files.list(RECETAS)) {
            for (Path json : archivos.toList()) {
                if (!json.toString().endsWith(".json")) continue;
                var obj = JsonParser.parseString(
                        Files.readString(json, StandardCharsets.UTF_8)).getAsJsonObject();
                if (obj.has("type") && obj.get("type").getAsString().equals("erosionflow:scaffold")) {
                    out.add(json.getFileName().toString().replace(".json", ""));
                }
            }
        }
        return out;
    }

    private static String todoDocs() throws IOException {
        StringBuilder sb = new StringBuilder();
        try (var archivos = Files.list(DOCS)) {
            for (Path md : archivos.filter(p -> p.toString().endsWith(".md")).toList()) {
                sb.append(Files.readString(md, StandardCharsets.UTF_8)).append('\n');
            }
        }
        return sb.toString();
    }

    @Test
    public void todaRecetaDeProceso_apareceEnLosEsquemas() throws IOException {
        String docs = todoDocs();
        List<String> faltan = new ArrayList<>();
        for (String receta : proceso()) {
            if (!docs.contains(receta)) faltan.add(receta);
        }
        assertTrue("recetas sin documentar en docs/chains/: " + faltan, faltan.isEmpty());
    }
}
