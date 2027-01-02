package com.angel.erosionflow.oxidacion;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/**
 * H3-F20 fix ronda 1: datos de oxidación que el servidor envía a Jade.
 *
 * <p>La oxidación de los bloques vive en {@link OxidacionMundo}, no en el NBT
 * del bloque; por eso {@code TemperaturaJade.appendServerData} debe copiarla
 * al tag de datos del servidor. Este helper puro concentra la regla: solo se
 * escribe la clave {@value #TAG_OXIDACION} cuando la oxidación es finita y
 * mayor que 0 (un bloque limpio o el oro, que nunca oxida, no muestran la
 * línea). Es independiente de que la temperatura sea "interesante": un
 * bloque oxidado y frío también la muestra.</p>
 */
public final class OxidacionJade {

    public static final String TAG_OXIDACION = "Oxidacion";

    private OxidacionJade() {}

    /** {@code true} si la oxidación debe mostrarse en Jade (mayor que 0). */
    public static boolean debeMostrar(double oxidacionPct) {
        return Double.isFinite(oxidacionPct) && oxidacionPct > 0.0;
    }

    /**
     * Escribe (o elimina) la clave de oxidación en el tag de Jade según el
     * porcentaje indicado. Nunca deja una clave con valor 0 o inválido.
     */
    public static void escribir(CompoundTag tag, double oxidacionPct) {
        if (tag == null) return;
        if (debeMostrar(oxidacionPct)) {
            tag.putDouble(TAG_OXIDACION, Oxidacion.limitarPorcentaje(oxidacionPct));
        } else {
            tag.remove(TAG_OXIDACION);
        }
    }

    /**
     * Copia al tag de Jade la oxidación almacenada en {@link OxidacionMundo}
     * para la posición dada. Devuelve el valor consultado (0 si no hay datos).
     */
    public static double escribirDesdeMundo(CompoundTag tag, OxidacionMundo mundo, BlockPos pos) {
        double ox = mundo == null || pos == null ? 0.0 : mundo.oxidacion(pos);
        escribir(tag, ox);
        return ox;
    }

    /**
     * H3-F20 fix ronda 1: valor que debe mostrar el tooltip de Jade.
     *
     * <p>Jade solo invoca los proveedores de datos de servidor cuando el
     * bloque tiene un {@code BlockEntity} registrado; los bloques metálicos
     * simples (hierro, oro, cobre) no lo tienen. Por eso el tooltip usa el
     * tag del servidor si viene con oxidación válida y, si no, el caché
     * cliente {@code ClientOxidacionCache} que se sincroniza cada segundo
     * con {@code OxidacionSync}. Ambos caminos excluyen 0 y valores no
     * finitos (bloque limpio u oro nunca muestran la línea).</p>
     */
    public static double oxidacionParaTooltip(CompoundTag tag, double oxidacionCliente) {
        if (tag != null && tag.contains(TAG_OXIDACION)) {
            double v = tag.getDouble(TAG_OXIDACION);
            if (debeMostrar(v)) return Oxidacion.limitarPorcentaje(v);
        }
        return debeMostrar(oxidacionCliente) ? Oxidacion.limitarPorcentaje(oxidacionCliente) : 0.0;
    }
}
