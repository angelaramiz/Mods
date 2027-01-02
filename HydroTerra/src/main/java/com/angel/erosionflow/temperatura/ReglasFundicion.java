package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.FormaMaterial;
import com.angel.erosionflow.materiales.Material;

import java.util.Set;

/**
 * H3-F13 «Fusión por cualquier fuente de calor»: regla pura, sin Minecraft,
 * que decide cuándo un bloque de metal elaborado debe fundirse por su propia
 * temperatura (venga de lava, horno, convertidor, crisol, comando o
 * conducción del motor térmico).
 *
 * <p>Solo se funden asociaciones de material de tipo metal elaborado en forma
 * de bloque, marco o lámina. Los minerales crudos (MENA), metales nativos,
 * polvos y no metales nunca se funden por esta vía. Los bloques estructurales
 * protegidos (casco del Bessemer, hornos, canales, crisoles, ladrillos
 * refractarios...) tampoco, aunque su id llegara a asociarse.</p>
 *
 * <p>Masa conservada: un bloque entero (1,296 mB) se convierte en el bloque de
 * fluido fundido del material si existe; cualquier otra masa (marco de cobre
 * de 576 mB, lámina de 144 mB) o un material sin fluido registrado suelta una
 * gota de {@code ItemGotaFundida} con exactamente su masa.</p>
 */
public final class ReglasFundicion {

    private ReglasFundicion() {}

    public enum Via {
        NADA,
        BLOQUE_FUNDIDO,
        GOTA_FUNDIDA
    }

    public record Resultado(Via via, String materialId, double masaMb) {
        public boolean funde() {
            return via != Via.NADA;
        }
    }

    public static final Resultado NADA = new Resultado(Via.NADA, "", 0.0);

    /** Bloques estructurales que nunca deben fundirse por temperatura propia ni heredada. */
    private static final Set<String> ESTRUCTURALES_PROTEGIDOS = Set.of(
            "erosionflow:riveted_steel_plate",
            "erosionflow:clay_kiln",
            "erosionflow:casting_channel",
            "erosionflow:bessemer_controller",
            "erosionflow:bessemer_air_box",
            "erosionflow:bessemer_tuyere",
            "erosionflow:bessemer_valve",
            "erosionflow:bessemer_slag_outlet",
            "erosionflow:bessemer_mouth",
            "erosionflow:crucible",
            "erosionflow:refractory_crucible",
            "erosionflow:fire_clay_bricks",
            "erosionflow:silica_bricks",
            "erosionflow:magnesia_bricks",
            "erosionflow:mold_ingot",
            "erosionflow:mold_plate",
            "erosionflow:mold_block",
            "erosionflow:frame_controller",
            "erosionflow:steam_blower",
            "erosionflow:bellows"
    );

    public static boolean esEstructuralProtegido(String id) {
        return id != null && ESTRUCTURALES_PROTEGIDOS.contains(id);
    }

    /** Formas de bloque que pueden fundirse por calor (no ítems sueltos). */
    public static boolean esFormaFundible(FormaMaterial forma) {
        return forma == FormaMaterial.BLOQUE
                || forma == FormaMaterial.MARCO
                || forma == FormaMaterial.LAMINA;
    }

    /** ¿Debe fundirse este bloque a esta temperatura? */
    public static boolean debeFundir(String bloqueId, FormaMaterial forma, Material material, double tempC) {
        if (bloqueId == null || esEstructuralProtegido(bloqueId)) return false;
        if (!esFormaFundible(forma)) return false;
        if (material == null || !material.esMetalElaborado()) return false;
        if (!Double.isFinite(tempC)) return false;
        return tempC >= material.fusionMaxC();
    }

    /**
     * Decide la vía de fusión conservando la masa.
     *
     * @param hayBloqueFundido true si el material tiene un bloque de fluido
     *                         fundido registrado en {@code EFFluids}
     */
    public static Resultado evaluar(String bloqueId, FormaMaterial forma, Material material,
                                    double tempC, boolean hayBloqueFundido) {
        if (!debeFundir(bloqueId, forma, material, tempC)) return NADA;
        double masa = ModeloTemperatura.masaMb(forma);
        boolean bloqueEntero = Math.abs(masa - ModeloTemperatura.MASA_BLOQUE_MB) < 1e-6;
        Via via = (hayBloqueFundido && bloqueEntero) ? Via.BLOQUE_FUNDIDO : Via.GOTA_FUNDIDA;
        return new Resultado(via, material.id(), masa);
    }
}
