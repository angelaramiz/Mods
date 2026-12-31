package com.angel.erosionflow.blocks;

import com.angel.erosionflow.BootstrapTest;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import org.junit.Test;

import java.lang.reflect.Field;

import static org.junit.Assert.*;

/**
 * El humo es intangible (espejo AdPother): sin asfixia ni bloqueo de vista.
 *
 * <p>Los bloques no se pueden instanciar en tests (el registro congelado
 * del bootstrap lo prohíbe), así que se verifican los predicados de las
 * propiedades canónicas que usa el registro. La colisión vacía
 * ({@code getCollisionShape}) se verifica en juego.</p>
 */
public class SmogIntangibilityTest extends BootstrapTest {

    private static BlockBehaviour.StatePredicate predicateOf(
            BlockBehaviour.Properties props, String field) throws Exception {
        Field f = BlockBehaviour.Properties.class.getDeclaredField(field);
        f.setAccessible(true);
        return (BlockBehaviour.StatePredicate) f.get(props);
    }

    @Test
    public void capas_noAsfixianNiBloqueanVista() throws Exception {
        BlockBehaviour.Properties props = SmogLayerBlock.props(MapColor.COLOR_GRAY);
        assertFalse(predicateOf(props, "isSuffocating").test(null, null, null));
        assertFalse(predicateOf(props, "isViewBlocking").test(null, null, null));
    }

    @Test
    public void concentracion_noAsfixiaNiBloqueaVista() throws Exception {
        BlockBehaviour.Properties props = GasConcentrationBlock.props(MapColor.COLOR_GRAY);
        assertFalse(predicateOf(props, "isSuffocating").test(null, null, null));
        assertFalse(predicateOf(props, "isViewBlocking").test(null, null, null));
    }
}
