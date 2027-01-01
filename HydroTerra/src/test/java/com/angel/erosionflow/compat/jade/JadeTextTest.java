package com.angel.erosionflow.compat.jade;

import com.angel.erosionflow.atmos.AtmosGas;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.Test;

import static org.junit.Assert.*;

public class JadeTextTest {

    private static String keyOf(Component c) {
        assertTrue(c.getContents() instanceof TranslatableContents);
        return ((TranslatableContents) c.getContents()).getKey();
    }

    @Test
    public void airLine_aireLimpio_null() {
        assertNull(JadeText.airLine(new int[AtmosGas.values().length]));
    }

    @Test
    public void airLine_contaminado_claveYArgs() {
        int[] v = new int[AtmosGas.values().length];
        v[AtmosGas.CO2.index] = 500;
        Component c = JadeText.airLine(v);
        assertNotNull(c);
        assertEquals("jade.erosionflow.air", keyOf(c));
        Object[] args = ((TranslatableContents) c.getContents()).getArgs();
        assertEquals(500, args[0]);
        assertEquals(1, args[9]); // H6-F1: CO y polvo añaden dos args; el tier pasa al índice 9
    }

    @Test
    public void layers_claveCorrecta() {
        assertEquals("jade.erosionflow.layers", keyOf(JadeText.layers(AtmosGas.CO2, 5)));
    }

    @Test
    public void acidLayers_claveCorrecta() {
        assertEquals("jade.erosionflow.acid_layers", keyOf(JadeText.acidLayers(5)));
    }

    @Test
    public void concentration_claveCorrecta() {
        assertEquals("jade.erosionflow.concentration", keyOf(JadeText.concentration(AtmosGas.HFC, 3)));
    }

    @Test
    public void emits_claveCorrecta() {
        assertEquals("jade.erosionflow.emits", keyOf(JadeText.emits(AtmosGas.SO2)));
    }

    @Test
    public void gasName_clavePorGas() {
        assertEquals("gas.erosionflow.co2", keyOf(JadeText.gasName(AtmosGas.CO2)));
    }

    @Test
    public void machineStatus_formada_claveYTier() {
        Component c = JadeText.machineStatus(true, 2);
        assertEquals("jade.erosionflow.formed", keyOf(c));
        Object[] args = ((TranslatableContents) c.getContents()).getArgs();
        assertEquals(2, args[0]);
    }

    @Test
    public void machineStatus_sinFormar_clave() {
        assertEquals("jade.erosionflow.notformed", keyOf(JadeText.machineStatus(false, 0)));
    }

    @Test
    public void working_clave() {
        assertEquals("jade.erosionflow.working", keyOf(JadeText.working()));
    }

    @Test
    public void moduleProgress_verboPorModulo() {
        Component c = JadeText.moduleProgress("scaffold_smelter", Component.literal("Vidrio"), 33);
        assertEquals("jade.erosionflow.verb.scaffold_smelter", keyOf(c));
        Object[] args = ((TranslatableContents) c.getContents()).getArgs();
        assertEquals(33, args[1]);
    }

    @Test
    public void moduleProgress_trituradora() {
        assertEquals("jade.erosionflow.verb.scaffold_crusher",
                keyOf(JadeText.moduleProgress("scaffold_crusher", Component.literal("Arena"), 80)));
    }

    @Test
    public void moduleName_clavePorModulo() {
        assertEquals("jade.erosionflow.module.scaffold_crusher",
                keyOf(JadeText.moduleName("scaffold_crusher")));
    }

    @Test
    public void notFormedReason_claveYMotivo() {
        Component c = JadeText.notFormedReason("falta marco en esquina (0,0,0)");
        assertEquals("jade.erosionflow.notformed_reason", keyOf(c));
        Object[] args = ((TranslatableContents) c.getContents()).getArgs();
        assertEquals("falta marco en esquina (0,0,0)", args[0]);
    }

    @Test
    public void machineLevel_basicYMid() {
        assertEquals("jade.erosionflow.level_basic", keyOf(JadeText.machineLevel(3)));
        assertEquals("jade.erosionflow.level_mid", keyOf(JadeText.machineLevel(5)));
    }

    @Test
    public void machineLevel_desconocido_null() {
        assertNull(JadeText.machineLevel(0));
    }

    @Test
    public void tankLine_claveYArgs() {
        Component c = JadeText.tankLine(Component.literal("Agua"), 1000, 3000);
        assertEquals("jade.erosionflow.tank", keyOf(c));
        Object[] args = ((TranslatableContents) c.getContents()).getArgs();
        assertEquals(1000, args[1]);
        assertEquals(3000, args[2]);
    }

    @Test
    public void tankEmpty_claveYCapacidad() {
        Component c = JadeText.tankEmpty(3000);
        assertEquals("jade.erosionflow.tank_empty", keyOf(c));
        Object[] args = ((TranslatableContents) c.getContents()).getArgs();
        assertEquals(3000, args[0]);
    }

    @Test
    public void scrubLine_claveYArgs() {
        Component c = JadeText.scrubLine(JadeText.gasName(AtmosGas.SO2), 1240);
        assertEquals("jade.erosionflow.scrub", keyOf(c));
        Object[] args = ((TranslatableContents) c.getContents()).getArgs();
        assertEquals(1240, args[1]);
    }

    @Test
    public void airClean_claveCorrecta() {
        assertEquals("jade.erosionflow.air_clean", keyOf(JadeText.airClean()));
    }

    @Test
    public void burning_claveYArgs() {
        Component c = JadeText.burning(17);
        assertEquals("jade.erosionflow.burning", keyOf(c));
        Object[] args = ((TranslatableContents) c.getContents()).getArgs();
        assertEquals(17, args[0]);
    }

    @Test
    public void maintenance_clavesCorrectas() {
        assertEquals("jade.erosionflow.maintenance", keyOf(JadeText.maintenance()));
        assertEquals("jade.erosionflow.maintenance_hand", keyOf(JadeText.maintenanceHand()));
    }

    @Test
    public void rusted_claveCorrecta() {
        assertEquals("jade.erosionflow.rusted", keyOf(JadeText.rusted()));
    }
}
