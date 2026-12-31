package com.angel.erosionflow.lith;

import net.minecraft.nbt.CompoundTag;
import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Pruebas de caracterización (TDD-RED) para {@link LithificationChunkStorage}.
 */
public class LithificationChunkStorageTest {

    @Test
    public void nuevoStorage_contadorEnCero() {
        assertEquals(0, new LithificationChunkStorage().get());
    }

    @Test
    public void inc_incrementaDeAUno() {
        LithificationChunkStorage storage = new LithificationChunkStorage();

        storage.inc();

        assertEquals(1, storage.get());
    }

    @Test
    public void inc_multipleLlamadas_acumula() {
        LithificationChunkStorage storage = new LithificationChunkStorage();

        storage.inc();
        storage.inc();
        storage.inc();

        assertEquals(3, storage.get());
    }

    @Test
    public void save_guardaContadorEnTag() {
        LithificationChunkStorage storage = new LithificationChunkStorage();
        storage.inc();
        storage.inc();

        CompoundTag tag = storage.save(new CompoundTag());

        assertEquals(2, tag.getInt("sampleCounter"));
    }

    @Test
    public void save_noMutuaElContador() {
        LithificationChunkStorage storage = new LithificationChunkStorage();
        storage.inc();

        storage.save(new CompoundTag());

        assertEquals(1, storage.get());
    }

    @Test
    public void load_recuperaContadorGuardado() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("sampleCounter", 7);

        LithificationChunkStorage loaded = LithificationChunkStorage.load(tag);

        assertEquals(7, loaded.get());
    }

    @Test
    public void roundtrip_saveLoad_conservaValor() {
        LithificationChunkStorage storage = new LithificationChunkStorage();
        storage.inc();
        storage.inc();
        storage.inc();

        LithificationChunkStorage loaded = LithificationChunkStorage.load(storage.save(new CompoundTag()));

        assertEquals(3, loaded.get());
    }

    @Test
    public void load_tagVacio_contadorEnCero() {
        assertEquals(0, LithificationChunkStorage.load(new CompoundTag()).get());
    }
}
