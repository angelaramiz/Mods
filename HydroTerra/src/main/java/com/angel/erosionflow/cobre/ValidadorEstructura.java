package com.angel.erosionflow.cobre;

import java.util.List;
import java.util.function.ToDoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Validación pura de una estructura de marcos (H18-F5). Comprueba altura,
 * carga y temperatura máxima en el límite exacto (válida) y por encima
 * (inválida), usando los límites del tier más bajo y devolviendo el bloque
 * exacto que causa el fallo.
 */
public final class ValidadorEstructura {
    private ValidadorEstructura() {}

    public enum Motivo {
        OK, SIN_MARCOS, ALTURA, CARGA, TEMPERATURA, SILICE, PATRON;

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

    /**
     * Resultado de validar el multibloque Bessemer (H12-F2). Extiende la API
     * de H18: si falta sílice o hay un bloque incorrecto en el revestimiento
     * se indica la causa exacta, el bloque hallado y sus coordenadas.
     */
    public record ResultadoBessemer(boolean valida, Motivo motivo, boolean faltaSilice,
                                    int falloX, int falloY, int falloZ,
                                    String falloBloqueKey, String esperadoKey,
                                    int siliceOk, int siliceTotal) {
        public boolean tieneFallo() {
            return falloX != 0 || falloY != 0 || falloZ != 0;
        }
    }

    /** Valida el patrón Bessemer contra el mundo (o un lector de prueba). */
    public static ResultadoBessemer validarBessemer(List<com.angel.erosionflow.bessemer.BessemerEstructura.Celda> celdas,
                                                     BlockPos controlador, Direction facing,
                                                     java.util.function.Function<BlockPos, String> lector) {
        if (celdas == null || celdas.isEmpty() || controlador == null) {
            return new ResultadoBessemer(false, Motivo.PATRON, false,
                    controlador == null ? 0 : controlador.getX(),
                    controlador == null ? 0 : controlador.getY(),
                    controlador == null ? 0 : controlador.getZ(),
                    "minecraft:air", "", 0, 0);
        }
        int siliceOk = 0, siliceTotal = 0;
        boolean falloSilice = false;
        BlockPos posSilice = null;
        String halladoSilice = null;
        BlockPos posOtro = null;
        String halladoOtro = null;
        String esperadoOtro = null;
        for (com.angel.erosionflow.bessemer.BessemerEstructura.Celda c : celdas) {
            boolean esSilice = c.silice() || com.angel.erosionflow.bessemer.BessemerEstructura.SILICE.equals(c.bloque());
            if (esSilice) siliceTotal++;
            BlockPos p = com.angel.erosionflow.bessemer.BessemerEstructura.posMundo(
                    controlador, facing, c.x(), c.y(), c.z());
            String hallado = lector == null ? null : lector.apply(p);
            if (hallado == null || hallado.isEmpty()) hallado = "minecraft:air";
            if (c.bloque().equals(hallado)) {
                if (esSilice) siliceOk++;
                continue;
            }
            if (esSilice) {
                if (!falloSilice) {
                    falloSilice = true;
                    posSilice = p;
                    halladoSilice = hallado;
                }
            } else if (posOtro == null) {
                posOtro = p;
                halladoOtro = hallado;
                esperadoOtro = c.bloque();
            }
        }
        if (falloSilice) {
            return new ResultadoBessemer(false, Motivo.SILICE, true,
                    posSilice.getX(), posSilice.getY(), posSilice.getZ(),
                    halladoSilice, com.angel.erosionflow.bessemer.BessemerEstructura.SILICE,
                    siliceOk, siliceTotal);
        }
        if (posOtro != null) {
            return new ResultadoBessemer(false, Motivo.PATRON, false,
                    posOtro.getX(), posOtro.getY(), posOtro.getZ(),
                    halladoOtro, esperadoOtro, siliceOk, siliceTotal);
        }
        return new ResultadoBessemer(true, Motivo.OK, false, 0, 0, 0, "", "", siliceOk, siliceTotal);
    }
}