package com.angel.erosionflow;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.Assert.*;

/**
 * Guardas de independencia: el mod solo puede depender de Forge y Minecraft.
 * Cualquier otra dependencia de mod (declarada en mods.toml o importada en
 * código fuera de compat/) rompe la regla "no depende de otros mods".
 */
public class IndependenceTest {

    private static final Path ROOT = Paths.get("src", "main");

    @Test
    public void modsToml_soloDeclaraForgeYMinecraft() throws IOException {
        String toml = Files.readString(ROOT.resolve("resources/META-INF/mods.toml"), StandardCharsets.UTF_8);
        List<String> deps = toml.lines()
                .filter(l -> l.startsWith("[[dependencies."))
                .collect(Collectors.toList());
        List<String> modIds = toml.lines()
                .filter(l -> l.trim().startsWith("modId=") && !l.contains("erosionflow"))
                .map(String::trim)
                .collect(Collectors.toList());
        assertFalse("sin dependencias declaradas", deps.isEmpty());
        for (String id : modIds) {
            assertTrue("dependencia inesperada: " + id,
                    id.equals("modId=\"forge\"") || id.equals("modId=\"minecraft\""));
        }
    }

    @Test
    public void ningunaImportDeOtroModFueraDeCompat() throws IOException {
        List<String> forbidden = List.of("snownee.", "mezz.jei.", "com.simibubi.", "com.gregtechceu.",
                "mekanism.", "com.endertech.", "com.mcjty.", "com.tetra.");
        try (Stream<Path> files = Files.walk(ROOT.resolve("java"))) {
            List<Path> sources = files.filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> !p.toString().replace('\\', '/').contains("/compat/"))
                    .collect(Collectors.toList());
            for (Path p : sources) {
                String src = Files.readString(p, StandardCharsets.UTF_8);
                for (String bad : forbidden) {
                    assertFalse(p + " importa de otro mod: " + bad, src.contains("import " + bad));
                }
            }
        }
    }

    @Test
    public void sinReferenciasALinePipesEnSrcMain() throws IOException {
        // H18: ErosionFlow base no integra LinePipes (eso vive solo en el add-on H16).
        try (Stream<Path> files = Files.walk(ROOT)) {
            List<Path> todos = files.filter(Files::isRegularFile).collect(Collectors.toList());
            for (Path p : todos) {
                String nombre = p.toString().toLowerCase(java.util.Locale.ROOT);
                assertFalse("archivo con nombre linepipe en src/main: " + p,
                        nombre.contains("linepipe"));
                if (p.toString().endsWith(".jar") || p.toString().endsWith(".png")
                        || p.toString().endsWith(".ogg")) continue;
                String texto = Files.readString(p, StandardCharsets.ISO_8859_1)
                        .toLowerCase(java.util.Locale.ROOT);
                assertFalse(p + " referencia a linepipes en src/main",
                        texto.contains("linepipes"));
                assertFalse(p + " referencia a linepipe en src/main",
                        texto.contains("linepipe"));
            }
        }
    }

    @Test
    public void integracionesOpcionalesSoloEnCompat() throws IOException {
        List<String> apis = List.of("snownee.jade", "mezz.jei");
        try (Stream<Path> files = Files.walk(ROOT.resolve("java"))) {
            List<Path> sources = files.filter(p -> p.toString().endsWith(".java"))
                    .collect(Collectors.toList());
            for (Path p : sources) {
                String src = Files.readString(p, StandardCharsets.UTF_8);
                for (String api : apis) {
                    if (src.contains(api)) {
                        assertTrue(p + " usa " + api + " fuera de compat/",
                                p.toString().replace('\\', '/').contains("/compat/"));
                    }
                }
            }
        }
    }
}
