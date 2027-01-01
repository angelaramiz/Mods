package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.BootstrapTest;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import org.junit.Test;

import static org.junit.Assert.*;

/** H3-F1: persistencia de temperatura en ítem, bloque (BE/MapaCalor) y fluido. */
public class TermicaNBTTest extends BootstrapTest {

    @Test
    public void itemGuardaYRecuperaTemperaturaTrasSerializar() {
        long ahora = 12_345L;
        ItemStack lingote = new ItemStack(Items.IRON_INGOT);
        Termica.escribirTemperaturaItem(lingote, 1500.0, ahora);
        assertTrue(Termica.tieneTemperatura(lingote));
        assertEquals(1500.0, Termica.leerTemperaturaItem(lingote, ahora, 1.0), 1e-6);

        // guardar/cargar como lo hace el mundo
        CompoundTag nbt = lingote.save(new CompoundTag());
        ItemStack cargado = ItemStack.of(nbt);
        assertEquals(1500.0, Termica.leerTemperaturaItem(cargado, ahora, 1.0), 1e-6);

        // el enfriamiento transcurre entre guardar y consultar
        double a60s = Termica.leerTemperaturaItem(cargado, ahora + 1200, 1.0);
        Material hierro = Materiales.porId("iron").orElseThrow();
        double tau = ModeloTemperatura.tauTicks(hierro, 144, 1.0);
        assertEquals(ModeloTemperatura.enfriar(1500.0, 20.0, 1200, tau), a60s, 1e-6);

        // al volver al ambiente se limpia el NBT y vuelve a apilarse
        ItemStack frio = new ItemStack(Items.IRON_INGOT);
        Termica.escribirTemperaturaItem(lingote, 20.0, ahora);
        assertFalse(Termica.tieneTemperatura(lingote));
        assertNull("CompoundTag vacío eliminado para apilar", lingote.getTag());
        assertTrue(ItemStack.isSameItemSameTags(lingote, frio));
        assertEquals(20.0, Termica.leerTemperaturaItem(lingote, ahora, 1.0), 1e-6);

        // actualizar hasta ambiente también limpia
        ItemStack otro = new ItemStack(Items.IRON_INGOT);
        Termica.escribirTemperaturaItem(otro, 60.0, 0L);
        double t = Termica.actualizarTemperaturaItem(otro, 200_000L, 1.0);
        assertEquals(20.0, t, 1e-6);
        assertNull(otro.getTag());
    }

    @Test
    public void fluidoConservaTemperaturaEnSuNbt() {
        long ahora = 500L;
        FluidStack agua = new FluidStack(Fluids.WATER, 1000);
        Termica.escribirTemperaturaFluido(agua, 1200.0, ahora);
        assertTrue(Termica.tieneTemperatura(agua));
        assertEquals(1200.0, Termica.leerTemperaturaFluido(agua, ahora, 1.0), 1e-6);

        CompoundTag nbt = agua.writeToNBT(new CompoundTag());
        FluidStack cargado = FluidStack.loadFluidStackFromNBT(nbt);
        assertEquals(Fluids.WATER, cargado.getFluid());
        assertEquals(1000, cargado.getAmount());
        assertEquals(1200.0, Termica.leerTemperaturaFluido(cargado, ahora, 1.0), 1e-6);
        // conserva tags ajenos
        agua.getOrCreateTag().putString("ajeno", "x");
        Termica.escribirTemperaturaFluido(agua, 1200.0, ahora);
        assertEquals("x", agua.getTag().getString("ajeno"));
        Termica.quitarTemperaturaFluido(agua);
        assertFalse(Termica.tieneTemperatura(agua));
        assertEquals("x", agua.getTag().getString("ajeno"));
        // copia con temperatura no muta el original
        FluidStack copia = Termica.conTemperatura(agua, 900.0, ahora);
        assertEquals(900.0, Termica.leerTemperaturaFluido(copia, ahora, 1.0), 1e-6);
        assertFalse(Termica.tieneTemperatura(agua));
    }

    @Test
    public void blockEntityGuardaYRecuperaTemperaturaEnNbt() {
        long ahora = 2_000L;
        DatosTermicos datos = new DatosTermicos();
        datos.fijar(800.0, ahora);
        CompoundTag tag = new CompoundTag();
        datos.escribirNBT(tag);
        assertEquals(800.0, tag.getDouble(DatosTermicos.TAG_TEMP), 1e-6);
        assertEquals(ahora, tag.getLong(DatosTermicos.TAG_TICK));

        DatosTermicos cargados = new DatosTermicos();
        cargados.leerNBT(tag);
        assertTrue(cargados.presente());
        assertEquals(800.0, cargados.temperaturaCruda(), 1e-6);
        // al fijar ambiente se limpia del NBT del BE
        cargados.fijar(20.0, ahora);
        CompoundTag limpio = new CompoundTag();
        cargados.escribirNBT(limpio);
        assertFalse(limpio.contains(DatosTermicos.TAG_TEMP));
    }

    @Test
    public void mapaCalorGuardaSoloBloquesActivosYPersiste() {
        MapaCalor mapa = new MapaCalor();
        BlockPos caliente = new BlockPos(10, 64, -5);
        BlockPos frio = new BlockPos(11, 64, -5);
        long ahora = 100L;
        mapa.setTemperatura(caliente, 900.0, ahora, "iron", 1296.0);
        mapa.setTemperatura(frio, 20.0, ahora, "iron", 1296.0);
        assertEquals(1, mapa.tamano());
        assertTrue(mapa.contiene(caliente));
        assertFalse("el bloque frío no se guarda", mapa.contiene(frio));
        assertEquals(1, mapa.posicionesEnChunk(new net.minecraft.world.level.ChunkPos(0, -1)).size());
        assertEquals(900.0, mapa.getTemperatura(caliente, ahora, 1.0), 1e-6);
        // al enfriarse se elimina del registro activo
        double tras = mapa.getTemperatura(caliente, ahora + 1_000_000L, 1.0);
        assertEquals(20.0, tras, 1e-6);
        mapa.refrescar(ahora + 1_000_000L, 1.0);
        assertEquals(0, mapa.tamano());

        // persistencia
        MapaCalor mapa2 = new MapaCalor();
        mapa2.setTemperatura(caliente, 900.0, ahora, "iron", 1296.0);
        CompoundTag tag = mapa2.save(new CompoundTag());
        MapaCalor cargado = MapaCalor.load(tag);
        assertEquals(1, cargado.tamano());
        assertEquals(900.0, cargado.getTemperatura(caliente, ahora, 1.0), 1e-6);
        assertEquals("iron", cargado.entradas().get(caliente.asLong()).materialId);
    }
}
