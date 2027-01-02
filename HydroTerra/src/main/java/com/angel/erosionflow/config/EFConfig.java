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
    /** H6: multiplicador general de contaminación (0 desactiva el sistema; 1 normal). */
    public static final ForgeConfigSpec.DoubleValue ESCALA_CONTAMINACION;
    /** H6-F3: altura máxima de una chimenea en bloques (1..64). */
    public static final ForgeConfigSpec.IntValue CHIMENEA_ALTURA_MAX;

    // ---- H6-F4: efectos de contaminación (todos configurables) ----
    public static final ForgeConfigSpec.BooleanValue CONTAMINACION_EFECTOS;
    public static final ForgeConfigSpec.BooleanValue EFECTO_NEBLINA;
    public static final ForgeConfigSpec.BooleanValue EFECTO_HOJAS;
    public static final ForgeConfigSpec.BooleanValue EFECTO_LLUVIA_ACIDA;
    public static final ForgeConfigSpec.BooleanValue EFECTO_DANIO_CULTIVOS;
    public static final ForgeConfigSpec.BooleanValue EFECTO_DANIO_BLOQUES;
    public static final ForgeConfigSpec.BooleanValue EFECTO_DANIO_JUGADOR;
    public static final ForgeConfigSpec.BooleanValue EFECTO_AIRE_ADICIONAL;
    public static final ForgeConfigSpec.BooleanValue MASCARA_PROTEGE;
    public static final ForgeConfigSpec.IntValue UMBRAL_CONTAMINACION_BAJO;
    public static final ForgeConfigSpec.IntValue UMBRAL_CONTAMINACION_ALTO;
    public static final ForgeConfigSpec.DoubleValue INTENSIDAD_NEBLINA;
    public static final ForgeConfigSpec.DoubleValue INTENSIDAD_HOJAS;
    public static final ForgeConfigSpec.DoubleValue DANIO_JUGADOR;
    public static final ForgeConfigSpec.IntValue INTERVALO_DANIO_JUGADOR_TICKS;
    public static final ForgeConfigSpec.IntValue PRESUPUESTO_BLOQUES_LLUVIA;
    public static final ForgeConfigSpec.DoubleValue PROBABILIDAD_CULTIVO;
    public static final ForgeConfigSpec.DoubleValue MULTIPLICADOR_RECUPERACION;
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

    // ---- H3-F4: conducción y radiación limitadas ----
    public static final ForgeConfigSpec.IntValue INTERVALO_CALOR_TICKS;
    public static final ForgeConfigSpec.IntValue RADIO_RADIACION;
    public static final ForgeConfigSpec.IntValue SALTOS_CONDUCCION;
    public static final ForgeConfigSpec.DoubleValue COEF_CONDUCCION;
    public static final ForgeConfigSpec.DoubleValue COEF_RADIACION;
    public static final ForgeConfigSpec.DoubleValue TEMP_MAXIMA_MOTOR_C;

    // ---- H18-F1..F5: Edad del Cobre ----
    public static final ForgeConfigSpec.IntValue CARBONIZACION_TICKS;
    public static final ForgeConfigSpec.DoubleValue HORNO_ARCILLA_MAX_COBRE_C;
    public static final ForgeConfigSpec.DoubleValue HORNO_ARCILLA_MAX_BRONCE_C;
    public static final ForgeConfigSpec.DoubleValue HORNO_ARCILLA_TAU_TICKS;
    public static final ForgeConfigSpec.DoubleValue HORNO_ARCILLA_AISLAMIENTO;
    public static final ForgeConfigSpec.IntValue HORNO_ARCILLA_COMBUSTIBLE_TICKS;
    public static final ForgeConfigSpec.IntValue HORNO_ARCILLA_FUNDICION_TICKS;
    public static final ForgeConfigSpec.DoubleValue HORNO_ARCILLA_CAPACIDAD_MB;
    public static final ForgeConfigSpec.IntValue REVESTIMIENTO_MAX_CICLOS;
    public static final ForgeConfigSpec.IntValue MARCO_ALTURA_MAX;
    public static final ForgeConfigSpec.IntValue MARCO_CARGA_MAX;
    public static final ForgeConfigSpec.IntValue MARCO_TEMP_MAX_C;
    public static final ForgeConfigSpec.IntValue FRACTURA_EXPOSICION_MAX;

    // ---- H3-F7: crisol, moldes y metal fundido ----
    public static final ForgeConfigSpec.DoubleValue CRISOL_TERRACOTA_MAX_C;
    public static final ForgeConfigSpec.DoubleValue CRISOL_REFRACTARIO_MAX_C;
    public static final ForgeConfigSpec.IntValue TAU_CRISOL_TICKS;
    public static final ForgeConfigSpec.IntValue COMBUSTIBLE_CRISOL_TICKS;
    public static final ForgeConfigSpec.IntValue TAU_MOLDE_TICKS;
    public static final ForgeConfigSpec.DoubleValue FUNDIDO_RECARGA_C;
    public static final ForgeConfigSpec.IntValue FUNDIDO_TAU_TICKS;

    // ---- H3-F20: oxidación en caliente (cascarilla) ----
    /** Pérdida máxima de metal a 100 % de oxidación, en % del bloque (3 % por defecto). */
    public static final ForgeConfigSpec.DoubleValue OXIDACION_PERDIDA_MAXIMA_PCT;

    // ---- H3-F19: rendimiento del metal líquido en pepitas ----
    public static final ForgeConfigSpec.IntValue METAL_CELDAS_POR_TICK;
    public static final ForgeConfigSpec.IntValue METAL_MAX_CELDAS_POR_CHUNK;

    // ---- H3-F11: canales de colada ----
    public static final ForgeConfigSpec.DoubleValue CANAL_CAPACIDAD_MB;
    public static final ForgeConfigSpec.DoubleValue CANAL_CAUDAL_MB;
    public static final ForgeConfigSpec.IntValue CANAL_INTERVALO_TICKS;
    public static final ForgeConfigSpec.DoubleValue CANAL_TAU_TICKS;

    // ---- H12-F2: convertidor Bessemer ----
    public static final ForgeConfigSpec.IntValue BESSEMER_VIDA_COLADAS;
    public static final ForgeConfigSpec.DoubleValue BESSEMER_CAPACIDAD_MB;
    public static final ForgeConfigSpec.DoubleValue BESSEMER_CAUDAL_SANGRADO_MB;
    public static final ForgeConfigSpec.DoubleValue BESSEMER_VAPOR_POR_TICK;
    public static final ForgeConfigSpec.IntValue BESSEMER_INTERVALO_TICKS;

    // ---- H1-F6: vetas, roca anfitriona e indicadores ----
    /** H1-F6: genera vetas agrupadas al crear chunks nuevos. */
    public static final ForgeConfigSpec.BooleanValue VETAS_ACTIVAS;
    /** H1-F6: elimina de los features del bioma las menas dispersas vanilla y equivalentes. */
    public static final ForgeConfigSpec.BooleanValue ELIMINAR_MENAS_VANILLA;
    /** H1-F6: coloca manchas y fragmentos superficiales sobre cada veta. */
    public static final ForgeConfigSpec.BooleanValue INDICADORES_SUPERFICIE;

    // ---- H3-F12: brillo térmico continuo ----
    /** Luz real opcional en el mundo para metales calientes (desactivada por defecto). */
    public static final ForgeConfigSpec.BooleanValue BRILLO_LUZ_MUNDO;
    /** Nivel máximo de luz real (0–12) cuando BRILLO_LUZ_MUNDO está activo. */
    public static final ForgeConfigSpec.IntValue BRILLO_LUZ_MUNDO_MAX;

    static {
        BUILDER.push("erosionflow");
        LITH_TICK_INTERVAL = BUILDER.comment("Intervalo en ticks entre procesos de litificación por chunk")
                .defineInRange("lithificationTickInterval", 20, 1, 1200);
        ENABLE_ATMOSPHERE = BUILDER.comment("Activa la simulación de gases atmosféricos (emisión, difusión, niebla)")
                .define("enableAtmosphere", true);
        ESCALA_CONTAMINACION = BUILDER.comment("H6: multiplicador general de contaminación (0 desactiva la emisión/simulación; 1 = normal)")
                .defineInRange("contaminationScale", 1.0, 0.0, 10.0);
        CHIMENEA_ALTURA_MAX = BUILDER.comment("H6-F3: altura máxima de una chimenea en bloques (tope 32 por defecto)")
                .defineInRange("chimeneaAlturaMax", 32, 1, 64);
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
        BUILDER.push("motor");
        INTERVALO_CALOR_TICKS = BUILDER.comment("Ticks entre pasos del motor térmico de bloques activos (H3-F4)")
                .defineInRange("intervaloCalorTicks", 10, 1, 200);
        RADIO_RADIACION = BUILDER.comment("Radio máximo de radiación en bloques (0 desactiva la radiación)")
                .defineInRange("radioRadiacion", 3, 0, 8);
        SALTOS_CONDUCCION = BUILDER.comment("Máximo de saltos de conducción por paso hacia bloques nuevos")
                .defineInRange("saltosConduccion", 2, 0, 8);
        COEF_CONDUCCION = BUILDER.comment("Coeficiente base de conducción (se multiplica por √(kA·kB), tope 0.25)")
                .defineInRange("coefConduccion", 0.002, 0.00001, 0.25);
        COEF_RADIACION = BUILDER.comment("Coeficiente de radiación (atenuado por 1/d² y tope del 25 % de la diferencia)")
                .defineInRange("coefRadiacion", 0.02, 0.0, 0.5);
        TEMP_MAXIMA_MOTOR_C = BUILDER.comment("Límite superior de temperatura que puede alcanzar el motor (°C)")
                .defineInRange("tempMaximaMotorC", 3000.0, 500.0, 5000.0);
        BUILDER.pop();
        BUILDER.push("fundicion");
        CRISOL_TERRACOTA_MAX_C = BUILDER.comment("Temperatura máxima de uso del crisol de terracota (°C)")
                .defineInRange("crisolTerracotaMaxC", 1100.0, 500.0, 3000.0);
        CRISOL_REFRACTARIO_MAX_C = BUILDER.comment("Temperatura máxima de uso del crisol refractario (°C)")
                .defineInRange("crisolRefractarioMaxC", 2000.0, 500.0, 5000.0);
        TAU_CRISOL_TICKS = BUILDER.comment("Constante de tiempo de calentamiento/enfriamiento del crisol (ticks)")
                .defineInRange("tauCrisolTicks", 40, 5, 600);
        COMBUSTIBLE_CRISOL_TICKS = BUILDER.comment("Duración en ticks de un combustible sólido cargado en el crisol")
                .defineInRange("combustibleCrisolTicks", 2400, 20, 24000);
        TAU_MOLDE_TICKS = BUILDER.comment("Constante de tiempo de enfriamiento del metal en moldes (ticks)")
                .defineInRange("tauMoldeTicks", 60, 5, 1200);
        FUNDIDO_RECARGA_C = BUILDER.comment("Cuántos °C por encima de fusionMax arranca el metal fundido en el mundo")
                .defineInRange("fundidoRecargaC", 150.0, 1.0, 2000.0);
        FUNDIDO_TAU_TICKS = BUILDER.comment("Constante de tiempo de enfriamiento del metal fundido en el mundo (ticks)")
                .defineInRange("fundidoTauTicks", 600, 10, 10000);
        OXIDACION_PERDIDA_MAXIMA_PCT = BUILDER.comment(
                        "H3-F20: porcentaje máximo de masa metálica que se pierde como cascarilla a 100 % de oxidación",
                        "Se conserva la masa: lo perdido se recupera como ítems de cascarilla (1 mB cada uno).")
                .defineInRange("oxidacionPerdidaMaximaPct", 3.0, 0.0, 10.0);
        METAL_CELDAS_POR_TICK = BUILDER.comment("H3-F19: máximo de celdas de metal líquido procesadas por tick (el resto pasa al siguiente)")
                .defineInRange("metalCeldasPorTick", 128, 1, 4096);
        METAL_MAX_CELDAS_POR_CHUNK = BUILDER.comment("H3-F19: tope de celdas activas de metal líquido por chunk (al llegar, el metal espera en el origen)")
                .defineInRange("metalMaxCeldasPorChunk", 128, 1, 4096);
        BUILDER.pop();
        BUILDER.push("canales_colada");
        CANAL_CAPACIDAD_MB = BUILDER.comment("H3-F11: capacidad de metal por bloque de canal de colada (mB)")
                .defineInRange("canalCapacidadMb", 1296.0, 1296.0, 4000.0);
        CANAL_CAUDAL_MB = BUILDER.comment("H3-F11: mB que mueve un canal activo por intervalo de flujo")
                .defineInRange("canalCaudalMb", 240.0, 16.0, 2000.0);
        CANAL_INTERVALO_TICKS = BUILDER.comment("H3-F11: ticks entre pasos de flujo de los canales activos")
                .defineInRange("canalIntervaloTicks", 8, 1, 40);
        CANAL_TAU_TICKS = BUILDER.comment("H3-F11: constante de tiempo de enfriamiento del metal en el canal (ticks)")
                .defineInRange("canalTauTicks", 1200.0, 20.0, 10000.0);
        BUILDER.pop();
        BUILDER.push("bessemer");
        BESSEMER_VIDA_COLADAS = BUILDER.comment("H12-F2: coladas que soporta el revestimiento de ladrillo de sílice antes de agotarse")
                .defineInRange("bessemerVidaColadas", 12, 2, 64);
        BESSEMER_CAPACIDAD_MB = BUILDER.comment("H12-F2: capacidad de arrabio del convertidor (mB)")
                .defineInRange("bessemerCapacidadMb", 1296.0, 1296.0, 4000.0);
        BESSEMER_CAUDAL_SANGRADO_MB = BUILDER.comment("H12-F2: mB de acero que salen por la válvula cada tick abierta")
                .defineInRange("bessemerCaudalSangradoMb", 16.0, 16.0, 1000.0);
        BESSEMER_VAPOR_POR_TICK = BUILDER.comment("H12-F2: mB de vapor que consume el soplador por tick de soplado")
                .defineInRange("bessemerVaporPorTick", 1.0, 0.1, 100.0);
        BESSEMER_INTERVALO_TICKS = BUILDER.comment("H12-F2: ticks entre pasos de proceso del convertidor activo")
                .defineInRange("bessemerIntervaloTicks", 5, 1, 20);
        BUILDER.pop();
        BUILDER.push("brillo_termico");
        BRILLO_LUZ_MUNDO = BUILDER.comment("H3-F12: luz real opcional en el mundo para bloques de metal calientes (desactivada por defecto)")
                .define("luzMetalCaliente", false);
        BRILLO_LUZ_MUNDO_MAX = BUILDER.comment("H3-F12: nivel máximo de luz real (0-12) cuando luzMetalCaliente está activa")
                .defineInRange("luzMetalCalienteMax", 8, 0, 12);
        BUILDER.pop();
        BUILDER.push("edad_cobre");
        CARBONIZACION_TICKS = BUILDER.comment("H18-F1: ticks base de la pila de carbonización con multiplicadorTiempo=1 (24,000 = 1 día)")
                .defineInRange("carbonizacionTicks", 24000, 20, 240000);
        HORNO_ARCILLA_MAX_COBRE_C = BUILDER.comment("H18-F1: temperatura máxima de uso del horno de arcilla en la Edad del Cobre (°C)")
                .defineInRange("hornoArcillaMaxCobreC", 1085.0, 500.0, 3000.0);
        HORNO_ARCILLA_MAX_BRONCE_C = BUILDER.comment("H18-F1: temperatura máxima del mismo horno desde la Edad del Bronce (°C, tope del carbón vegetal con aire forzado)")
                .defineInRange("hornoArcillaMaxBronceC", 1150.0, 500.0, 3000.0);
        HORNO_ARCILLA_TAU_TICKS = BUILDER.comment("H18-F1: constante de tiempo del horno de arcilla (ticks)")
                .defineInRange("hornoArcillaTauTicks", 60.0, 5.0, 1200.0);
        HORNO_ARCILLA_AISLAMIENTO = BUILDER.comment("H18-F1: factor de aislamiento del horno cerrado (multiplica tau al enfriar)")
                .defineInRange("hornoArcillaAislamiento", 2.2, 1.0, 10.0);
        HORNO_ARCILLA_COMBUSTIBLE_TICKS = BUILDER.comment("H18-F1: ticks que dura una carga de combustible en el horno de arcilla")
                .defineInRange("hornoArcillaCombustibleTicks", 1200, 20, 24000);
        HORNO_ARCILLA_FUNDICION_TICKS = BUILDER.comment("H18-F1: ticks por pieza fundida a temperatura de trabajo")
                .defineInRange("hornoArcillaFundicionTicks", 100, 20, 2400);
        HORNO_ARCILLA_CAPACIDAD_MB = BUILDER.comment("H18-F1: capacidad de cobre fundido del horno de arcilla (mB)")
                .defineInRange("hornoArcillaCapacidadMb", 2592.0, 144.0, 12960.0);
        REVESTIMIENTO_MAX_CICLOS = BUILDER.comment("H18-F1: ciclos de calor que soporta el revestimiento antes de agrietarse del todo")
                .defineInRange("revestimientoMaxCiclos", 16, 2, 256);
        MARCO_ALTURA_MAX = BUILDER.comment("H18-F5: altura máxima (bloques) de una estructura con marco de cobre")
                .defineInRange("marcoAlturaMax", 10, 1, 64);
        MARCO_CARGA_MAX = BUILDER.comment("H18-F5: bloques máximos que sostiene una estructura con marco de cobre")
                .defineInRange("marcoCargaMax", 64, 1, 1024);
        MARCO_TEMP_MAX_C = BUILDER.comment("H18-F5: temperatura máxima que toleran los marcos de cobre (°C)")
                .defineInRange("marcoTempMaxC", 300, 50, 1000);
        FRACTURA_EXPOSICION_MAX = BUILDER.comment("H18-F4: distancia máxima de exposición por fuego para fractura (bloques)")
                .defineInRange("fracturaExposicionMax", 3, 0, 8);
        BUILDER.pop();
        BUILDER.push("geologia");
        VETAS_ACTIVAS = BUILDER.comment("H1-F6: genera vetas agrupadas de menas al crear chunks nuevos (false = sin generación)")
                .define("generarVetas", true);
        ELIMINAR_MENAS_VANILLA = BUILDER.comment("H1-F6 r1: quita features de mena del bioma y barre del chunk nuevo las menas vanilla (incluidas vetas por ruido 1.18 y bloques crudos)")
                .define("eliminarMenasVanilla", true);
        INDICADORES_SUPERFICIE = BUILDER.comment("H1-F6: coloca manchas y fragmentos superficiales agrupados sobre las vetas")
                .define("indicadoresSuperficie", true);
        BUILDER.pop();
        BUILDER.push("contaminacion_efectos");
        CONTAMINACION_EFECTOS = BUILDER.comment("H6-F4: interruptor general de los efectos de contaminación")
                .define("efectosContaminacion", true);
        EFECTO_NEBLINA = BUILDER.comment("H6-F4: neblina visible con contaminación baja o alta")
                .define("efectoNeblina", true);
        EFECTO_HOJAS = BUILDER.comment("H6-F4: hojas pardas (tinte visual por chunk) con contaminación")
                .define("efectoHojasPardas", true);
        EFECTO_LLUVIA_ACIDA = BUILDER.comment("H6-F4: lluvia ácida con contaminación alta y lluvia")
                .define("efectoLluviaAcida", true);
        EFECTO_DANIO_CULTIVOS = BUILDER.comment("H6-F4: la lluvia ácida daña cultivos expuestos")
                .define("efectoDanioCultivos", true);
        EFECTO_DANIO_BLOQUES = BUILDER.comment("H6-F4: la lluvia ácida daña algunos bloques expuestos")
                .define("efectoDanioBloques", true);
        EFECTO_DANIO_JUGADOR = BUILDER.comment("H6-F4: respirar aire muy contaminado daña al jugador")
                .define("efectoDanioJugador", true);
        EFECTO_AIRE_ADICIONAL = BUILDER.comment("H6-F4: efectos antiguos de hambre/náusea en tiers muy altos (4500/8000)")
                .define("efectoAireAdicional", true);
        MASCARA_PROTEGE = BUILDER.comment("H6-F4: la máscara protege del daño por aire contaminado")
                .define("mascaraProtege", true);
        UMBRAL_CONTAMINACION_BAJO = BUILDER.comment("H6-F4: umbral de contaminación baja (nivel general del chunk)")
                .defineInRange("umbralContaminacionBajo", 400, 1, 10000);
        UMBRAL_CONTAMINACION_ALTO = BUILDER.comment("H6-F4: umbral de contaminación alta (lluvia ácida y daño al jugador)")
                .defineInRange("umbralContaminacionAlto", 1800, 2, 10000);
        INTENSIDAD_NEBLINA = BUILDER.comment("H6-F4: intensidad de la neblina (0 = sin neblina; 1 = normal)")
                .defineInRange("intensidadNeblina", 1.0, 0.0, 3.0);
        INTENSIDAD_HOJAS = BUILDER.comment("H6-F4: intensidad del tinte pardo de las hojas (0 = sin cambio; 1 = normal)")
                .defineInRange("intensidadHojas", 1.0, 0.0, 1.0);
        DANIO_JUGADOR = BUILDER.comment("H6-F4: daño por respiro contaminado en cada intervalo (1.0 = medio corazón)")
                .defineInRange("danioJugador", 1.0, 0.0, 20.0);
        INTERVALO_DANIO_JUGADOR_TICKS = BUILDER.comment("H6-F4: ticks entre daños por aire contaminado")
                .defineInRange("intervaloDanioJugadorTicks", 100, 20, 2400);
        PRESUPUESTO_BLOQUES_LLUVIA = BUILDER.comment("H6-F4: máximo de intentos de daño a cultivos/bloques por chunk y paso")
                .defineInRange("presupuestoBloquesLluvia", 2, 0, 32);
        PROBABILIDAD_CULTIVO = BUILDER.comment("H6-F4: probabilidad por intento de dañar un cultivo expuesto")
                .defineInRange("probabilidadCultivo", 0.35, 0.0, 1.0);
        MULTIPLICADOR_RECUPERACION = BUILDER.comment("H6-F4: multiplica la velocidad de recuperación natural (0 = sin recuperación)")
                .defineInRange("multiplicadorRecuperacion", 1.0, 0.0, 5.0);
        BUILDER.pop();
        SPEC = BUILDER.build();
    }

    /** ¿Está activa la luz real opcional? Segura si la config aún no cargó. */
    public static boolean luzMetalActiva() {
        try {
            return BRILLO_LUZ_MUNDO.get();
        } catch (RuntimeException | LinkageError sinConfig) {
            return false;
        }
    }

    /** Nivel máximo de luz real (0..12), con valor seguro por defecto. */
    public static int luzMetalMax() {
        try {
            return Math.max(0, Math.min(12, BRILLO_LUZ_MUNDO_MAX.get()));
        } catch (RuntimeException | LinkageError sinConfig) {
            return 8;
        }
    }

    /** H3-F20: fracción de pérdida máxima (0.03 = 3 %) segura sin config. */
    public static double perdidaMaximaOxidacion() {
        try {
            return Math.max(0.0, Math.min(0.5, OXIDACION_PERDIDA_MAXIMA_PCT.get() / 100.0));
        } catch (RuntimeException | LinkageError sinConfig) {
            return 0.03;
        }
    }

    /** H1-F6: ¿generar vetas agrupadas? Seguro sin config cargada (tests). */
    public static boolean vetasActivas() {
        try { return VETAS_ACTIVAS.get(); } catch (RuntimeException | LinkageError sinConfig) { return true; }
    }

    /** H1-F6: ¿eliminar menas dispersas de los features del bioma? Seguro sin config. */
    public static boolean eliminarMenasVanilla() {
        try { return ELIMINAR_MENAS_VANILLA.get(); } catch (RuntimeException | LinkageError sinConfig) { return true; }
    }

    /** H1-F6: ¿colocar indicadores superficiales? Seguro sin config. */
    public static boolean indicadoresSuperficie() {
        try { return INDICADORES_SUPERFICIE.get(); } catch (RuntimeException | LinkageError sinConfig) { return true; }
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
