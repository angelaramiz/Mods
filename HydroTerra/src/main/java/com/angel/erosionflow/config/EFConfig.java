package com.angel.erosionflow.config;

import net.minecraftforge.common.ForgeConfigSpec;

public class EFConfig {
    public static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.IntValue LITH_TICK_INTERVAL;
    public static final ForgeConfigSpec.BooleanValue ENABLE_ATMOSPHERE;
    public static final ForgeConfigSpec.IntValue RISE_MAX_Y;

    static {
        BUILDER.push("erosionflow");
        LITH_TICK_INTERVAL = BUILDER.comment("Intervalo en ticks entre procesos de litificación por chunk")
                .defineInRange("lithificationTickInterval", 20, 1, 1200);
        ENABLE_ATMOSPHERE = BUILDER.comment("Activa la simulación de gases atmosféricos (emisión, difusión, niebla)")
                .define("enableAtmosphere", true);
        RISE_MAX_Y = BUILDER.comment("Altura Y máxima a la que sube el humo antes de disiparse")
                .defineInRange("atmosphereRiseMaxY", 250, -64, 320);
        BUILDER.pop();
        SPEC = BUILDER.build();
    }
}
