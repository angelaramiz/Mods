package com.angel.erosionflow.cobre;

import com.angel.erosionflow.atmos.Emisiones;

/**
 * Emisiones de H18 a través de la API de H6 ({@code ApiEmisiones.emitirTasa}).
 * La pila de carbonización emite una sola vez al completarse; el horno emite
 * una tasa moderada por segundo mientras está encendido. Ninguna de las dos
 * máquinas está en {@code RegistroEmisores}, así que la misma emisión no se
 * cuenta dos veces.
 */
public final class EmisionesH18 {
    private EmisionesH18() {}

    /** Tasa moderada del horno encendido (perfil de carbón vegetal, factor de crisol). */
    public static Emisiones.Tasa tasaHorno(double tempC, boolean aireForzado) {
        return Emisiones.paraTipo(Emisiones.TipoEmisor.CRISOL,
                Emisiones.Perfil.CARBON_VEGETAL, tempC, aireForzado);
    }

    /** Humo único de la pila de carbonización al completar una hornada. */
    public static Emisiones.Tasa tasaCarbonizacion() {
        return new Emisiones.Tasa(18, 0, 0, 2, 0, 0, 10, 4, 3);
    }

    /** Pestillo puro para garantizar que una emisión única se registra una sola vez. */
    public static final class EmisionUnica {
        private boolean usada;

        public boolean primeraVez() {
            if (usada) return false;
            usada = true;
            return true;
        }

        public boolean usada() {
            return usada;
        }

        public void reiniciar() {
            usada = false;
        }
    }
}
