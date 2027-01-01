package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.FormaMaterial;
import com.angel.erosionflow.materiales.Material;

import java.util.Set;

/**
 * Reglas de contacto con lava (H3-F6):
 * <ul>
 *   <li>La mena (incluidos minerales crudos) se vuelve escoria y nunca metal.</li>
 *   <li>Ningún polvo se convierte en metal; los de mena/concentrado se vuelven
 *       escoria y los carbonosos se queman.</li>
 *   <li>Solo el metal ya elaborado (lingote, lámina, bloque) se funde, y solo
 *       si la lava alcanza su punto de fusión (para rangos, puntoFusionMaxC).</li>
 *   <li>La escoria no puede volver a mena ni fundirse para obtener metal.</li>
 * </ul>
 */
public final class ReglasLava {

    private ReglasLava() {}

    public enum Resultado {
        NADA,          // no le pasa nada (roca no metálica, etc.)
        CALIENTA,      // metal que aún no alcanza la fusión: se calienta, no se destruye
        ESCORIA,       // se convierte en escoria (sin valor metálico)
        FUNDIDO,       // metal ya elaborado que pasa a líquido
        SE_QUEMA,      // carbonosos que se consumen en la lava
        SE_DISUELVE    // sales/otros que se disuelven y desaparecen
    }

    /** Polvos de mena, concentrados y ganga que se vitrifican en escoria. */
    private static final Set<String> POLVOS_A_ESCORIA = Set.of(
            "erosionflow:iron_powder", "erosionflow:copper_powder", "erosionflow:tin_powder",
            "erosionflow:bauxite_powder", "erosionflow:silver_powder", "erosionflow:lead_powder",
            "erosionflow:zinc_powder", "erosionflow:nickel_powder", "erosionflow:cobalt_powder",
            "erosionflow:magnesium_powder", "erosionflow:impure_gold_powder",
            "erosionflow:small_uranium_oxide_pile", "erosionflow:stone_dust",
            "erosionflow:mineral_dust", "erosionflow:deep_mineral_dust");

    private static final Set<String> POLVOS_QUE_SE_QUEMAN = Set.of(
            "erosionflow:coal_powder", "erosionflow:coke", "erosionflow:medium_coke_pile");

    public static boolean esEscoria(String id) {
        return id != null && (id.equals("erosionflow:slag") || id.equals("erosionflow:slag_block"));
    }

    public static boolean esPolvoDeMenaOConcentrado(String id) {
        return id != null && POLVOS_A_ESCORIA.contains(id);
    }

    public static boolean esPolvoCombustible(String id) {
        return id != null && POLVOS_QUE_SE_QUEMAN.contains(id);
    }

    /** Evaluación para un ítem suelto en contacto con lava de temperatura dada. */
    public static Resultado evaluarItem(String id, FormaMaterial forma, Material material, double lavaTempC) {
        if (id == null || forma == null) return Resultado.NADA;
        if (esEscoria(id)) return Resultado.NADA;
        if (forma.esMena()) return Resultado.ESCORIA;
        if (forma.esMetalNativo()) {
            // H18: el cobre nativo en lava se oxida a escoria, nunca da cobre por atajo.
            return Resultado.ESCORIA;
        }
        if (forma == FormaMaterial.POLVO) {
            if (POLVOS_A_ESCORIA.contains(id)) return Resultado.ESCORIA;
            if (POLVOS_QUE_SE_QUEMAN.contains(id)) return Resultado.SE_QUEMA;
            if (id.equals("erosionflow:salt")) return Resultado.SE_DISUELVE;
            return Resultado.NADA;
        }
        if (forma.fundible()) {
            if (material == null || !material.esMetalElaborado()) return Resultado.NADA;
            if (!Double.isFinite(lavaTempC)) return Resultado.CALIENTA;
            return lavaTempC >= material.fusionMaxC() ? Resultado.FUNDIDO : Resultado.CALIENTA;
        }
        return Resultado.NADA;
    }

    /** Evaluación para un bloque colocado en contacto con lava. */
    public static Resultado evaluarBloque(String id, FormaMaterial forma, Material material, double lavaTempC) {
        if (esEscoria(id)) return Resultado.NADA;
        if (forma == FormaMaterial.MENA || forma.esMetalNativo()) return Resultado.ESCORIA;
        if (forma.esMarco()) {
            // El marco lo vigila el motor térmico: se registra para conducir calor
            // y se funde a su punto (1,085 °C) conservando sus 576 mB de cobre.
            return Resultado.CALIENTA;
        }
        if (forma == FormaMaterial.BLOQUE) {
            if (material == null || !material.esMetalElaborado()) return Resultado.NADA;
            if (!Double.isFinite(lavaTempC)) return Resultado.CALIENTA;
            return lavaTempC >= material.fusionMaxC() ? Resultado.FUNDIDO : Resultado.CALIENTA;
        }
        return Resultado.NADA;
    }

    /** Masa en mB de la forma (144 lingote/lámina, 1,296 bloque). */
    public static double masaMb(FormaMaterial forma) {
        return ModeloTemperatura.masaMb(forma);
    }

    /** Un resultado de escoria nunca produce metal. */
    public static boolean produceMetal(Resultado r) {
        return r == Resultado.FUNDIDO;
    }
}
