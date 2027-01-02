package com.angel.erosionflow;

import com.angel.erosionflow.blocks.EFBlocks;
import com.angel.erosionflow.temperatura.ComandosTermicos;
import com.google.gson.JsonParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.Test;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/** H6-F0: ajustes de H3 (fuelle sin oclusión y estados traducibles en comandos). */
public class H6F0Test extends BootstrapTest {

    private static final Path LANG = Paths.get("src", "main", "resources", "assets", "erosionflow", "lang");

    @Test
    public void fuelleNoBloqueaLaOclusion() throws Exception {
        var props = EFBlocks.bellowsProperties();
        Field f = net.minecraft.world.level.block.state.BlockBehaviour.Properties.class
                .getDeclaredField("canOcclude");
        f.setAccessible(true);
        assertFalse("BellowsBlock debe llevar noOcclusion() (H6-F0)", f.getBoolean(props));
    }

    private static void recolectar(Component c, List<TranslatableContents> out) {
        if (c.getContents() instanceof TranslatableContents tc) {
            out.add(tc);
            for (Object arg : tc.getArgs()) {
                if (arg instanceof Component comp) recolectar(comp, out);
            }
        }
        for (Component sibling : c.getSiblings()) recolectar(sibling, out);
    }

    private static List<TranslatableContents> traducciones(Component c) {
        List<TranslatableContents> out = new ArrayList<>();
        recolectar(c, out);
        return out;
    }

    @Test
    public void comandoLava_enviaEstadoComoComponenteTraducible() {
        Component c = ComandosTermicos.componenteLava(63);
        List<TranslatableContents> ts = traducciones(c);
        assertTrue(ts.stream().anyMatch(t -> t.getKey().equals("comando.erosionflow.lava")));
        assertTrue("debe incluir estado.erosionflow.amarillo como componente traducible",
                ts.stream().anyMatch(t -> t.getKey().equals("estado.erosionflow.amarillo")));
        assertTrue(ts.stream().noneMatch(t -> t.getKey().contains("red-hot")));
    }

    @Test
    public void comandoTemperaturaMano_enviaEstadoComoComponenteTraducible() {
        Component c = ComandosTermicos.componenteItem(Component.literal("Acero"), 1100.0, "");
        List<TranslatableContents> ts = traducciones(c);
        assertTrue(ts.stream().anyMatch(t -> t.getKey().equals("comando.erosionflow.mano")));
        assertTrue(ts.stream().anyMatch(t -> t.getKey().equals("estado.erosionflow.amarillo")));
    }

    @Test
    public void clavesDeComandoYEstadoExistenEnLosTresIdiomas() throws Exception {
        for (String idioma : new String[]{"en_us", "es_es", "es_mx"}) {
            var lang = JsonParser.parseString(Files.readString(LANG.resolve(idioma + ".json"),
                    StandardCharsets.UTF_8)).getAsJsonObject();
            for (String clave : new String[]{"comando.erosionflow.lava", "comando.erosionflow.mano",
                    "comando.erosionflow.bloque", "estado.erosionflow.al_rojo"}) {
                assertTrue("falta " + clave + " en " + idioma, lang.has(clave));
                assertFalse(lang.get(clave).getAsString().isBlank());
            }
        }
        var es = JsonParser.parseString(Files.readString(LANG.resolve("es_es.json"),
                StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals("al rojo", es.get("estado.erosionflow.al_rojo").getAsString());
    }
}
