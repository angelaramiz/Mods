package com.angel.erosionflow.cobre;

import java.util.ArrayList;
import java.util.List;

/**
 * Modelo puro e inmutable de una estructura de marcos (H18-F5). Se define:
 * <ul>
 *   <li><b>Marcos</b>: bloques de marco conectados (6 vecinos).</li>
 *   <li><b>Carga</b>: bloques no vacíos apilados directamente sobre cada
 *       columna de marcos (hasta el primer hueco); los bloques laterales
 *       sueltos no cuentan y el controlador no cuenta.</li>
 *   <li><b>Altura</b>: de la Y mínima de los marcos a la Y máxima de todo lo
 *       que forma la estructura (marcos + carga), en bloques.</li>
 *   <li><b>Carga total</b>: número de marcos + bloques de carga.</li>
 * </ul>
 */
public final class EstructuraMarco {
    public record Pos(int x, int y, int z) {}

    public record Marco(int x, int y, int z, TierMarco tier) {
        public Pos pos() { return new Pos(x, y, z); }
    }

    private final List<Marco> marcos;
    private final List<Pos> carga;

    public EstructuraMarco(List<Marco> marcos, List<Pos> carga) {
        this.marcos = List.copyOf(marcos == null ? List.of() : marcos);
        this.carga = List.copyOf(carga == null ? List.of() : carga);
    }

    public static EstructuraMarco vacia() {
        return new EstructuraMarco(List.of(), List.of());
    }

    public List<Marco> marcos() { return marcos; }
    public List<Pos> carga() { return carga; }

    public int minY() {
        int m = Integer.MAX_VALUE;
        for (Marco mar : marcos) m = Math.min(m, mar.y());
        return m;
    }

    public int maxY() {
        int m = Integer.MIN_VALUE;
        for (Marco mar : marcos) m = Math.max(m, mar.y());
        for (Pos p : carga) m = Math.max(m, p.y());
        return m;
    }

    /** Altura en bloques; 0 si no hay marcos. */
    public int altura() {
        if (marcos.isEmpty()) return 0;
        return maxY() - minY() + 1;
    }

    public int cargaTotal() {
        return marcos.size() + carga.size();
    }

    /** Tier más bajo de los marcos, o null si no hay marcos. */
    public TierMarco tierEfectivo() {
        TierMarco masBajo = null;
        for (Marco m : marcos) {
            if (m.tier() == null) continue;
            if (masBajo == null || m.tier().ordinal() < masBajo.ordinal()) masBajo = m.tier();
        }
        return masBajo;
    }

    public List<TierMarco> tiers() {
        List<TierMarco> out = new ArrayList<>();
        for (Marco m : marcos) if (m.tier() != null) out.add(m.tier());
        return out;
    }
}
