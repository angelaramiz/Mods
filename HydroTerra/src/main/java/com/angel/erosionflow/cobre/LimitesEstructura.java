package com.angel.erosionflow.cobre;

import com.angel.erosionflow.config.EFConfig;

import java.util.Collection;

/**
 * Límites estructurales por tier de marco (H18-F5). El cobre usa valores
 * configurables (10 de altura, 64 bloques de carga y 300 °C por defecto); la
 * madera es el dato mínimo de la API para probar estructuras mixtas hasta
 * que H7-F7/H2 la implementen. En una estructura con marcos de distintos
 * tiers se aplican los límites del tier más bajo.
 */
public record LimitesEstructura(TierMarco tier, int alturaMax, int cargaMax, double tempMaxC) {
    public static final int MADERA_ALTURA_MAX = 6;
    public static final int MADERA_CARGA_MAX = 24;
    public static final double MADERA_TEMP_MAX_C = 150.0;
    public static final int COBRE_ALTURA_DEFECTO = 10;
    public static final int COBRE_CARGA_DEFECTO = 64;
    public static final double COBRE_TEMP_DEFECTO = 300.0;

    public static LimitesEstructura paraTier(TierMarco tier) {
        if (tier == TierMarco.MADERA) {
            return new LimitesEstructura(TierMarco.MADERA, MADERA_ALTURA_MAX, MADERA_CARGA_MAX, MADERA_TEMP_MAX_C);
        }
        int altura = COBRE_ALTURA_DEFECTO, carga = COBRE_CARGA_DEFECTO;
        double temp = COBRE_TEMP_DEFECTO;
        try {
            altura = Math.max(1, EFConfig.MARCO_ALTURA_MAX.get());
            carga = Math.max(1, EFConfig.MARCO_CARGA_MAX.get());
            temp = Math.max(1.0, EFConfig.MARCO_TEMP_MAX_C.get());
        } catch (RuntimeException | LinkageError sinConfig) {
            // valores por defecto de la especificación
        }
        return new LimitesEstructura(TierMarco.COBRE, altura, carga, temp);
    }

    /** Tier más bajo presente y sus límites; null si no hay marcos. */
    public static LimitesEstructura combinar(Collection<TierMarco> tiers) {
        if (tiers == null || tiers.isEmpty()) return null;
        TierMarco masBajo = null;
        for (TierMarco t : tiers) {
            if (t == null) continue;
            if (masBajo == null || t.ordinal() < masBajo.ordinal()) masBajo = t;
        }
        return masBajo == null ? null : paraTier(masBajo);
    }
}
