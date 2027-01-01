package com.angel.erosionflow.bessemer;

import com.angel.erosionflow.cobre.ValidadorEstructura;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Patrón fijo del convertidor Bessemer (H12-F2). Es un multibloque de
 * 5×5×4 (ancho × fondo × alto) con el controlador en la esquina
 * inferior-delantera central; todos los bloques son bloques normales y
 * nunca se mueven, giran ni se vuelcan (solo el renderizador del
 * controlador anima un recipiente).
 *
 * <pre>
 * Coordenadas locales (x = derecha, y = arriba, z = fondo; controlador en 0,0,0):
 *  - Carcasa exterior (5×5×4): placas de acero remachadas
 *    (erosionflow:riveted_steel_plate), salvo:
 *      · controlador        en ( 0,0,0)
 *      · caja de aire       en (-2,0,2)  (lado izquierdo, base)
 *      · válvula de acero   en ( 2,1,4)  (esquina derecha-trasera, y=1)
 *      · salida de escoria  en ( 0,2,4)  (fondo, y=2 MÁS ALTA que la válvula)
 *  - Revestimiento refractario obligatorio de ladrillo de sílice
 *    (erosionflow:silica_bricks), 31 bloques:
 *      · los 7 bloques interiores de la base y=0 (x=-1..1, z=1..3)
 *        salvo las 2 toberas (erosionflow:bessemer_tuyere) en (-1,0,2) y (1,0,2)
 *      · el anillo interior 3×3 (sin el centro) en y=1,2,3
 *  - Boca superior (erosionflow:bessemer_mouth) en (0,3,2): expone la
 *    capability de fluidos de Forge para cargar arrabio por arriba.
 *  - Hueco interior del recipiente (aire) en (0,1,2) y (0,2,2).
 * </pre>
 *
 * Sin los 31 bloques de sílice la estructura no es válida; el ladrillo de
 * arcilla refractaria de nivel 1 no sustituye a la sílice.
 */
public final class BessemerEstructura {
    private BessemerEstructura() {}

    public static final int ANCHO = 5;
    public static final int ALTO = 4;
    public static final int FONDO = 5;

    public static final String PLACA = "erosionflow:riveted_steel_plate";
    public static final String SILICE = "erosionflow:silica_bricks";
    public static final String CONTROLADOR = "erosionflow:bessemer_controller";
    public static final String CAJA_AIRE = "erosionflow:bessemer_air_box";
    public static final String TOBERA = "erosionflow:bessemer_tuyere";
    public static final String VALVULA = "erosionflow:bessemer_valve";
    public static final String SALIDA_ESCORIA = "erosionflow:bessemer_slag_outlet";
    public static final String BOCA = "erosionflow:bessemer_mouth";
    public static final String LADRILLO_NIVEL1 = "erosionflow:fire_clay_bricks";
    public static final String AIRE = "minecraft:air";

    /** Posición local relativa al controlador. */
    public record Local(int x, int y, int z) {}

    public record Celda(int x, int y, int z, String bloque, boolean silice) {}

    public static final Local LOCAL_CONTROLADOR = new Local(0, 0, 0);
    public static final Local LOCAL_CAJA_AIRE = new Local(-2, 0, 2);
    public static final Local LOCAL_VALVULA = new Local(2, 1, 4);
    public static final Local LOCAL_SALIDA_ESCORIA = new Local(0, 2, 4);
    public static final Local LOCAL_BOCA = new Local(0, 3, 2);
    public static final Local LOCAL_TOBERA_IZQ = new Local(-1, 0, 2);
    public static final Local LOCAL_TOBERA_DER = new Local(1, 0, 2);
    public static final Local LOCAL_INTERIOR_1 = new Local(0, 1, 2);
    public static final Local LOCAL_INTERIOR_2 = new Local(0, 2, 2);

    private static final Map<Local, String> PATRON = construirPatron();

    private static Map<Local, String> construirPatron() {
        Map<Local, String> m = new LinkedHashMap<>();
        // y = 0
        for (int y = 0; y <= 3; y++) {
            for (int z = 0; z < FONDO; z++) {
                for (int x = -2; x <= 2; x++) {
                    boolean perimetro = Math.abs(x) == 2 || z == 0 || z == FONDO - 1;
                    if (perimetro) {
                        String id = PLACA;
                        if (y == 0 && x == 0 && z == 0) id = CONTROLADOR;
                        else if (y == 0 && x == -2 && z == 2) id = CAJA_AIRE;
                        else if (y == 1 && x == 2 && z == FONDO - 1) id = VALVULA;
                        else if (y == 2 && x == 0 && z == FONDO - 1) id = SALIDA_ESCORIA;
                        m.put(new Local(x, y, z), id);
                        continue;
                    }
                    boolean centro = x == 0 && z == 2;
                    if (centro && y >= 1) {
                        if (y == 3) m.put(new Local(x, y, z), BOCA);
                        // y=1 y y=2: hueco interior (aire)
                        continue;
                    }
                    // anillo interior 3x3
                    String id = SILICE;
                    if (y == 0 && ((x == -1 && z == 2) || (x == 1 && z == 2))) id = TOBERA;
                    m.put(new Local(x, y, z), id);
                }
            }
        }
        return java.util.Collections.unmodifiableMap(m);
    }

    public static Map<Local, String> patron() {
        return PATRON;
    }

    public static List<Celda> celdas() {
        List<Celda> out = new ArrayList<>();
        for (Map.Entry<Local, String> e : PATRON.entrySet()) {
            Local l = e.getKey();
            out.add(new Celda(l.x(), l.y(), l.z(), e.getValue(), SILICE.equals(e.getValue())));
        }
        return out;
    }

    public static int bloquesRequeridos() {
        return PATRON.size();
    }

    public static long bloquesSiliceRequeridos() {
        return PATRON.values().stream().filter(SILICE::equals).count();
    }

    /** Transforma una posición local a coordenadas de mundo. */
    public static BlockPos posMundo(BlockPos controlador, Direction facing, int lx, int ly, int lz) {
        Direction front = facing == null ? Direction.NORTH : facing;
        Direction derecha = front.getClockWise();
        Direction fondo = front.getOpposite();
        return controlador.offset(
                derecha.getStepX() * lx + fondo.getStepX() * lz,
                ly,
                derecha.getStepZ() * lx + fondo.getStepZ() * lz);
    }

    public static BlockPos posMundo(BlockPos controlador, Direction facing, Local local) {
        return posMundo(controlador, facing, local.x(), local.y(), local.z());
    }

    /** Posiciones clave del multibloque en el mundo. */
    public static BlockPos posValvula(BlockPos controlador, Direction facing) {
        return posMundo(controlador, facing, LOCAL_VALVULA);
    }

    public static BlockPos posSalidaEscoria(BlockPos controlador, Direction facing) {
        return posMundo(controlador, facing, LOCAL_SALIDA_ESCORIA);
    }

    public static BlockPos posCajaAire(BlockPos controlador, Direction facing) {
        return posMundo(controlador, facing, LOCAL_CAJA_AIRE);
    }

    public static BlockPos posBoca(BlockPos controlador, Direction facing) {
        return posMundo(controlador, facing, LOCAL_BOCA);
    }

    /** Posición exterior de la salida de escoria (un bloque más allá de la salida). */
    public static BlockPos posSalidaEscoriaExterior(BlockPos controlador, Direction facing) {
        Direction front = facing == null ? Direction.NORTH : facing;
        return posSalidaEscoria(controlador, facing).relative(front.getOpposite());
    }

    /** Posición exterior de la válvula de acero (lado derecho del recipiente). */
    public static BlockPos posValvulaExterior(BlockPos controlador, Direction facing) {
        Direction front = facing == null ? Direction.NORTH : facing;
        return posValvula(controlador, facing).relative(front.getClockWise());
    }

    /** Posición exterior de la caja de aire (lado izquierdo, donde va el soplador). */
    public static BlockPos posCajaAireExterior(BlockPos controlador, Direction facing) {
        Direction front = facing == null ? Direction.NORTH : facing;
        return posCajaAire(controlador, facing).relative(front.getCounterClockWise());
    }

    /** Dirección hacia afuera de la válvula (lado derecho). */
    public static Direction direccionValvula(Direction facing) {
        return (facing == null ? Direction.NORTH : facing).getClockWise();
    }

    /** Dirección hacia afuera de la salida de escoria (fondo). */
    public static Direction direccionEscoria(Direction facing) {
        return (facing == null ? Direction.NORTH : facing).getOpposite();
    }

    /** Dirección hacia afuera de la caja de aire (lado izquierdo). */
    public static Direction direccionCajaAire(Direction facing) {
        return (facing == null ? Direction.NORTH : facing).getCounterClockWise();
    }

    /**
     * Valida la estructura en el mundo usando el lector de ids de bloque.
     * Delega en {@link ValidadorEstructura#validarBessemer}.
     */
    public static ValidadorEstructura.ResultadoBessemer validar(BlockPos controlador, Direction facing,
                                                                 Function<BlockPos, String> lector) {
        return ValidadorEstructura.validarBessemer(celdas(), controlador, facing, lector);
    }
}
