package com.angel.erosionflow.client;

import com.angel.erosionflow.temperatura.MetalPepitas;

/**
 * H3-F19 fix ronda 1: geometría pura y precomputada del modelo 3×3×9 de metal
 * fundido. Sin dependencias de Minecraft ni asignaciones en tiempo de render.
 *
 * <p>El modelo visual sigue siendo el aprobado: 9 capas de 3×3 pepitas. Las
 * capas completas (cada 9 pepitas) se funden en un único prisma 3×3×N de 6
 * caras con textura repetida; solo la capa superior incompleta (pepitas % 9)
 * se dibuja como vóxeles sueltos. Además se omite cualquier cara lateral
 * tapada por una celda vecina con capas suficientes.</p>
 */
public final class GeometriaMetalFundido {
    private GeometriaMetalFundido() {}

    public static final int CAPAS = MetalPepitas.CAPAS_VOXEL;      // 9
    public static final int ANCHO = MetalPepitas.ANCHO_VOXEL;      // 3
    public static final int MAX_PEPITAS = MetalPepitas.PEPITAS_BLOQUE; // 81

    /** Mismo orden de llenado que MetalPepitas.ORDEN_CAPA (x, z). */
    private static final int[] ORDEN_X = {0, 1, 1, 2, 0, 2, 0, 1, 2};
    private static final int[] ORDEN_Z = {0, 0, 1, 1, 1, 0, 2, 2, 2};

    /** Ocupación por (pepitas, capa): máscara de 9 bits con índice z*3+x. */
    private static final short[] MASCARA = new short[(MAX_PEPITAS + 1) * CAPAS];

    /** Direcciones de las 6 caras: 0 abajo, 1 arriba, 2 norte, 3 sur, 4 oeste, 5 este. */
    public static final int[] DX = {0, 0, 0, 0, -1, 1};
    public static final int[] DY = {-1, 1, 0, 0, 0, 0};
    public static final int[] DZ = {0, 0, -1, 1, 0, 0};

    static {
        for (int n = 1; n <= MAX_PEPITAS; n++) {
            for (int i = 0; i < n; i++) {
                int capa = i / ANCHO / ANCHO;
                int dentro = i % (ANCHO * ANCHO);
                int x = ORDEN_X[dentro];
                int z = ORDEN_Z[dentro];
                MASCARA[n * CAPAS + capa] |= (short) (1 << (z * ANCHO + x));
            }
        }
    }

    public static int normalizar(int pepitas) {
        return Math.max(0, Math.min(MAX_PEPITAS, pepitas));
    }

    /** Capas 3×3 completas que forman el prisma (0..9). */
    public static int capasCompletas(int pepitas) {
        return normalizar(pepitas) / (ANCHO * ANCHO);
    }

    /** Vóxeles sueltos en la capa superior incompleta (0..8). */
    public static int restoSuperior(int pepitas) {
        return normalizar(pepitas) % (ANCHO * ANCHO);
    }

    public static int voxelX(int dentroCapa) {
        return ORDEN_X[Math.max(0, Math.min(8, dentroCapa))];
    }

    public static int voxelZ(int dentroCapa) {
        return ORDEN_Z[Math.max(0, Math.min(8, dentroCapa))];
    }

    /** ¿La celda llena el vóxel (x, capa, z)? Sin asignaciones. */
    public static boolean ocupa(int pepitas, int capa, int x, int z) {
        if (capa < 0 || capa >= CAPAS || x < 0 || x >= ANCHO || z < 0 || z >= ANCHO) return false;
        int n = normalizar(pepitas);
        return (MASCARA[n * CAPAS + capa] & (1 << (z * ANCHO + x))) != 0;
    }

    /**
     * Culling del prisma: una cara lateral (2..5) se omite si el vecino de
     * esa dirección tiene al menos tantas capas completas como la celda
     * actual (su prisma tapa toda la cara). Las caras superior/inferior no se
     * ocultan entre celdas.
     */
    public static boolean prismaCaraCubierta(int pepitas, int cara, int vecinoPepitas) {
        if (cara < 2) return false;
        int capas = capasCompletas(pepitas);
        if (capas <= 0) return false;
        return capasCompletas(vecinoPepitas) >= capas;
    }

    /**
     * Visibilidad de una cara de un vóxel suelto de la capa superior
     * incompleta. Primero mira dentro de la propia celda (prisma inferior y
     * vóxeles vecinos de la misma capa); si la cara cae en el borde de la
     * celda, consulta la ocupación del vecino en esa misma capa.
     */
    public static boolean voxelCaraVisible(int pepitas, int capa, int x, int z, int cara,
                                           int vecinoOeste, int vecinoEste,
                                           int vecinoNorte, int vecinoSur) {
        int nx = x + DX[cara];
        int ny = capa + DY[cara];
        int nz = z + DZ[cara];
        if (nx >= 0 && nx < ANCHO && nz >= 0 && nz < ANCHO) {
            // Dentro del footprint 3×3: la cara solo se tapa si el vóxel
            // interno (de esta celda) está ocupado.
            return !ocupa(pepitas, ny, nx, nz);
        }
        // Cara lateral en el borde de la celda: consultar la celda vecina.
        if (cara == 4) return !ocupa(vecinoOeste, capa, ANCHO - 1, z);
        if (cara == 5) return !ocupa(vecinoEste, capa, 0, z);
        if (cara == 2) return !ocupa(vecinoNorte, capa, x, ANCHO - 1);
        if (cara == 3) return !ocupa(vecinoSur, capa, x, 0);
        return true;
    }

    /**
     * H3-F14 fix ronda 4: visibilidad vertical de un vóxel suelto contra las
     * celdas de arriba/abajo. Un vóxel de la capa superior se oculta contra la
     * capa 0 del vecino de arriba si éste ocupa esa columna; la cara inferior
     * solo puede tocar el techo del vecino de abajo si éste llena su capa 8
     * (vóxel superior en la misma columna).
     */
    public static boolean voxelCaraVisibleVertical(int pepitas, int capa, int x, int z, int cara,
                                                   int vecinoArriba, int vecinoAbajo) {
        if (cara == 1) return !ocupa(vecinoArriba, 0, x, z);
        if (cara == 0) return !ocupa(vecinoAbajo, CAPAS - 1, x, z);
        return true;
    }

    /**
     * H3-F14 fix ronda 4: culling completo de una cara del prisma fundido,
     * incluyendo las caras tapa/base (antes siempre dibujadas) y los vecinos
     * opacos (suelo, bloques sólidos). Un vecino lateral con capas completas
     * suficientes tapa toda la cara; hasta 9 capas (81 pepitas) del vecino de
     * abajo hacen falta para tapar la base, mientras que 1 capa (9 pepitas)
     * del vecino de arriba ya tapa la tapa si la celda no tiene resto suelto.
     */
    public static boolean prismaCaraTapada(int pepitas, int cara,
                                           int vecinoMismoNivel, boolean vecinoMismoNivelOpaco,
                                           int vecinoArriba, boolean vecinoArribaOpaco,
                                           int vecinoAbajo, boolean vecinoAbajoOpaco) {
        int n = normalizar(pepitas);
        int full = capasCompletas(n);
        if (full <= 0) return false;
        if (cara >= 2) {
            if (vecinoMismoNivelOpaco) return true;
            return capasCompletas(vecinoMismoNivel) >= full;
        }
        if (cara == 1) {
            // La tapa del prisma queda a la vista si hay vóxeles sueltos encima
            // (ellos cubren solo parte del footprint).
            if (restoSuperior(n) > 0) return false;
            if (vecinoArribaOpaco) return true;
            return capasCompletas(vecinoArriba) >= 1;
        }
        // cara 0 (base): solo un vecino inferior lleno (9 capas) o sólido la tapa.
        if (vecinoAbajoOpaco) return true;
        return capasCompletas(vecinoAbajo) >= CAPAS;
    }

    /**
     * H3-F14 fix ronda 4: descarta caras traseras respecto a la cámara antes
     * de escribir vértices (el GPU ya las descartaría con CULL, pero así se
     * ahorran transformación, color y ancho de banda de vértices).
     * {@code dxCam} = camX - blockX, etc.; la cara se dibuja si la cámara está
     * en su semieje exterior (plano de la cara incluido).
     */
    public static boolean caraFrenteCamara(int cara, double dxCam, double dyCam, double dzCam,
                                           float x0, float y0, float z0,
                                           float x1, float y1, float z1) {
        return switch (cara) {
            case 0 -> dyCam < y0;
            case 1 -> dyCam > y1;
            case 2 -> dzCam < z0;
            case 3 -> dzCam > z1;
            case 4 -> dxCam < x0;
            case 5 -> dxCam > x1;
            default -> true;
        };
    }

    /**
     * Número exacto de quads que dibuja una celda en un pase (prisma fundido
     * + vóxeles sueltos de la capa superior, ya con culling interno y entre
     * celdas). Sirve para pruebas unitarias de geometría.
     */
    public static int contarQuads(int pepitas, int vecinoOeste, int vecinoEste,
                                  int vecinoNorte, int vecinoSur) {
        int n = normalizar(pepitas);
        if (n <= 0) return 0;
        int full = capasCompletas(n);
        int resto = restoSuperior(n);
        int quads = 0;
        if (full > 0) {
            for (int cara = 0; cara < 6; cara++) {
                int vecino = switch (cara) {
                    case 2 -> vecinoNorte;
                    case 3 -> vecinoSur;
                    case 4 -> vecinoOeste;
                    case 5 -> vecinoEste;
                    default -> 0;
                };
                if (!prismaCaraCubierta(n, cara, vecino)) quads++;
            }
        }
        for (int d = 0; d < resto; d++) {
            int vx = voxelX(d);
            int vz = voxelZ(d);
            for (int cara = 0; cara < 6; cara++) {
                if (voxelCaraVisible(n, full, vx, vz, cara,
                        vecinoOeste, vecinoEste, vecinoNorte, vecinoSur)) {
                    quads++;
                }
            }
        }
        return quads;
    }

    /** Número de quads de la representación antigua (una cara por vóxel expuesto). */
    public static int contarQuadsPorVoxel(int pepitas) {
        int n = normalizar(pepitas);
        int quads = 0;
        for (int capa = 0; capa < CAPAS; capa++) {
            for (int x = 0; x < ANCHO; x++) {
                for (int z = 0; z < ANCHO; z++) {
                    if (!ocupa(n, capa, x, z)) continue;
                    for (int cara = 0; cara < 6; cara++) {
                        if (!ocupa(n, capa + DY[cara], x + DX[cara], z + DZ[cara])) quads++;
                    }
                }
            }
        }
        return quads;
    }
}
