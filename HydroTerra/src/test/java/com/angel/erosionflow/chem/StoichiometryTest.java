package com.angel.erosionflow.chem;

import org.junit.Test;

import java.util.Map;

import static org.junit.Assert.*;

public class StoichiometryTest {

    @Test
    public void molarMass_agua_es_18_015() {
        assertEquals(18.015, Stoichiometry.molarMass(Map.of("H", 2, "O", 1)), 0.001);
    }

    @Test
    public void molarMass_acido_sulfurico() {
        // H2SO4 = 2*1.008 + 32.06 + 4*15.999 = 98.072
        assertEquals(98.072, Stoichiometry.molarMass(Map.of("H", 2, "S", 1, "O", 4)), 0.001);
    }

    @Test(expected = IllegalArgumentException.class)
    public void molarMass_elemento_desconocido_falla() {
        Stoichiometry.molarMass(Map.of("Xx", 1));
    }

    @Test(expected = IllegalArgumentException.class)
    public void molarMass_formula_vacia_falla() {
        Stoichiometry.molarMass(Map.of());
    }

    @Test(expected = IllegalArgumentException.class)
    public void molarMass_cantidad_cero_falla() {
        Stoichiometry.molarMass(Map.of("H", 0));
    }

    @Test
    public void chance_medio_mol_por_mol_es_mitad() {
        assertEquals(5000, Stoichiometry.chanceForByproduct(1.0, 0.5, 10000));
    }

    @Test
    public void chance_subproducto_mayor_que_principal_se_acota_al_maximo() {
        assertEquals(10000, Stoichiometry.chanceForByproduct(1.0, 3.0, 10000));
    }

    @Test
    public void chance_sin_subproducto_es_cero() {
        assertEquals(0, Stoichiometry.chanceForByproduct(2.0, 0.0, 10000));
    }

    @Test(expected = IllegalArgumentException.class)
    public void chance_sin_producto_principal_falla() {
        Stoichiometry.chanceForByproduct(0.0, 1.0, 10000);
    }

    @Test(expected = IllegalArgumentException.class)
    public void chance_subproducto_negativo_falla() {
        Stoichiometry.chanceForByproduct(1.0, -0.1, 10000);
    }
}
