package com.angel.erosionflow.atmos;

import java.util.Arrays;

/** Reglas puras de sincronización de aire al cliente (H6-F2). */
public final class SincronizacionAire {
    private SincronizacionAire() {}

    /**
     * ¿Cambió el chunk de forma relevante respecto a lo último enviado?
     * Solo se sincronizan chunks contaminados y solo cuando cambian.
     */
    public static boolean cambioRelevante(int[] antes, int[] despues) {
        int[] a = antes == null ? new int[AtmosGas.values().length] : antes;
        int[] b = despues == null ? new int[AtmosGas.values().length] : despues;
        if (a.length != b.length) {
            int n = Math.max(a.length, b.length);
            for (int i = 0; i < n; i++) {
                int va = i < a.length ? a[i] : 0;
                int vb = i < b.length ? b[i] : 0;
                if (va != vb) return true;
            }
            return false;
        }
        return !Arrays.equals(a, b);
    }

    /** ¿Hay algo que enviar? (algún gas distinto de cero). */
    public static boolean contaminado(int[] levels) {
        if (levels == null) return false;
        for (int v : levels) if (v != 0) return true;
        return false;
    }
}
