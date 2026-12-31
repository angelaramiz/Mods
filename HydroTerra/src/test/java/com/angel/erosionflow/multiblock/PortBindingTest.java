package com.angel.erosionflow.multiblock;

import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.*;

/**
 * Ligado de puertos a la formación (sin escaneos por radio): por cada
 * cara, sus celdas (sin esquinas de marco) más la adosada hacia fuera.
 */
public class PortBindingTest {

    private static Set<List<Integer>> embedded(java.util.Set<List<Integer>> all, int half) {
        Set<List<Integer>> out = new HashSet<>();
        for (List<Integer> o : all) {
            if (Math.abs(o.get(0)) <= half && Math.abs(o.get(1)) <= 1 && Math.abs(o.get(2)) <= half) {
                out.add(o);
            }
        }
        return out;
    }

    @Test
    public void basic_embebidos_son_superficie_sin_esquinas() {
        Set<List<Integer>> emb = embedded(ScaffoldFluidPortBlockEntity.boundOffsets(1), 1);
        // Superficie del 3x3x3 (26) menos 8 esquinas = 18.
        assertEquals(18, emb.size());
        // Los 6 centros de cara están.
        assertTrue(emb.contains(List.of(0, 1, 0)));
        assertTrue(emb.contains(List.of(0, -1, 0)));
        assertTrue(emb.contains(List.of(1, 0, 0)));
        assertTrue(emb.contains(List.of(-1, 0, 0)));
        assertTrue(emb.contains(List.of(0, 0, 1)));
        assertTrue(emb.contains(List.of(0, 0, -1)));
        // Ninguna esquina de marco.
        for (List<Integer> o : emb) {
            int corners = (Math.abs(o.get(0)) == 1 ? 1 : 0)
                    + (Math.abs(o.get(1)) == 1 ? 1 : 0)
                    + (Math.abs(o.get(2)) == 1 ? 1 : 0);
            assertTrue("esquina ligada: " + o, corners < 3);
        }
    }

    @Test
    public void basic_adosados_quedan_fuera_pegados_a_cara() {
        var all = ScaffoldFluidPortBlockEntity.boundOffsets(1);
        // Adosado al centro norte: (0,0,-2); al centro de arriba: (0,2,0).
        assertTrue(all.contains(List.of(0, 0, -2)));
        assertTrue(all.contains(List.of(0, 2, 0)));
        assertTrue(all.contains(List.of(2, 0, 1)));
    }

    @Test
    public void mid_embebidos_son_superficie_sin_esquinas() {
        Set<List<Integer>> emb = embedded(ScaffoldFluidPortBlockEntity.boundOffsets(2), 2);
        // Superficie del 5x5x3 (66) menos 8 esquinas = 58.
        assertEquals(58, emb.size());
        assertTrue(emb.contains(List.of(0, 1, 0)));
        assertTrue(emb.contains(List.of(2, 0, 0)));
        assertTrue(emb.contains(List.of(0, 0, -2)));
        for (List<Integer> o : emb) {
            int corners = (Math.abs(o.get(0)) == 2 ? 1 : 0)
                    + (Math.abs(o.get(1)) == 1 ? 1 : 0)
                    + (Math.abs(o.get(2)) == 2 ? 1 : 0);
            assertTrue("esquina ligada: " + o, corners < 3);
        }
    }

    @Test
    public void mid_adosado_a_cara_exterior_liga() {
        var all = ScaffoldFluidPortBlockEntity.boundOffsets(2);
        // Puerto pegado fuera de la cara norte (a distancia 3 del módulo).
        assertTrue(all.contains(List.of(0, 0, -3)));
        assertTrue(all.contains(List.of(3, 0, 2)));
        assertTrue(all.contains(List.of(0, 2, 0)));
    }
}
