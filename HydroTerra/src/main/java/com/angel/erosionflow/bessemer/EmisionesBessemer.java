package com.angel.erosionflow.bessemer;

import com.angel.erosionflow.atmos.Emisiones;

/**
 * Emisiones moderadas del soplado Bessemer (H12-F2): humo (CO2/vapor), CO y
 * polvo, emitidas como mucho una vez por segundo de soplado mediante
 * {@code ApiEmisiones.emitirTasa(...)}. El contador de puffs garantiza que
 * cada intervalo se registre una sola vez aunque el bloque se recargue o se
 * procese más de una vez en el mismo tick de juego.
 */
public final class EmisionesBessemer {
    private EmisionesBessemer() {}

    public static final int INTERVALO_PUFF_TICKS = 20;

    /** Perfil moderado por segundo de soplado: 2 CO2, 1 vapor, 2 CO, 1 polvo. */
    public static Emisiones.Tasa tasaSoplado() {
        return new Emisiones.Tasa(2, 0, 0, 0, 0, 0, 1, 2, 1);
    }

    public static int puffsHasta(int ticksSoplados) {
        if (ticksSoplados <= 0) return 0;
        return ticksSoplados / INTERVALO_PUFF_TICKS;
    }

    /**
     * Contador puro de emisiones: dado el total de ticks soplados devuelve
     * cuántos puffs nuevos (0 o más) deben emitirse ahora.
     */
    public static final class ContadorPuffs {
        private int emitidos;

        public int nuevos(int ticksSoplados) {
            int objetivo = puffsHasta(ticksSoplados);
            if (objetivo <= emitidos) return 0;
            int n = objetivo - emitidos;
            emitidos = objetivo;
            return n;
        }

        public int emitidos() {
            return emitidos;
        }

        public void reiniciar() {
            emitidos = 0;
        }
    }
}
