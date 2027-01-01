package com.angel.erosionflow.temperatura;

import net.minecraft.nbt.CompoundTag;

/**
 * Datos crudos de temperatura almacenados en NBT (H3-F1): muestra (°C) y
 * tick de juego en que se tomó. La temperatura actual se calcula al
 * consultarla con {@link ModeloTemperatura}; si vuelve al ambiente los datos
 * se eliminan del NBT para que los objetos vuelvan a apilares.
 */
public final class DatosTermicos {
    public static final String TAG_TEMP = "efTempC";
    public static final String TAG_TICK = "efTempTick";

    private double temperaturaC = ModeloTemperatura.AMBIENTE_C;
    private long tick;
    private boolean presente;

    public boolean presente() {
        return presente;
    }

    public double temperaturaCruda() {
        return temperaturaC;
    }

    public long tick() {
        return tick;
    }

    /** Fija la muestra; si es ambiente limpia los datos. */
    public void fijar(double tempC, long ahora) {
        if (!Double.isFinite(tempC)) tempC = ModeloTemperatura.AMBIENTE_C;
        if (tempC < ModeloTemperatura.AMBIENTE_C) tempC = ModeloTemperatura.AMBIENTE_C;
        if (ModeloTemperatura.esAmbiente(tempC)) {
            limpiar();
            return;
        }
        this.temperaturaC = tempC;
        this.tick = ahora;
        this.presente = true;
    }

    public void limpiar() {
        temperaturaC = ModeloTemperatura.AMBIENTE_C;
        tick = 0;
        presente = false;
    }

    public void leerNBT(CompoundTag tag) {
        if (tag == null || !tag.contains(TAG_TEMP)) {
            limpiar();
            return;
        }
        double t = tag.getDouble(TAG_TEMP);
        if (!Double.isFinite(t) || ModeloTemperatura.esAmbiente(t)) {
            limpiar();
            return;
        }
        this.temperaturaC = t;
        this.tick = tag.getLong(TAG_TICK);
        this.presente = true;
    }

    public void escribirNBT(CompoundTag tag) {
        if (tag == null) return;
        if (!presente || ModeloTemperatura.esAmbiente(temperaturaC)) {
            tag.remove(TAG_TEMP);
            tag.remove(TAG_TICK);
            return;
        }
        tag.putDouble(TAG_TEMP, temperaturaC);
        tag.putLong(TAG_TICK, tick);
    }
}
