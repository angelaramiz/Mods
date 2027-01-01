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

    // ---- H3-F3: fuentes de calor, lava y aislamiento refractario ----
    public static final ForgeConfigSpec.IntValue FUELLE_DURACION_TICKS;
    public static final ForgeConfigSpec.DoubleValue FUENTE_FOGATA_C;
    public static final ForgeConfigSpec.DoubleValue FUENTE_CARBON_VEGETAL_C;
    public static final ForgeConfigSpec.DoubleValue FUENTE_CARBON_VEGETAL_FUELLE_C;
    public static final ForgeConfigSpec.DoubleValue FUENTE_CARBON_MINERAL_C;
    public static final ForgeConfigSpec.DoubleValue FUENTE_CARBON_MINERAL_FUELLE_C;
    public static final ForgeConfigSpec.DoubleValue FUENTE_COQUE_C;
    public static final ForgeConfigSpec.DoubleValue FUENTE_COQUE_AIRE_FORZADO_C;
    public static final ForgeConfigSpec.DoubleValue LAVA_TEMP_SUPERFICIE_C;
    public static final ForgeConfigSpec.DoubleValue LAVA_TEMP_BEDROCK_C;
    public static final ForgeConfigSpec.IntValue LAVA_ALTURA_SUPERFICIE;
    public static final ForgeConfigSpec.IntValue LAVA_ALTURA_BEDROCK;
    public static final ForgeConfigSpec.DoubleValue LAVA_EXPONENTE;
    public static final ForgeConfigSpec.DoubleValue AISLAMIENTO_NIVEL1_USO_C;
    public static final ForgeConfigSpec.DoubleValue AISLAMIENTO_NIVEL2_USO_C;
    public static final ForgeConfigSpec.DoubleValue AISLAMIENTO_NIVEL3_USO_C;
    public static final ForgeConfigSpec.DoubleValue AISLAMIENTO_PERDIDA_SIN;
    public static final ForgeConfigSpec.DoubleValue AISLAMIENTO_PERDIDA_NIVEL1;
    public static final ForgeConfigSpec.DoubleValue AISLAMIENTO_PERDIDA_NIVEL2;
    public static final ForgeConfigSpec.DoubleValue AISLAMIENTO_PERDIDA_NIVEL3;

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
        BUILDER.push("calor");
        FUELLE_DURACION_TICKS = BUILDER.comment("Duración en ticks del aire forzado de un fuelle manual (H3-F3)")
                .defineInRange("fuelleDuracionTicks", 100, 10, 1200);
        FUENTE_FOGATA_C = BUILDER.comment("Temperatura máxima de una fogata encendida (°C, H3-F3)")
                .defineInRange("fuenteFogataC", 600.0, 20.0, 3000.0);
        FUENTE_CARBON_VEGETAL_C = BUILDER.comment("Temperatura máxima del carbón vegetal sin aire forzado (°C)")
                .defineInRange("fuenteCarbonVegetalC", 900.0, 20.0, 3000.0);
        FUENTE_CARBON_VEGETAL_FUELLE_C = BUILDER.comment("Temperatura máxima del carbón vegetal con fuelle (°C)")
                .defineInRange("fuenteCarbonVegetalFuelleC", 1150.0, 20.0, 3000.0);
        FUENTE_CARBON_MINERAL_C = BUILDER.comment("Temperatura máxima del carbón mineral sin aire forzado (°C)")
                .defineInRange("fuenteCarbonMineralC", 1200.0, 20.0, 3000.0);
        FUENTE_CARBON_MINERAL_FUELLE_C = BUILDER.comment("Temperatura máxima del carbón mineral con fuelle (°C)")
                .defineInRange("fuenteCarbonMineralFuelleC", 1350.0, 20.0, 3000.0);
        FUENTE_COQUE_C = BUILDER.comment("Temperatura máxima del coque sin aire forzado (°C)")
                .defineInRange("fuenteCoqueC", 1400.0, 20.0, 3000.0);
        FUENTE_COQUE_AIRE_FORZADO_C = BUILDER.comment("Temperatura máxima del coque con aire forzado (°C)")
                .defineInRange("fuenteCoqueAireForzadoC", 1650.0, 20.0, 3000.0);
        LAVA_TEMP_SUPERFICIE_C = BUILDER.comment("Temperatura de la lava en superficie y por encima de la altura de superficie (°C)")
                .defineInRange("lavaTempSuperficie", 1200.0, 100.0, 4000.0);
        LAVA_TEMP_BEDROCK_C = BUILDER.comment("Temperatura de la lava junto a la bedrock (°C)")
                .defineInRange("lavaTempBedrock", 2000.0, 100.0, 4000.0);
        LAVA_ALTURA_SUPERFICIE = BUILDER.comment("Altura Y donde empieza a subir la temperatura de la lava")
                .defineInRange("lavaAlturaSuperficie", 63, -64, 320);
        LAVA_ALTURA_BEDROCK = BUILDER.comment("Altura Y donde la lava alcanza su temperatura de bedrock")
                .defineInRange("lavaAlturaBedrock", -64, -64, 320);
        LAVA_EXPONENTE = BUILDER.comment("Exponente de la curva de temperatura de la lava (forma de la curva)")
                .defineInRange("lavaExponente", 4.11, 0.1, 20.0);
        AISLAMIENTO_NIVEL1_USO_C = BUILDER.comment("Temperatura máxima de uso del nivel 1 (arcilla refractaria, °C)")
                .defineInRange("aislamientoNivel1UsoC", 1500.0, 20.0, 5000.0);
        AISLAMIENTO_NIVEL2_USO_C = BUILDER.comment("Temperatura máxima de uso del nivel 2 (sílice, °C)")
                .defineInRange("aislamientoNivel2UsoC", 1700.0, 20.0, 5000.0);
        AISLAMIENTO_NIVEL3_USO_C = BUILDER.comment("Temperatura máxima de uso del nivel 3 (magnesita/dolomita, °C)")
                .defineInRange("aislamientoNivel3UsoC", 2000.0, 20.0, 5000.0);
        AISLAMIENTO_PERDIDA_SIN = BUILDER.comment("Factor de pérdida de calor sin aislamiento (1.0 = 100 %)")
                .defineInRange("aislamientoPerdidaSin", 1.0, 0.01, 1.0);
        AISLAMIENTO_PERDIDA_NIVEL1 = BUILDER.comment("Factor de pérdida de calor con nivel 1 (menor = retiene más)")
                .defineInRange("aislamientoPerdidaNivel1", 0.65, 0.01, 1.0);
        AISLAMIENTO_PERDIDA_NIVEL2 = BUILDER.comment("Factor de pérdida de calor con nivel 2")
                .defineInRange("aislamientoPerdidaNivel2", 0.45, 0.01, 1.0);
        AISLAMIENTO_PERDIDA_NIVEL3 = BUILDER.comment("Factor de pérdida de calor con nivel 3")
                .defineInRange("aislamientoPerdidaNivel3", 0.25, 0.01, 1.0);
        BUILDER.pop();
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
