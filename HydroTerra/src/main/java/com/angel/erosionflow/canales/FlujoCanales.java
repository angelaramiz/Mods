package com.angel.erosionflow.canales;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Flujo por gravedad SOLO para líquidos dentro de canales de colada
 * (H3-F11). Lógica pura sobre una {@link Red} abstracta para probar en JUnit
 * el mismo código que usa el bloque en el mundo.
 *
 * <p>Destinos candidatos, en orden: el bloque de abajo, el bloque de abajo
 * en la dirección del canal (pendiente), los laterales un bloque más abajo y
 * por último el canal de enfrente al mismo nivel. Nunca sube. Los bloques
 * sólidos nunca reciben metal ni se mueven.</p>
 */
public final class FlujoCanales {
    private FlujoCanales() {}

    public static final String CANAL = "canal";
    public static final String MOLDE = "molde";
    public static final String CUCHARON = "cucharón";
    public static final String SOLIDO = "solido";
    public static final String VACIO = "vacio";

    /** Celda abstracta de la red de canales (bloque de canal o destino). */
    public static final class Celda {
        public String tipo;
        public String material = "";
        public double mb;
        public double tempC = 20.0;
        public double capacidad;
        public boolean tapon;
        public String estadoAcero = "";

        public Celda(String tipo, double capacidad) {
            this.tipo = tipo;
            this.capacidad = capacidad;
        }

        public Celda copia() {
            Celda c = new Celda(tipo, capacidad);
            c.material = material;
            c.mb = mb;
            c.tempC = tempC;
            c.tapon = tapon;
            c.estadoAcero = estadoAcero;
            return c;
        }

        public boolean tieneMetal() {
            return material != null && !material.isEmpty() && mb > 1e-9;
        }
    }

    public interface Red {
        Celda celda(BlockPos pos);

        /** Actualiza el estado de un bloque de canal (origen o destino). */
        void fijarCanal(BlockPos pos, Celda celda);

        /** Deposita en un destino (molde/cucharón) y devuelve los mB aceptados. */
        double depositar(BlockPos pos, String material, double mb, double tempC,
                         String estadoAcero, long ahora);
    }

    public record Paso(boolean movido, double mb, BlockPos destino) {
        public static final Paso NADA = new Paso(false, 0, null);
    }

    /** Posiciones candidatas en orden de preferencia (siempre hacia abajo o al frente). */
    public static List<BlockPos> destinos(BlockPos origen, Direction facing) {
        LinkedHashSet<BlockPos> out = new LinkedHashSet<>();
        out.add(origen.below());
        if (facing != null) {
            out.add(origen.relative(facing).below());
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (d != facing) out.add(origen.relative(d).below());
            }
            out.add(origen.relative(facing));
        }
        return new ArrayList<>(out);
    }

    public static double caudalSeguro(double caudal) {
        return Double.isFinite(caudal) && caudal > 0 ? caudal : CanalColadaLogica.CAUDAL_DEFECTO_MB;
    }

    /**
     * Avanza un paso de flujo desde {@code origen}. Mueve como máximo
     * {@code caudal} mB hacia el primer destino válido más abajo (o al
     * frente al mismo nivel). Devuelve lo movido.
     */
    public static Paso paso(Red red, BlockPos origen, Direction facing, double caudal, long ahora) {
        if (red == null || origen == null) return Paso.NADA;
        Celda o = red.celda(origen);
        if (o == null || !CANAL.equals(o.tipo)) return Paso.NADA;
        return paso(red, origen, facing, caudal, ahora, o);
    }

    /** Variante con la celda de origen ya leída (evita releer/duplicar). */
    public static Paso paso(Red red, BlockPos origen, Direction facing, double caudal, long ahora, Celda o) {
        if (red == null || origen == null || o == null) return Paso.NADA;
        if (!CANAL.equals(o.tipo) || o.tapon || !o.tieneMetal()) return Paso.NADA;
        double max = Math.min(caudalSeguro(caudal), o.mb);
        if (max <= 1e-9) return Paso.NADA;
        Direction dir = facing == null ? Direction.NORTH : facing;
        for (BlockPos destino : destinos(origen, dir)) {
            if (destino.equals(origen)) continue;
            Celda c = red.celda(destino);
            if (c == null) continue;
            if (CANAL.equals(c.tipo)) {
                if (c.tapon) continue;
                if (!c.material.isEmpty() && !c.material.equals(o.material)) continue;
                double espacio = Math.max(0.0, c.capacidad - c.mb);
                double mov = Math.min(max, espacio);
                if (mov <= 1e-9) continue;
                double tempNueva = c.mb > 1e-9
                        ? (c.mb * c.tempC + mov * o.tempC) / (c.mb + mov) : o.tempC;
                c.material = o.material;
                c.mb += mov;
                c.tempC = tempNueva;
                c.estadoAcero = o.estadoAcero == null ? "" : o.estadoAcero;
                red.fijarCanal(destino, c);
                consumir(red, origen, o, mov);
                return new Paso(true, mov, destino);
            }
            if (MOLDE.equals(c.tipo) || CUCHARON.equals(c.tipo)) {
                if (c.tapon) continue;
                if (!c.material.isEmpty() && !c.material.equals(o.material)) continue;
                double espacio = Math.max(0.0, c.capacidad - c.mb);
                double mov = Math.min(max, espacio);
                if (mov <= 1e-9) continue;
                double aceptado = red.depositar(destino, o.material, mov, o.tempC, o.estadoAcero, ahora);
                if (aceptado <= 1e-9) continue;
                consumir(red, origen, o, aceptado);
                return new Paso(true, aceptado, destino);
            }
            // SOLIDO, VACIO u otro: el metal no los atraviesa ni los mueve.
        }
        return Paso.NADA;
    }

    private static void consumir(Red red, BlockPos origen, Celda o, double movido) {
        o.mb -= movido;
        if (o.mb <= 1e-9) {
            o.mb = 0;
            o.material = "";
            o.tempC = 20.0;
            o.estadoAcero = "";
        }
        red.fijarCanal(origen, o);
    }
}
