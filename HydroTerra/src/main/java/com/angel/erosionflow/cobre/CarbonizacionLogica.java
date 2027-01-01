package com.angel.erosionflow.cobre;

/**
 * Lógica pura de la pila o fosa de carbonización (H18-F1-C1).
 *
 * <p>Convierte troncos en carbón vegetal (1:1) tras un día de Minecraft:
 * 24,000 ticks con {@code multiplicadorTiempo = 1}. Respeta el multiplicador
 * global ({@code duracion = 24000 / multiplicador}). El avance se calcula por
 * tiempo de juego transcurrido ({@code gameTime}) al consultar o cargar el
 * bloque; no hay tick continuo. El tiempo de juego avanza aunque el chunk
 * esté descargado, así que la pila sigue madurando sin vigilancia y al cargar
 * se resuelve de golpe; con el servidor apagado no transcurre tiempo.</p>
 */
public final class CarbonizacionLogica {
    private CarbonizacionLogica() {}

    public static final int TICKS_BASE = 24_000;
    public static final int MAX_TRONCOS = 4;

    public static int duracionTicks(double multiplicadorTiempo) {
        return duracionTicks(TICKS_BASE, multiplicadorTiempo);
    }

    public static int duracionTicks(int baseTicks, double multiplicadorTiempo) {
        double mult = Double.isFinite(multiplicadorTiempo) && multiplicadorTiempo > 0
                ? Math.max(0.01, multiplicadorTiempo) : 1.0;
        int base = baseTicks > 0 ? baseTicks : TICKS_BASE;
        long t = Math.round(base / mult);
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, t));
    }

    public static long transcurridoTicks(long inicioTick, long ahora) {
        return Math.max(0L, ahora - inicioTick);
    }

    /** Fracción 0..1 de avance. */
    public static double progreso(long inicioTick, long ahora, double multiplicadorTiempo) {
        return progreso(inicioTick, ahora, multiplicadorTiempo, TICKS_BASE);
    }

    public static double progreso(long inicioTick, long ahora, double multiplicadorTiempo, int baseTicks) {
        if (inicioTick < 0) return 0.0;
        int dur = duracionTicks(baseTicks, multiplicadorTiempo);
        return Math.max(0.0, Math.min(1.0, transcurridoTicks(inicioTick, ahora) / (double) dur));
    }

    public static boolean completa(long inicioTick, long ahora, double multiplicadorTiempo) {
        return completa(inicioTick, ahora, multiplicadorTiempo, TICKS_BASE);
    }

    public static boolean completa(long inicioTick, long ahora, double multiplicadorTiempo, int baseTicks) {
        if (inicioTick < 0) return false;
        return transcurridoTicks(inicioTick, ahora) >= duracionTicks(baseTicks, multiplicadorTiempo);
    }

    public static int troncosValidos(int troncos) {
        return Math.max(0, Math.min(MAX_TRONCOS, troncos));
    }
}
