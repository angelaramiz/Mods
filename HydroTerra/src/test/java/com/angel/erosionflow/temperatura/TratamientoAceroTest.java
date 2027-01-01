package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.BootstrapTest;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.Test;

import static org.junit.Assert.*;

/** H3-F8: temple, revenido, secuencias inválidas y persistencia. */
public class TratamientoAceroTest extends BootstrapTest {

    @Test
    public void templeValidoSoloEnRangoDeAgua() {
        var t = TratamientoAcero.Tratamiento.NINGUNO;
        assertEquals(TratamientoAcero.Tratamiento.TEMPLADO,
                TratamientoAcero.templar("steel", 850, t));
        assertEquals(TratamientoAcero.Tratamiento.TEMPLADO,
                TratamientoAcero.templar("steel", 800, t));
        assertEquals(TratamientoAcero.Tratamiento.TEMPLADO,
                TratamientoAcero.templar("steel", 900, t));
        // fuera de rango queda sin tratar
        assertEquals(TratamientoAcero.Tratamiento.NINGUNO,
                TratamientoAcero.templar("steel", 799, t));
        assertEquals(TratamientoAcero.Tratamiento.NINGUNO,
                TratamientoAcero.templar("steel", 901, t));
        // otro metal no se templa
        assertEquals(TratamientoAcero.Tratamiento.NINGUNO,
                TratamientoAcero.templar("iron", 850, t));
    }

    @Test
    public void revenidoValidoSoloDesdeTempladoYRango200a400() {
        var templado = TratamientoAcero.Tratamiento.TEMPLADO;
        assertEquals(TratamientoAcero.Tratamiento.REVENIDO,
                TratamientoAcero.recalentar("steel", 20, 300, templado));
        assertEquals(TratamientoAcero.Tratamiento.REVENIDO,
                TratamientoAcero.recalentar("steel", 100, 200, templado));
        assertEquals(TratamientoAcero.Tratamiento.REVENIDO,
                TratamientoAcero.recalentar("steel", 100, 400, templado));
        // secuencias inválidas
        assertEquals(templado, TratamientoAcero.recalentar("steel", 20, 150, templado));
        assertEquals(templado, TratamientoAcero.recalentar("steel", 20, 401, templado));
        // desde sin tratar no aparece revenido
        assertEquals(TratamientoAcero.Tratamiento.NINGUNO,
                TratamientoAcero.recalentar("steel", 20, 300, TratamientoAcero.Tratamiento.NINGUNO));
        // enfriar (no recalentar) no da revenido
        assertEquals(templado, TratamientoAcero.recalentar("steel", 850, 300, templado));
        // recalentar demasiado elimina el tratamiento
        assertEquals(TratamientoAcero.Tratamiento.NINGUNO,
                TratamientoAcero.recalentar("steel", 20, 950, templado));
        assertEquals(TratamientoAcero.Tratamiento.NINGUNO,
                TratamientoAcero.recalentar("steel", 20, 950, TratamientoAcero.Tratamiento.REVENIDO));
        // volver a templar un revenido a 850 -> templado
        assertEquals(TratamientoAcero.Tratamiento.TEMPLADO,
                TratamientoAcero.templar("steel", 850, TratamientoAcero.Tratamiento.REVENIDO));
    }

    @Test
    public void efectosConcretosDeDanioYDurabilidad() {
        assertEquals(0.0, TratamientoAcero.danioExtra(TratamientoAcero.Tratamiento.NINGUNO), 1e-9);
        assertEquals(2.0, TratamientoAcero.danioExtra(TratamientoAcero.Tratamiento.TEMPLADO), 1e-9);
        assertEquals(1.0, TratamientoAcero.danioExtra(TratamientoAcero.Tratamiento.REVENIDO), 1e-9);
        assertTrue(TratamientoAcero.multiplicadorDurabilidad(TratamientoAcero.Tratamiento.TEMPLADO) < 1.0);
        assertTrue(TratamientoAcero.multiplicadorDurabilidad(TratamientoAcero.Tratamiento.REVENIDO) > 1.0);
        assertEquals("tratamiento.erosionflow.templado",
                TratamientoAcero.Tratamiento.TEMPLADO.translationKey());
    }

    @Test
    public void tratamientoSeGuardaEnNbtYSeLimpiaAlQuitarlo() {
        ItemStack espada = new ItemStack(Items.IRON_SWORD);
        TratamientoAcero.escribir(espada, TratamientoAcero.Tratamiento.TEMPLADO);
        assertEquals(TratamientoAcero.Tratamiento.TEMPLADO, TratamientoAcero.leer(espada));
        CompoundTag nbt = espada.save(new CompoundTag());
        ItemStack cargada = ItemStack.of(nbt);
        assertEquals(TratamientoAcero.Tratamiento.TEMPLADO, TratamientoAcero.leer(cargada));
        TratamientoAcero.escribir(cargada, TratamientoAcero.Tratamiento.REVENIDO);
        assertEquals(TratamientoAcero.Tratamiento.REVENIDO, TratamientoAcero.leer(cargada));
        TratamientoAcero.escribir(cargada, TratamientoAcero.Tratamiento.NINGUNO);
        assertFalse("clave de tratamiento eliminada del NBT",
                cargada.hasTag() && cargada.getTag().contains(TratamientoAcero.TAG));
        assertEquals(TratamientoAcero.Tratamiento.NINGUNO, TratamientoAcero.leer(cargada));
    }
}
