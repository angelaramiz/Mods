package com.angel.erosionflow.atmos;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import org.junit.Test;

import static org.junit.Assert.*;

public class AtmosphereStorageTest {

    @Test
    public void add_acumulaConTope() {
        AtmosphereStorage storage = new AtmosphereStorage();
        ChunkPos pos = new ChunkPos(1, 2);

        storage.add(pos, AtmosGas.CO2, 100);
        storage.add(pos, AtmosGas.CO2, AtmosphereSim.CAP);

        assertEquals(AtmosphereSim.CAP, storage.copyOf(pos)[AtmosGas.CO2.index]);
        assertEquals(0, storage.copyOf(pos)[AtmosGas.SO2.index]);
    }

    @Test
    public void shift_restaSinBajarDeCero() {
        AtmosphereStorage storage = new AtmosphereStorage();
        ChunkPos pos = new ChunkPos(0, 0);
        storage.add(pos, AtmosGas.HFC, 10);

        storage.shift(pos, AtmosGas.HFC, -30);

        assertEquals(0, storage.copyOf(pos)[AtmosGas.HFC.index]);
    }

    @Test
    public void hasAny_detectaAireLimpio() {
        AtmosphereStorage storage = new AtmosphereStorage();
        ChunkPos pos = new ChunkPos(3, 3);

        assertFalse(storage.hasAny(pos));
        storage.add(pos, AtmosGas.SO2, 5);
        assertTrue(storage.hasAny(pos));
    }

    @Test
    public void roundtrip_saveLoad_conservaNiveles() {
        AtmosphereStorage storage = new AtmosphereStorage();
        ChunkPos a = new ChunkPos(1, 1);
        ChunkPos b = new ChunkPos(-4, 7);
        storage.add(a, AtmosGas.CO2, 500);
        storage.add(a, AtmosGas.SO2, 1200);
        storage.add(b, AtmosGas.SF6, 42);

        AtmosphereStorage loaded = AtmosphereStorage.load(storage.save(new CompoundTag()));

        assertArrayEquals(storage.copyOf(a), loaded.copyOf(a));
        assertArrayEquals(storage.copyOf(b), loaded.copyOf(b));
        assertTrue(loaded.hasAny(a));
    }

    @Test
    public void migracion_mundosDe4Gases_mapeanALos7() {
        // Era de 4 gases: [humo, sulfuro, polvo, vapor] → humo→CO2,
        // sulfuro→SO2, vapor→vapor; el polvo desaparece.
        int[] old = {700, 300, 900, 250};
        CompoundTag entry = new CompoundTag();
        entry.putInt("x", 5);
        entry.putInt("z", -2);
        entry.putIntArray("v", old);
        CompoundTag tag = new CompoundTag();
        tag.put("chunks", new net.minecraft.nbt.ListTag());
        tag.getList("chunks", 10).add(entry);

        AtmosphereStorage loaded = AtmosphereStorage.load(tag);
        int[] v = loaded.copyOf(new ChunkPos(5, -2));

        assertEquals(AtmosGas.values().length, v.length);
        assertEquals(700, v[AtmosGas.CO2.index]);
        assertEquals(300, v[AtmosGas.SO2.index]);
        assertEquals(250, v[AtmosGas.STEAM.index]);
        assertEquals(0, v[AtmosGas.CH4.index]);
    }

    @Test
    public void migracion_mundosDe7Gases_agregaCerosParaCOyPolvo() {
        // H6-F1: mundo de H3 con 7 gases → 9 gases, mismos índices.
        int[] old = {700, 80, 60, 300, 20, 40, 250};
        CompoundTag entry = new CompoundTag();
        entry.putInt("x", 9);
        entry.putInt("z", 4);
        entry.putIntArray("v", old);
        CompoundTag tag = new CompoundTag();
        tag.put("chunks", new net.minecraft.nbt.ListTag());
        tag.getList("chunks", 10).add(entry);

        AtmosphereStorage loaded = AtmosphereStorage.load(tag);
        int[] v = loaded.copyOf(new ChunkPos(9, 4));

        assertEquals(AtmosGas.values().length, v.length);
        for (int i = 0; i < 7; i++) assertEquals(old[i], v[i]);
        assertEquals(0, v[AtmosGas.CO.index]);
        assertEquals(0, v[AtmosGas.DUST.index]);
    }

    @Test
    public void migracion_mundosDe3Gases_agregaCeros() {
        int[] old = {500, 200, 0};
        CompoundTag entry = new CompoundTag();
        entry.putInt("x", -1);
        entry.putInt("z", 7);
        entry.putIntArray("v", old);
        CompoundTag tag = new CompoundTag();
        tag.put("chunks", new net.minecraft.nbt.ListTag());
        tag.getList("chunks", 10).add(entry);
        int[] v = AtmosphereStorage.load(tag).copyOf(new ChunkPos(-1, 7));
        assertEquals(AtmosGas.values().length, v.length);
        assertEquals(500, v[AtmosGas.CO2.index]);
        assertEquals(200, v[AtmosGas.SO2.index]);
        assertEquals(0, v[AtmosGas.STEAM.index]);
        assertEquals(0, v[AtmosGas.CO.index]);
        assertEquals(0, v[AtmosGas.DUST.index]);
    }

    @Test
    public void save_omiteChunksLimpios() {
        AtmosphereStorage storage = new AtmosphereStorage();

        CompoundTag tag = storage.save(new CompoundTag());

        assertTrue(tag.getList("chunks", 10).isEmpty());
    }

    @Test
    public void set_fijaNivelRecortandoATope() {
        AtmosphereStorage storage = new AtmosphereStorage();
        ChunkPos pos = new ChunkPos(9, 9);

        storage.set(pos, AtmosGas.SO2, 500);
        assertEquals(500, storage.copyOf(pos)[AtmosGas.SO2.index]);

        storage.set(pos, AtmosGas.SO2, 99999);
        assertEquals(AtmosphereSim.CAP, storage.copyOf(pos)[AtmosGas.SO2.index]);

        storage.set(pos, AtmosGas.SO2, 0);
        assertFalse(storage.hasAny(pos));
    }

    @Test
    public void copyOf_devuelveCopia_noAlias() {
        AtmosphereStorage storage = new AtmosphereStorage();
        ChunkPos pos = new ChunkPos(0, 0);
        storage.add(pos, AtmosGas.CO2, 50);

        int[] copy = storage.copyOf(pos);
        copy[AtmosGas.CO2.index] = 9999;

        assertEquals(50, storage.copyOf(pos)[AtmosGas.CO2.index]);
    }
}
