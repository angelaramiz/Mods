package com.angel.erosionflow.temperatura;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;


/**
 * H3-F16: motor puro de flujo finito de metal líquido en pepitas enteras.
 *
 * <p>Reglas:</p>
 * <ol>
 *   <li>No hay fuentes infinitas: cada celda guarda 0..81 pepitas.</li>
 *   <li>Primero gravedad: el metal baja en pepitas enteras hasta llenar 81
 *       en la celda de abajo; nunca sube.</li>
 *   <li>Después iguala con vecinos laterales en pasos de 1 pepita, solo si
 *       la diferencia es de al menos 2 pepitas. Esta regla hace que la
 *       igualación nunca oscile entre dos celdas.</li>
 *   <li>Dos materiales distintos no se mezclan ni comparten celda: se
 *       separan (la mezcla válida de aleación llega en H3-F17).</li>
 *   <li>La suma de pepitas se conserva salvo lo que entra/sale por una
 *       máquina (canal/molde) mediante {@link Red#depositarEnMaquina}.</li>
 * </ol>
 */
public final class FlujoMetal {
    private FlujoMetal() {}

    public static final int CAPACIDAD = MetalPepitas.PEPITAS_BLOQUE;
    /** Orden fijo de vecinos laterales para igualación determinista. */
    private static final Direction[] LATERALES = {
            Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST
    };

    public interface Red {
        int pepitas(BlockPos pos);
        String material(BlockPos pos);
        double temperatura(BlockPos pos);
        /** true si la posición es aire/reemplazable donde nace una celda nueva. */
        boolean esReemplazable(BlockPos pos);
        /** true si se permite crear una celda nueva (p. ej. tope por chunk). */
        default boolean permiteCrear(BlockPos pos) { return true; }
        /** Fija una celda (pepitas<=0 la elimina). */
        void fijar(BlockPos pos, String material, int pepitas, double tempC);
        /** Intenta depositar en un canal/molde; devuelve pepitas aceptadas. */
        default int depositarEnMaquina(BlockPos pos, String material, int pepitas, double tempC) {
            return 0;
        }
    }

    public record Paso(boolean movido, int movidas, BlockPos destino, boolean aMaquina) {
        public static final Paso NADA = new Paso(false, 0, null, false);
    }

    /**
     * Un paso de flujo de la celda en {@code pos}.
     *
     * @param maxGravitatorio pepitas máximas que pueden bajar por gravedad en
     *                        este paso (81 en H3-F16; menor con viscosidad en
     *                        H3-F17)
     */
    public static Paso paso(Red red, BlockPos pos, int maxGravitatorio) {
        if (red == null || pos == null) return Paso.NADA;
        String mat = red.material(pos);
        int p = red.pepitas(pos);
        if (mat == null || mat.isEmpty() || p <= 0) return Paso.NADA;
        double temp = red.temperatura(pos);

        // 1) Gravedad: baja en pepitas enteras hasta llenar 81. Nunca sube.
        int tope = Math.max(0, Math.min(CAPACIDAD, maxGravitatorio));
        if (tope > 0) {
            BlockPos abajo = pos.below();
            String matAbajo = red.material(abajo);
            int pAbajo = red.pepitas(abajo);
            if (pAbajo > 0) {
                if (mat.equals(matAbajo)) {
                    int espacio = Math.max(0, CAPACIDAD - pAbajo);
                    int mov = Math.min(Math.min(p, espacio), tope);
                    if (mov > 0) {
                        double tAbajo = red.temperatura(abajo);
                        double tNueva = (pAbajo * tAbajo + mov * temp) / (pAbajo + mov);
                        red.fijar(pos, mat, p - mov, temp);
                        red.fijar(abajo, mat, pAbajo + mov, tNueva);
                        return new Paso(true, mov, abajo.immutable(), false);
                    }
                }
                // Otro material debajo: se separan (no se mezclan ni se atraviesan).
            } else if (red.esReemplazable(abajo)) {
                if (red.permiteCrear(abajo)) {
                    int mov = Math.min(p, tope);
                    if (mov > 0) {
                        red.fijar(pos, mat, p - mov, temp);
                        red.fijar(abajo, mat, mov, temp);
                        return new Paso(true, mov, abajo.immutable(), false);
                    }
                }
            } else {
                // Canal/molde u otra máquina: sólo si su bloque es destino.
                int mov = Math.min(p, tope);
                if (mov > 0) {
                    int aceptado = red.depositarEnMaquina(abajo, mat, mov, temp);
                    if (aceptado > 0) {
                        int real = Math.min(aceptado, mov);
                        red.fijar(pos, mat, p - real, temp);
                        return new Paso(true, real, abajo.immutable(), true);
                    }
                }
            }
        }

        // 2) Igualación lateral: pasos de 1 pepita solo si la diferencia >= 2.
        // Se elige el vecino lateral más bajo (determinista por orden fijo).
        if (p >= 2) {
            BlockPos mejor = null;
            int menor = p;
            for (Direction d : LATERALES) {
                BlockPos q = pos.relative(d);
                String mq = red.material(q);
                int pq = red.pepitas(q);
                boolean mismo = pq > 0 && mat.equals(mq);
                boolean hueco = pq <= 0 && red.esReemplazable(q);
                if (!mismo && !hueco) continue;
                if (hueco && !red.permiteCrear(q)) continue;
                int nivel = mismo ? pq : 0;
                if (p - nivel >= 2 && nivel < menor) {
                    menor = nivel;
                    mejor = q;
                }
            }
            if (mejor != null) {
                boolean existente = red.pepitas(mejor) > 0;
                if (existente) {
                    int pq = red.pepitas(mejor);
                    double tq = red.temperatura(mejor);
                    double tNueva = (pq * tq + 1 * temp) / (pq + 1);
                    red.fijar(pos, mat, p - 1, temp);
                    red.fijar(mejor, mat, pq + 1, tNueva);
                } else {
                    red.fijar(pos, mat, p - 1, temp);
                    red.fijar(mejor, mat, 1, temp);
                }
                return new Paso(true, 1, mejor.immutable(), false);
            }
        }
        return Paso.NADA;
    }

    /** Variante con caudal gravitatorio calculado por el llamador (viscosidad). */
    public static Paso pasoConViscosidad(Red red, BlockPos pos, java.util.function.IntSupplier caudal) {
        return paso(red, pos, caudal == null ? CAPACIDAD : caudal.getAsInt());
    }
}
