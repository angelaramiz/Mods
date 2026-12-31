package com.angel.erosionflow.sediment;

import com.angel.erosionflow.BootstrapTest;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Pruebas de caracterización (TDD-RED) para {@link SedimentAPI}.
 *
 * <p>Cubren la identidad de los TagKey (registro, namespace y path) y el
 * comportamiento por defecto ({@code isAcidic}/{@code isCementing} en
 * {@code false} para fluidos vanilla sin tags cargados). La pertenencia
 * positiva a un tag requiere datapack cargado y se verifica en juego.</p>
 */
public class SedimentAPITest extends BootstrapTest {

    @Test
    public void acidicFluids_apuntaAlTagEsperado() {
        assertEquals(Registries.FLUID, SedimentAPI.ACIDIC_FLUIDS.registry());
        assertEquals(new ResourceLocation("erosionflow", "acidic_fluids"), SedimentAPI.ACIDIC_FLUIDS.location());
    }

    @Test
    public void cementingFluids_apuntaAlTagEsperado() {
        assertEquals(Registries.FLUID, SedimentAPI.CEMENTING_FLUIDS.registry());
        assertEquals(new ResourceLocation("erosionflow", "cementing_fluids"), SedimentAPI.CEMENTING_FLUIDS.location());
    }

    @Test
    public void tags_sonDistintos() {
        assertNotEquals(SedimentAPI.ACIDIC_FLUIDS.location(), SedimentAPI.CEMENTING_FLUIDS.location());
    }

    @Test
    public void aguaSinTags_noEsAcidaNiCementante() {
        Holder<Fluid> agua = Fluids.WATER.builtInRegistryHolder();

        assertFalse(SedimentAPI.isAcidic(agua));
        assertFalse(SedimentAPI.isCementing(agua));
    }

    @Test
    public void lavaSinTags_noEsAcidaNiCementante() {
        Holder<Fluid> lava = Fluids.LAVA.builtInRegistryHolder();

        assertFalse(SedimentAPI.isAcidic(lava));
        assertFalse(SedimentAPI.isCementing(lava));
    }

    @Test
    public void fluidState_aguaSinTags_noEsAcidaNiCementante() {
        assertFalse(SedimentAPI.isAcidic(Fluids.WATER.defaultFluidState()));
        assertFalse(SedimentAPI.isCementing(Fluids.WATER.defaultFluidState()));
    }

    @Test
    public void fluidState_lavaSinTags_noEsAcidaNiCementante() {
        assertFalse(SedimentAPI.isAcidic(Fluids.LAVA.defaultFluidState()));
        assertFalse(SedimentAPI.isCementing(Fluids.LAVA.defaultFluidState()));
    }

    @Test
    public void fluidState_vacio_noEsAcidoNiCementante() {
        assertFalse(SedimentAPI.isAcidic(Fluids.EMPTY.defaultFluidState()));
        assertFalse(SedimentAPI.isCementing(Fluids.EMPTY.defaultFluidState()));
    }
}
