package com.angel.erosionflow.canales;

import com.angel.erosionflow.temperatura.MetalPepitas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Flujo por gravedad SOLO para líquidos dentro de canales de colada
 * (H3-F11 + H3-F15/F18): todo en pepitas enteras. Capacidad 81 pepitas por
 * canal, caudal 15 pepitas por paso; nunca sube ni atraviesa bloques sólidos.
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
        public int pepitas;
        public double tempC = 20.0;
        public int capacidadPepitas;
        public boolean tapon;
        public String estadoAcero = "";

        public Celda(String tipo, int capacidadPepitas) {
            this.tipo = tipo;
            this.capacidadPepitas = capacidadPepitas;
        }

        public Celda copia() {
            Celda c = new Celda(tipo, capacidadPepitas);
            c.material = material;
            c.pepitas = pepitas;
            c.tempC = tempC;
            c.tapon = tapon;
            c.estadoAcero = estadoAcero;
            return c;
        }

        public boolean tieneMetal() {
            return material != null && !material.isEmpty() && pepitas > 0;
        }

        /** mB equivalentes para UI/compatibilidad. */
        public double mb() {
            return MetalPepitas.mb(pepitas);
        }

        public double capacidadMb() {
            return MetalPepitas.mb(capacidadPepitas);
        }
    }

    public interface Red {
        Celda celda(BlockPos pos);

        /** Actualiza el estado de un bloque de canal (origen o destino). */
        void fijarCanal(BlockPos pos, Celda celda);

        /** Deposita en un destino (molde/cucharón) y devuelve las pepitas aceptadas. */
        int depositar(BlockPos pos, String material, int pepitas, double tempC,
                      String estadoAcero, long ahora);
    }

    public record Paso(boolean movido, int pepitas, BlockPos destino) {
        public static final Paso NADA = new Paso(false, 0, null);
        public double mb() { return MetalPepitas.mb(pepitas); }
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

    public static int caudalSeguro(int caudalPepitas) {
        return Math.max(0, caudalPepitas);
    }

    /** Compatibilidad con caudal en mB: lo redondea a pepitas enteras. */
    public static Paso paso(Red red, BlockPos origen, Direction facing, double caudalMb, long ahora) {
        return paso(red, origen, facing, MetalPepitas.pepitasDesdeMb(caudalMb, "canal"), ahora, null);
    }

    public static Paso paso(Red red, BlockPos origen, Direction facing, int caudalPepitas, long ahora) {
        return paso(red, origen, facing, caudalPepitas, ahora, null);
    }

    public static Paso paso(Red red, BlockPos origen, Direction facing, int caudalPepitas, long ahora,
                            Celda oLeida) {
        if (red == null || origen == null) return Paso.NADA;
        Celda o = oLeida != null ? oLeida : red.celda(origen);
        if (o == null || !CANAL.equals(o.tipo)) return Paso.NADA;
        if (o.tapon || !o.tieneMetal()) return Paso.NADA;
        int max = Math.min(caudalSeguro(caudalPepitas), o.pepitas);
        if (max <= 0) return Paso.NADA;
        Direction dir = facing == null ? Direction.NORTH : facing;
        for (BlockPos destino : destinos(origen, dir)) {
            if (destino.equals(origen)) continue;
            Celda c = red.celda(destino);
            if (c == null) continue;
            if (CANAL.equals(c.tipo)) {
                if (c.tapon) continue;
                if (!c.material.isEmpty() && !c.material.equals(o.material)) continue;
                int espacio = Math.max(0, c.capacidadPepitas - c.pepitas);
                int mov = Math.min(max, espacio);
                if (mov <= 0) continue;
                double tempNueva = c.pepitas > 0
                        ? (c.pepitas * c.tempC + mov * o.tempC) / (double) (c.pepitas + mov) : o.tempC;
                c.material = o.material;
                c.pepitas += mov;
                c.tempC = tempNueva;
                c.estadoAcero = o.estadoAcero == null ? "" : o.estadoAcero;
                red.fijarCanal(destino, c);
                consumir(red, origen, o, mov);
                return new Paso(true, mov, destino);
            }
            if (MOLDE.equals(c.tipo) || CUCHARON.equals(c.tipo)) {
                if (c.tapon) continue;
                if (!c.material.isEmpty() && !c.material.equals(o.material)) continue;
                int espacio = Math.max(0, c.capacidadPepitas - c.pepitas);
                int mov = Math.min(max, espacio);
                if (mov <= 0) continue;
                int aceptado = red.depositar(destino, o.material, mov, o.tempC, o.estadoAcero, ahora);
                if (aceptado <= 0) continue;
                consumir(red, origen, o, aceptado);
                return new Paso(true, aceptado, destino);
            }
            // SOLIDO, VACIO u otro: el metal no los atraviesa ni los mueve.
        }
        return Paso.NADA;
    }

    private static void consumir(Red red, BlockPos origen, Celda o, int movido) {
        o.pepitas -= movido;
        if (o.pepitas <= 0) {
            o.pepitas = 0;
            o.material = "";
            o.tempC = 20.0;
            o.estadoAcero = "";
        }
        red.fijarCanal(origen, o);
    }
}
