package com.angel.erosionflow.atmos;

/**
 * Filtros de chimenea (H6-F3): capturan una fracción documentada de polvo,
 * CO y SO2 (no CO2 ni otros gases), tienen capacidad finita y al llenarse
 * dejan de capturar hasta que el jugador retira los subproductos. Puro.
 */
public final class Filtros {
    private Filtros() {}

    public enum TipoFiltro {
        /**
         * Filtro de ceniza (preindustrial, H10): malla/lecho de carbón vegetal;
         * captura casi todo el polvo, algo de CO y poco SO2.
         */
        CENIZA("filter_ash", EraContaminacion.FILTRO_CENIZA, 240, 0.85f, 0.25f, 0.20f),
        /**
         * Filtro de azufre (Primera Revolución Industrial, H11): lavado
         * químico con placas de acero; captura casi todo el SO2 y más CO.
         */
        AZUFRE("filter_sulfur", EraContaminacion.FILTRO_AZUFRE, 300, 0.60f, 0.40f, 0.85f);

        public final String id;
        public final EraContaminacion era;
        public final int capacidad;
        public final float capturaPolvo;
        public final float capturaCO;
        public final float capturaSO2;

        TipoFiltro(String id, EraContaminacion era, int capacidad,
                   float capturaPolvo, float capturaCO, float capturaSO2) {
            this.id = id;
            this.era = era;
            this.capacidad = capacidad;
            this.capturaPolvo = capturaPolvo;
            this.capturaCO = capturaCO;
            this.capturaSO2 = capturaSO2;
        }
    }

    /** Resultado de un paso de captura: gas que sale y estado acumulado. */
    public record Captura(Emisiones.Tasa restante, Emisiones.Tasa capturado,
                          int carga, int polvo, int so2, int co) {}

    /** Captura según las proporciones del filtro, con tope de capacidad. */
    public static Captura capturar(TipoFiltro tipo, Emisiones.Tasa entrada,
                                   int carga, int polvo, int so2, int co) {
        if (tipo == null || entrada == null || entrada.vacia()) {
            return new Captura(entrada == null ? Emisiones.Tasa.VACIA : entrada,
                    Emisiones.Tasa.VACIA, carga, polvo, so2, co);
        }
        int hueco = tipo.capacidad - carga;
        if (hueco <= 0) {
            return new Captura(entrada, Emisiones.Tasa.VACIA, carga, polvo, so2, co);
        }
        int[] v = entrada.aArreglo();
        int[] cap = new int[v.length];
        int quedan = hueco;
        // Prioridad de captura: SO2, luego CO, luego polvo (hasta agotar hueco).
        int cSo2 = Math.min(quedan, Math.round(v[AtmosGas.SO2.index] * tipo.capturaSO2));
        if (v[AtmosGas.SO2.index] > 0 && cSo2 == 0) cSo2 = 0;
        cSo2 = Math.min(cSo2, Math.min(v[AtmosGas.SO2.index], quedan));
        quedan -= cSo2;
        int cCo = Math.min(quedan, Math.round(v[AtmosGas.CO.index] * tipo.capturaCO));
        cCo = Math.min(cCo, Math.min(v[AtmosGas.CO.index], quedan));
        quedan -= cCo;
        int cDust = Math.min(quedan, Math.round(v[AtmosGas.DUST.index] * tipo.capturaPolvo));
        cDust = Math.min(cDust, Math.min(v[AtmosGas.DUST.index], quedan));
        cap[AtmosGas.SO2.index] = cSo2;
        cap[AtmosGas.CO.index] = cCo;
        cap[AtmosGas.DUST.index] = cDust;
        int[] resto = v.clone();
        resto[AtmosGas.SO2.index] -= cSo2;
        resto[AtmosGas.CO.index] -= cCo;
        resto[AtmosGas.DUST.index] -= cDust;
        int total = cSo2 + cCo + cDust;
        return new Captura(Emisiones.Tasa.deArreglo(resto), Emisiones.Tasa.deArreglo(cap),
                carga + total, polvo + cDust, so2 + cSo2, co + cCo);
    }

    /** Subproductos al retirar: escoria/ceniza por polvo y residuo de azufre por SO2. */
    public static int escoriaDe(int polvoCapturado) {
        return Math.max(0, polvoCapturado) / 80;
    }

    public static int azufreDe(int so2Capturado) {
        return Math.max(0, so2Capturado) / 30;
    }
}
