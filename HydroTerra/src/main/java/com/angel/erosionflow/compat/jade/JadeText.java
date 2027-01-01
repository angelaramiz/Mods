package com.angel.erosionflow.compat.jade;

import com.angel.erosionflow.atmos.AtmosGas;
import com.angel.erosionflow.atmos.AtmosphereSim;
import com.angel.erosionflow.atmos.Emisiones;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Component;

/**
 * Textos del tooltip de Jade. Puro (sin clases Jade ni mundo): testeable
 * sin juego. El proveedor {@code AirTooltip} solo los cuelga del tooltip.
 */
public final class JadeText {
    private JadeText() {}

    public static Component gasName(AtmosGas gas) {
        return Component.translatable("gas.erosionflow." + gas.name().toLowerCase());
    }

    public static Component layers(AtmosGas gas, int layers) {
        return Component.translatable("jade.erosionflow.layers", gasName(gas), layers);
    }

    /** Charco ácido: "Ácido: 5/8" (misma escala de capas que los gases). */
    public static Component acidLayers(int layers) {
        return Component.translatable("jade.erosionflow.acid_layers", layers);
    }

    public static Component concentration(AtmosGas gas, int level) {
        return Component.translatable("jade.erosionflow.concentration", gasName(gas), level);
    }

    public static Component emits(AtmosGas gas) {
        return Component.translatable("jade.erosionflow.emits", gasName(gas));
    }

    /**
     * Línea de calidad del aire con los 9 gases (H6-F1: incluye CO y polvo),
     * o null en aire limpio.
     */
    public static Component airLine(int[] levels) {
        int tier = AtmosphereSim.chunkTier(levels);
        if (tier == 0) return null;
        return Component.translatable("jade.erosionflow.air",
                levels.length > AtmosGas.CO2.index ? levels[AtmosGas.CO2.index] : 0,
                levels.length > AtmosGas.CH4.index ? levels[AtmosGas.CH4.index] : 0,
                levels.length > AtmosGas.N2O.index ? levels[AtmosGas.N2O.index] : 0,
                levels.length > AtmosGas.SO2.index ? levels[AtmosGas.SO2.index] : 0,
                levels.length > AtmosGas.HFC.index ? levels[AtmosGas.HFC.index] : 0,
                levels.length > AtmosGas.SF6.index ? levels[AtmosGas.SF6.index] : 0,
                levels.length > AtmosGas.STEAM.index ? levels[AtmosGas.STEAM.index] : 0,
                levels.length > AtmosGas.CO.index ? levels[AtmosGas.CO.index] : 0,
                levels.length > AtmosGas.DUST.index ? levels[AtmosGas.DUST.index] : 0,
                tier);
    }

    /** Emisiones de un emisor activo: «CO2 18, SO2 5, CO 3, polvo 6». */
    public static Component emitsRates(Emisiones.Tasa tasa) {
        MutableComponent mezcla = Component.empty();
        boolean primero = true;
        for (AtmosGas gas : AtmosGas.values()) {
            int v = tasa.get(gas);
            if (v <= 0) continue;
            if (!primero) mezcla.append(Component.literal(", "));
            primero = false;
            mezcla.append(Component.translatable("jade.erosionflow.emits_pair", gasName(gas), v));
        }
        Component texto = primero ? Component.translatable("jade.erosionflow.air_clean") : mezcla;
        return Component.translatable("jade.erosionflow.emits_rates", texto);
    }

    /** Estado de la máquina: formada con su tier, o sin formar. */
    public static Component machineStatus(boolean formed, int tier) {
        return formed
                ? Component.translatable("jade.erosionflow.formed", tier)
                : Component.translatable("jade.erosionflow.notformed");
    }

    /** Motivo del fallo de formación (lo informa el validador geométrico). */
    public static Component notFormedReason(String reason) {
        return Component.translatable("jade.erosionflow.notformed_reason", reason);
    }

    /** Línea neutra cuando hay cocción pero aún no llegó el detalle. */
    public static Component working() {
        return Component.translatable("jade.erosionflow.working");
    }

    /** Tipo de máquina según su módulo central (p. ej. trituración). */
    public static Component moduleName(String modulePath) {
        return Component.translatable("jade.erosionflow.module." + modulePath);
    }

    /** Nivel de la estructura: basic (3) o mid (5). Null si no aplica. */
    public static Component machineLevel(int size) {
        if (size == 5) return Component.translatable("jade.erosionflow.level_mid");
        if (size == 3) return Component.translatable("jade.erosionflow.level_basic");
        return null;
    }

    /** Progreso de la cocción con el verbo del módulo: resultado + %. */
    public static Component moduleProgress(String modulePath, Component result, int percent) {
        return Component.translatable("jade.erosionflow.verb." + modulePath, result, percent);
    }

    /** H6-F3: altura de la chimenea y aviso de salida obstruida. */
    public static Component chimneyHeight(int altitud) {
        return Component.translatable("jade.erosionflow.chimenea", altitud);
    }

    public static Component chimneyObstructed() {
        return Component.translatable("jade.erosionflow.chimenea_obstruida");
    }

    /** H6-F3: estado del filtro (carga/capacidad) y aviso de lleno. */
    public static Component filterStatus(int carga, int capacidad, boolean lleno) {
        return Component.translatable(lleno ? "jade.erosionflow.filtro_lleno_line" : "jade.erosionflow.filtro",
                carga, capacidad);
    }

    public static Component filterFull() {
        return Component.translatable("jade.erosionflow.filtro_lleno");
    }

    /** Limpieza de la bomba de aire: gas + nivel restante en el chunk. */
    public static Component scrubLine(Component gas, int level) {
        return Component.translatable("jade.erosionflow.scrub", gas, level);
    }

    /** Bomba de aire sin nada que limpiar. */
    public static Component airClean() {
        return Component.translatable("jade.erosionflow.air_clean");
    }

    /** Caldera en ciclo: segundos restantes de vapor. */
    public static Component burning(int secondsLeft) {
        return Component.translatable("jade.erosionflow.burning", secondsLeft);
    }

    /** Mantenimiento: 1 lingote al embudo. */
    public static Component maintenance() {
        return Component.translatable("jade.erosionflow.maintenance");
    }

    /** Mantenimiento de la bomba: clic con lingote en mano. */
    public static Component maintenanceHand() {
        return Component.translatable("jade.erosionflow.maintenance_hand");
    }

    /** Ferretería oxidada: mitad de caudal hasta limpiarla a mano. */
    public static Component rusted() {
        return Component.translatable("jade.erosionflow.rusted");
    }

    /** Nivel del tanque: "Agua: 1000/3000 mb". */
    public static Component tankLine(Component fluid, int amount, int capacity) {
        return Component.translatable("jade.erosionflow.tank", fluid, amount, capacity);
    }

    /** Tanque vacío: "Vacío: 0/3000 mb". */
    public static Component tankEmpty(int capacity) {
        return Component.translatable("jade.erosionflow.tank_empty", capacity);
    }
}
