package com.angel.erosionflow.multiblock;

import java.util.Map;

/**
 * Validación pura (sin Minecraft) del multibloque de andamio v4
 * (marco + hatches). Rejilla {@code grid[y][z][x]} con ids de bloque,
 * de alto 3 y ancho {@code 2*half+1}:
 * <ul>
 *   <li>Las 8 ESQUINAS son {@code scaffold_frame}: delimitan el área. El
 *       nivel se detecta por la distancia (half=1 basic, half=2 mid), no
 *       por plantilla.</li>
 *   <li>Los CENTROS DE CARA son slots de complemento (hatch): el
 *       controlador ocupa el centro de UNA cara lateral (exactamente uno);
 *       el centro de arriba es item-in (embudo) y el de abajo item-out
 *       (tolva/salida). En mid, la cruz de cada cara (centro + brazos)
 *       también es hatch: abajo-este lleva la SEGUNDA salida.</li>
 *   <li>Los slots utility SOLO aceptan puertos de fluido o soporte
 *       (los puertos embebidos en el anillo de la v3 YA NO validan:
 *       ruptura limpia).</li>
 *   <li>Todo lo demás es andamio de UN SOLO material (da el tier:
 *       soporte primitivo=1, hierro=2, diamante=3).</li>
 * </ul>
 * Cada fallo informa su motivo ({@link Validation#reason}): el controlador
 * lo expone por Jade para no construir a ciegas.
 */
public final class ScaffoldPattern {
    private ScaffoldPattern() {}

    public static final String CONTROLLER_ID = "erosionflow:scaffold_controller";
    public static final String CRUSHER_ID = "erosionflow:scaffold_crusher";
    public static final String SMELTER_ID = "erosionflow:scaffold_smelter";
    public static final String WASHER_ID = "erosionflow:scaffold_washer";
    public static final String CENTRIFUGE_ID = "erosionflow:scaffold_centrifuge";
    public static final String COKE_OVEN_ID = "erosionflow:scaffold_coke_oven";
    public static final String COMPACTOR_ID = "erosionflow:scaffold_compactor";
    public static final String BOILER_ID = "erosionflow:scaffold_boiler";
    public static final String FUNNEL_ID = "erosionflow:scaffold_funnel";
    public static final String OUTPUT_FUNNEL_ID = "erosionflow:scaffold_output_funnel";
    public static final String FLUID_INPUT_ID = "erosionflow:scaffold_fluid_input";
    public static final String FLUID_OUTPUT_ID = "erosionflow:scaffold_fluid_output";
    /** Marco estructural: las 8 esquinas del cubo (delimita el área). */
    public static final String FRAME_ID = "erosionflow:scaffold_frame";
    /** La tolva de abajo es la vanilla (GUI gratis, sin código nuestro). */
    public static final String HOPPER_ID = "minecraft:hopper";
    public static final String AIR_ID = "minecraft:air";

    /**
     * Módulos válidos para el centro del nivel medio. Cada módulo define
     * un TIPO de máquina; la validación informa cuál hay para que el resto
     * (Jade, JEI, procesado) lo use. La bomba de aire NO es módulo: es un
     * bloque standalone (como la bomba de agua).
     */
    static final java.util.Set<String> MODULE_IDS =
            java.util.Set.of(CRUSHER_ID, SMELTER_ID, WASHER_ID, CENTRIFUGE_ID, COKE_OVEN_ID, COMPACTOR_ID,
                    BOILER_ID);

    /** Material del andamio → tier. Todo el andamio debe ser del mismo material. */
    static final Map<String, Integer> CASING_TIER = Map.of(
            "erosionflow:primitive_support", 1,
            "minecraft:iron_block", 2,
            "minecraft:diamond_block", 3);

    public record Validation(boolean formed, int tier, String module, int size, String reason) {
        public static Validation invalid(String reason) {
            return new Validation(false, 0, null, 0, reason);
        }
    }

    /** Puertos de fluido: SOLO van en slots hatch (centros/cruces de cara). */
    static boolean isFluidPort(String id) {
        return FLUID_INPUT_ID.equals(id) || FLUID_OUTPUT_ID.equals(id);
    }

    static boolean isOutput(String id) {
        return HOPPER_ID.equals(id) || OUTPUT_FUNNEL_ID.equals(id);
    }

    /**
     * Valida la rejilla {@code [3][2*half+1][2*half+1]} con half=1 (basic)
     * o half=2 (mid). Cualquier dimensión distinta → no formado.
     */
    public static Validation validateFramed(String[][][] grid, int half) {
        if (half != 1 && half != 2) return Validation.invalid("nivel desconocido");
        int w = 2 * half + 1;
        if (grid == null || grid.length != 3) return Validation.invalid("rejilla sin 3 niveles");
        for (String[][] layer : grid) {
            if (layer == null || layer.length != w) return Validation.invalid("ancho distinto de " + w);
            for (String[] row : layer) {
                if (row == null || row.length != w) return Validation.invalid("ancho distinto de " + w);
            }
        }
        int c = half;
        String casing = null;
        int controllers = 0;
        String module = null;
        for (int y = 0; y < 3; y++) {
            for (int z = 0; z < w; z++) {
                for (int x = 0; x < w; x++) {
                    String id = grid[y][z][x];
                    int oy = y - 1, oz = z - c, ox = x - c;
                    int az = Math.abs(oz), ax = Math.abs(ox);
                    // Caras a las que pertenece la celda (3=esquina, 2=arista, 1=cara, 0=interior).
                    int faces = (oy == 1 ? 1 : 0) + (oy == -1 ? 1 : 0)
                            + (az == half ? 1 : 0) + (ax == half ? 1 : 0);
                    if (faces == 3) {
                        if (!FRAME_ID.equals(id)) {
                            return Validation.invalid("falta marco en esquina (" + x + "," + y + "," + z + ")");
                        }
                        continue;
                    }
                    boolean faceCenter = faces == 1 && (oy == 1 || oy == -1
                            ? (oz == 0 && ox == 0)
                            : ((az == half && ox == 0) || (ax == half && oz == 0)));
                    if (faces == 0) {
                        if (oy == 0 && oz == 0 && ox == 0) {
                            if (!MODULE_IDS.contains(id)) {
                                return Validation.invalid("el centro no es un módulo válido");
                            }
                            module = id;
                            continue;
                        }
                        // Interior del mid: andamio enterrado.
                        if (isFluidPort(id)) {
                            return Validation.invalid("puerto enterrado en (" + x + "," + y + "," + z + "): las pipes no llegan");
                        }
                        if (!isCasingCandidate(id)) {
                            return Validation.invalid("interior inválido en (" + x + "," + y + "," + z + ")");
                        }
                    } else if (faceCenter) {
                        if (oy == 1) {
                            // Arriba: item-in (embudo) o sellado.
                            if (!FUNNEL_ID.equals(id) && !isCasingCandidate(id)) {
                                return Validation.invalid("arriba solo vale embudo de entrada o soporte");
                            }
                        } else if (oy == -1) {
                            // Abajo: item-out (tolva/salida); en mid es OBLIGATORIA.
                            if (half == 2) {
                                if (!isOutput(id)) {
                                    return Validation.invalid("la salida principal (abajo-centro) falta");
                                }
                            } else if (!isOutput(id) && !isCasingCandidate(id)) {
                                return Validation.invalid("abajo solo vale tolva/salida o soporte");
                            }
                        } else {
                            // Laterales: controlador o utility.
                            if (CONTROLLER_ID.equals(id)) {
                                controllers++;
                                continue;
                            }
                            if (!isFluidPort(id) && !isCasingCandidate(id)) {
                                return Validation.invalid("lateral solo vale controlador, puerto o soporte");
                            }
                        }
                    } else if (faces == 1) {
                        // Brazos de la cruz (solo existen en mid): los de la
                        // base aceptan SALIDAS EXTRA (tolva/salida) además
                        // de utility; el resto utility.
                        if (oy == -1) {
                            if (!isOutput(id) && !isFluidPort(id) && !isCasingCandidate(id)) {
                                return Validation.invalid("brazo de la base solo vale salida, puerto o soporte (" + x + "," + y + "," + z + ")");
                            }
                        } else if (!isFluidPort(id) && !isCasingCandidate(id)) {
                            return Validation.invalid("brazo de cara solo vale puerto o soporte (" + x + "," + y + "," + z + ")");
                        }
                    } else {
                        // Aristas: andamio del mismo material (puertos en pared YA NO valen).
                        if (isFluidPort(id)) {
                            return Validation.invalid("puerto fuera de slot hatch (" + x + "," + y + "," + z + "): va en centros/cruces de cara");
                        }
                        if (!isCasingCandidate(id)) {
                            return Validation.invalid("pared inválida en (" + x + "," + y + "," + z + ")");
                        }
                    }
                    // Uniformidad del material en todo lo que sea andamio.
                    if (isCasingCandidate(id)) {
                        if (casing == null) casing = id;
                        else if (!casing.equals(id)) {
                            return Validation.invalid("andamio mezclado: " + casing + " con " + id);
                        }
                    }
                }
            }
        }
        if (module == null) return Validation.invalid("sin módulo central");
        if (controllers != 1) {
            return Validation.invalid(controllers == 0
                    ? "falta el controlador (centro de una cara lateral)"
                    : "hay " + controllers + " controladores (solo vale uno)");
        }
        Integer tier = casing == null ? null : CASING_TIER.get(casing);
        if (tier == null) return Validation.invalid("material de andamio desconocido");
        return new Validation(true, tier, module, w, null);
    }

    private static boolean isCasingCandidate(String id) {
        return CASING_TIER.containsKey(id);
    }
}
