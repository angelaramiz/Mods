package com.angel.erosionflow.cobre;

import net.minecraft.nbt.CompoundTag;

/**
 * Estado puro y serializable de una pila de carbonización (H18-F1):
 * inicio, troncos, si ya está lista y si el humo de esta hornada ya se
 * emitió. Permite probar el ciclo y la persistencia sin mundo.
 */
public final class EstadoPila {
    private long inicioTick = -1L;
    private int troncos = 0;
    private boolean listo = false;
    private boolean humoEmitido = false;

    public long inicioTick() { return inicioTick; }
    public int troncos() { return troncos; }
    public boolean listo() { return listo; }
    public boolean humoEmitido() { return humoEmitido; }

    public void agregarTronco(long ahora) {
        if (troncos <= 0) {
            listo = false;
            humoEmitido = false;
        }
        if (troncos < CarbonizacionLogica.MAX_TRONCOS) troncos++;
        if (inicioTick < 0 && !listo) inicioTick = ahora;
    }

    public double progreso(long ahora, double multiplicador) {
        return progreso(ahora, multiplicador, CarbonizacionLogica.TICKS_BASE);
    }

    public double progreso(long ahora, double multiplicador, int baseTicks) {
        if (listo) return 1.0;
        if (inicioTick < 0) return 0.0;
        return CarbonizacionLogica.progreso(inicioTick, ahora, multiplicador, baseTicks);
    }

    /**
     * Avanza por tiempo transcurrido. Devuelve {@code true} si esta llamada
     * acaba de completar la hornada (para actualizar el bloque).
     */
    public boolean actualizar(long ahora, double multiplicador) {
        return actualizar(ahora, multiplicador, CarbonizacionLogica.TICKS_BASE);
    }

    public boolean actualizar(long ahora, double multiplicador, int baseTicks) {
        if (troncos <= 0) return false;
        if (!listo && CarbonizacionLogica.completa(inicioTick, ahora, multiplicador, baseTicks)) {
            listo = true;
            inicioTick = -1L;
            return true;
        }
        return false;
    }

    /** Reclama la emisión única de humo; solo devuelve {@code true} una vez por hornada. */
    public boolean reclamarEmision() {
        if (!listo || humoEmitido) return false;
        humoEmitido = true;
        return true;
    }

    public void cobrar() {
        inicioTick = -1L;
        troncos = 0;
        listo = false;
        humoEmitido = false;
    }

    public boolean inactivo() {
        return troncos <= 0 && !listo && !humoEmitido;
    }

    public CompoundTag guardar() {
        CompoundTag tag = new CompoundTag();
        if (inactivo()) return tag;
        tag.putLong("InicioTick", inicioTick);
        tag.putInt("Troncos", troncos);
        tag.putBoolean("Listo", listo);
        tag.putBoolean("HumoEmitido", humoEmitido);
        return tag;
    }

    public static EstadoPila cargar(CompoundTag tag) {
        EstadoPila e = new EstadoPila();
        if (tag == null) return e;
        e.inicioTick = tag.contains("InicioTick") ? tag.getLong("InicioTick") : -1L;
        e.troncos = tag.getInt("Troncos");
        e.listo = tag.getBoolean("Listo");
        e.humoEmitido = tag.getBoolean("HumoEmitido");
        return e;
    }
}
