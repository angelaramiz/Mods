package com.angel.erosionflow.cobre;

/**
 * Resultado real de colocar una veta completa (H1-F6 ronda 1): cuántas celdas
 * de mena quedaron realmente escritas en el mundo, si la veta quedó completa
 * (8–15 celdas) y el desplazamiento aplicado para evitar bloqueos (bedrock,
 * bloques técnicos u otras vetas). Los indicadores solo se colocan si
 * {@link #completo()} es true.
 */
public record ResultadoColocacion(boolean completo, int celdasColocadas, int celdasTotales,
                                  int dx, int dy, int dz) {
    public static final ResultadoColocacion FALLO =
            new ResultadoColocacion(false, 0, 0, 0, 0, 0);

    public static ResultadoColocacion completa(int celdas, int dx, int dy, int dz) {
        return new ResultadoColocacion(true, celdas, celdas, dx, dy, dz);
    }
}
