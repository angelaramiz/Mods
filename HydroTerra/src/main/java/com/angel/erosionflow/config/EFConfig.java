package com.angel.erosionflow.config;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Configuración de ErosionFlow. Valores térmicos de H3-F1: el multiplicador
 * global de tiempo (2 = procesos térmicos al doble de velocidad, es decir, la
 * mitad de duración) y los valores por defecto del motor.
 */
public class EFConfig {
    public static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.IntValue LITH_TICK_INTERVAL;
    public static final ForgeConfigSpec.BooleanValue ENABLE_ATMOSPHERE;
    public static final ForgeConfigSpec.IntValue RISE_MAX_Y;

    // ---- H3-F1: motor de temperatura ----
    /** 2 = procesos térmicos al doble de velocidad (duración / 2). */
    public static final ForgeConfigSpec.DoubleValue MULTIPLICADOR_TIEMPO;

    static {
        BUILDER.push("erosionflow");
        LITH_TICK_INTERVAL = BUILDER.comment("Intervalo en ticks entre procesos de litificación por chunk")
                .defineInRange("lithificationTickInterval", 20, 1, 1200);
        ENABLE_ATMOSPHERE = BUILDER.comment("Activa la simulación de gases atmosféricos (emisión, difusión, niebla)")
                .define("enableAtmosphere", true);
        RISE_MAX_Y = BUILDER.comment("Altura Y máxima a la que sube el humo antes de disiparse")
                .defineInRange("atmosphereRiseMaxY", 250, -64, 320);
        MULTIPLICADOR_TIEMPO = BUILDER
                .comment("Multiplicador global de tiempo térmico (H3). 1 = tiempo real normal;",
                        "2 = procesos de calentamiento/enfriamiento al doble de velocidad (mitad de duración).",
                        "Siempre > 0; valores inválidos se normalizan a 1.")
                .defineInRange("multiplicadorTiempo", 1.0, 0.01, 1000.0);
        BUILDER.pop();
        SPEC = BUILDER.build();
    }

    /** Multiplicador global de tiempo activo, saneado (nunca <= 0, nunca NaN). */
    public static double velocidadTermica() {
        try {
            return com.angel.erosionflow.temperatura.ModeloTemperatura.velocidadSegura(
                    MULTIPLICADOR_TIEMPO.get());
        } catch (RuntimeException sinConfigCargada) {
            return 1.0;
        }
    }
}
