package com.angel.erosionflow.cobre;

import java.util.function.ToDoubleFunction;

/**
 * Validación pura de una estructura de marcos (H18-F5). Comprueba altura,
 * carga y temperatura máxima en el límite exacto (válida) y por encima
 * (inválida), usando los límites del tier más bajo y devolviendo el bloque
 * exacto que causa el fallo.
 */
public final class ValidadorEstructura {
    private ValidadorEstructura() {}

    public enum Motivo {
        OK, SIN_MARCOS, ALTURA, CARGA, TEMPERATURA;

        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
        public String translationKey() { return "motivo.erosionflow." + id(); }
    }

    public record Resultado(boolean valida, Motivo motivo, TierMarco tier, LimitesEstructura limites,
                            int altura, int carga, double tempMaxC,
                            boolean tieneFallo, int falloX, int falloY, int falloZ) {
        public static Resultado sinMarcos(int x, int y, int z) {
            LimitesEstructura l = LimitesEstructura.paraTier(TierMarco.COBRE);
            return new Resultado(false, Motivo.SIN_MARCOS, null, l, 0, 0,
                    20.0, true, x, y, z);
        }
    }

    public static Resultado validar(EstructuraMarco est, ToDoubleFunction<EstructuraMarco.Marco> temperatura) {
        if (est == null || est.marcos().isEmpty()) {
            return Resultado.sinMarcos(0, 0, 0);
        }
        TierMarco tier = est.tierEfectivo();
        LimitesEstructura limites = LimitesEstructura.combinar(est.tiers());
        if (limites == null) return Resultado.sinMarcos(est.marcos().get(0).x(),
                est.marcos().get(0).y(), est.marcos().get(0).z());
        int altura = est.altura();
        int carga = est.cargaTotal();
        double tempMax = 20.0;
        EstructuraMarco.Marco marcoMasCaliente = est.marcos().get(0);
        for (EstructuraMarco.Marco m : est.marcos()) {
            double t = temperatura == null ? 20.0 : temperatura.applyAsDouble(m);
            if (!Double.isFinite(t)) t = 20.0;
            if (t > tempMax) {
                tempMax = t;
                marcoMasCaliente = m;
            }
        }
        // 1) Altura por encima del límite.
        if (altura > limites.alturaMax()) {
            EstructuraMarco.Marco top = est.marcos().get(0);
            for (EstructuraMarco.Marco m : est.marcos()) {
                if (m.y() > top.y()) top = m;
            }
            return new Resultado(false, Motivo.ALTURA, tier, limites, altura, carga, tempMax,
                    true, top.x(), top.y(), top.z());
        }
        // 2) Carga total por encima del límite.
        if (carga > limites.cargaMax()) {
            int fx, fy, fz;
            if (!est.carga().isEmpty()) {
                EstructuraMarco.Pos top = est.carga().get(0);
                for (EstructuraMarco.Pos p : est.carga()) if (p.y() > top.y()) top = p;
                fx = top.x(); fy = top.y(); fz = top.z();
            } else {
                EstructuraMarco.Marco top = est.marcos().get(0);
                for (EstructuraMarco.Marco m : est.marcos()) if (m.y() > top.y()) top = m;
                fx = top.x(); fy = top.y(); fz = top.z();
            }
            return new Resultado(false, Motivo.CARGA, tier, limites, altura, carga, tempMax,
                    true, fx, fy, fz);
        }
        // 3) Temperatura por encima del límite (300 °C exactos es válido).
        if (tempMax > limites.tempMaxC() + 1e-9) {
            return new Resultado(false, Motivo.TEMPERATURA, tier, limites, altura, carga, tempMax,
                    true, marcoMasCaliente.x(), marcoMasCaliente.y(), marcoMasCaliente.z());
        }
        return new Resultado(true, Motivo.OK, tier, limites, altura, carga, tempMax, false, 0, 0, 0);
    }
}
