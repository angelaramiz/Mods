package com.angel.erosionflow.atmos;

import java.util.ArrayList;
import java.util.List;

/**
 * Matemática pura de chimeneas (H6-F3): cuánto dispersa una chimenea según
 * su altura, en cuántos chunks reparte a favor del viento y cómo se conserva
 * la masa. La chimenea NO elimina contaminación: solo la reparte; el filtro
 * es quien captura (antes de este reparto).
 */
public final class Humos {
    private Humos() {}

    public static final int ALTURA_MAX_DEFECTO = 32;
    /** Dispersión máxima por altura (80 % se va a los chunks a favor del viento). */
    public static final float DISPERSION_MAX = 0.80f;
    /** Fracción de dispersión por bloque de altura y factor unitario. */
    public static final float DISPERSION_POR_BLOQUE = 0.04f;

    public record Reparto(int dx, int dz, Emisiones.Tasa tasa) {}

    /** Fracción de la emisión que sale del chunk local para una altura dada. */
    public static float dispersionParaAltura(int altura, float factorVariante, int maxAltura) {
        if (altura <= 0) return 0f;
        int tope = Math.max(1, Math.min(altura, maxAltura));
        float factor = factorVariante <= 0 ? 1f : factorVariante;
        return Math.min(DISPERSION_MAX, DISPERSION_POR_BLOQUE * factor * tope);
    }

    /** Número de chunks a favor del viento en los que se reparte la emisión. */
    public static int alcance(int altura, int maxAltura) {
        if (altura <= 0) return 0;
        int tope = Math.max(1, Math.min(altura, maxAltura));
        return 1 + Math.min(4, tope / 8);
    }

    /** Dirección de rejilla dominante del viento (uno de 8 vecinos). */
    public static int[] direccionRejilla(float anguloRad) {
        int dx = (int) Math.round(Math.cos(anguloRad));
        int dz = (int) Math.round(Math.sin(anguloRad));
        if (dx == 0 && dz == 0) dx = 1;
        return new int[]{dx, dz};
    }

    /** Offsets de chunk a favor del viento, en orden creciente de distancia. */
    public static List<int[]> offsetsDispersion(float anguloRad, int altura, int maxAltura) {
        int k = alcance(altura, maxAltura);
        if (k <= 0) return List.of();
        int[] dir = direccionRejilla(anguloRad);
        List<int[]> out = new ArrayList<>(k);
        for (int i = 1; i <= k; i++) out.add(new int[]{dir[0] * i, dir[1] * i});
        return out;
    }

    /**
     * Reparte una tasa entre el chunk local y los chunks a favor del viento.
     * Si {@code obstruida} o la altura es 0, todo queda en el chunk local.
     * La suma de todos los repartos es exactamente la tasa de entrada.
     */
    public static List<Reparto> repartir(Emisiones.Tasa entrada, int altura,
                                         float factorVariante, float anguloViento,
                                         int maxAltura, boolean obstruida) {
        if (entrada == null || entrada.vacia()) return List.of();
        if (obstruida || altura <= 0) {
            return List.of(new Reparto(0, 0, entrada));
        }
        float dispersion = dispersionParaAltura(altura, factorVariante, maxAltura);
        int[] dir = direccionRejilla(anguloViento);
        int k = alcance(altura, maxAltura);
        int[] in = entrada.aArreglo();
        int[][] out = new int[k + 1][in.length]; // 0 = local; 1..k downwind
        for (int g = 0; g < in.length; g++) {
            int v = in[g];
            if (v <= 0) continue;
            int local = Math.round(v * (1f - dispersion));
            int restante = v - local;
            out[0][g] = local;
            if (restante <= 0 || k <= 0) {
                out[0][g] = v;
                continue;
            }
            // Pesos decrecientes con la distancia: k, k-1, ..., 1.
            int sumaPesos = k * (k + 1) / 2;
            int repartido = 0;
            for (int j = 0; j < k; j++) {
                int peso = k - j;
                int cuota = (int) ((long) restante * peso / sumaPesos);
                out[j + 1][g] = cuota;
                repartido += cuota;
            }
            // El redondeo sobrante va al chunk más cercano a favor del viento.
            if (repartido < restante) out[1][g] += restante - repartido;
        }
        List<Reparto> res = new ArrayList<>(k + 1);
        for (int j = 0; j <= k; j++) {
            Emisiones.Tasa t = Emisiones.Tasa.deArreglo(out[j]);
            if (t.vacia()) continue;
            int dx = j == 0 ? 0 : dir[0] * j;
            int dz = j == 0 ? 0 : dir[1] * j;
            res.add(new Reparto(dx, dz, t));
        }
        return res;
    }

    /** Total de una lista de repartos (para pruebas de conservación). */
    public static Emisiones.Tasa sumar(List<Reparto> repartos) {
        Emisiones.Tasa total = Emisiones.Tasa.VACIA;
        for (Reparto r : repartos) total = total.mas(r.tasa());
        return total;
    }
}
