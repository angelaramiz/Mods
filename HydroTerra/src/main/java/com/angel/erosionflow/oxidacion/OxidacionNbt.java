package com.angel.erosionflow.oxidacion;

import com.angel.erosionflow.items.ItemPepitaMetal;
import com.angel.erosionflow.materiales.AsociacionMaterial;
import com.angel.erosionflow.materiales.FormaMaterial;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.materiales.TablaMateriales;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import com.angel.erosionflow.temperatura.Termica;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * H3-F20: oxidación de ítems (lingotes, láminas, bloques y pepitas) en NBT.
 *
 * <p>Claves: {@code efOxidacion} (0–100 %), {@code efPerdidaMb} (déficit
 * acumulado en mB; 1 mB = 1 ítem de cascarilla) y {@code efPerdidaBaseMb}
 * (déficit al inicio del ciclo de oxidación actual). La masa perdida se
 * conserva como déficit del ítem limpio, de modo que limpiar no crea ni
 * destruye masa: el metal que falta se recuperó como cascarilla.</p>
 */
public final class OxidacionNbt {

    private OxidacionNbt() {}

    public static final String TAG_OXIDACION = "efOxidacion";
    public static final String TAG_PERDIDA_MB = "efPerdidaMb";
    public static final String TAG_PERDIDA_BASE_MB = "efPerdidaBaseMb";

    public static double oxidacion(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return 0.0;
        CompoundTag tag = stack.getTag();
        if (!tag.contains(TAG_OXIDACION)) return 0.0;
        return Oxidacion.limitarPorcentaje(tag.getDouble(TAG_OXIDACION));
    }

    public static int perdidaMb(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return 0;
        return Math.max(0, stack.getTag().getInt(TAG_PERDIDA_MB));
    }

    public static int perdidaBaseMb(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return 0;
        return Math.max(0, Math.min(perdidaMb(stack), stack.getTag().getInt(TAG_PERDIDA_BASE_MB)));
    }

    public static boolean tieneOxidacion(ItemStack stack) {
        return oxidacion(stack) > 1e-6;
    }

    public static boolean tieneDatos(ItemStack stack) {
        return tieneOxidacion(stack) || perdidaMb(stack) > 0;
    }

    /** Material del ítem si es un metal puro/aleación oxidable. */
    public static String materialId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        if (stack.getItem() instanceof ItemPepitaMetal) {
            return ItemPepitaMetal.material(stack);
        }
        String id = Termica.idItem(stack);
        return Materiales.asociacionDe(id).map(AsociacionMaterial::materialId).orElse("");
    }

    /** Forma del ítem (pepita = lingote unitario a efectos de masa). */
    public static FormaMaterial forma(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        if (stack.getItem() instanceof ItemPepitaMetal) return FormaMaterial.LINGOTE;
        String id = Termica.idItem(stack);
        return Materiales.asociacionDe(id).map(AsociacionMaterial::forma).orElse(null);
    }

    /** {@code true} si el ítem es un metal elaborado susceptible de oxidarse. */
    public static boolean esOxidable(ItemStack stack, TablaMateriales tabla) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.getItem() instanceof ItemPepitaMetal) {
            String mid = ItemPepitaMetal.material(stack);
            Material m = tabla == null ? Materiales.porId(mid).orElse(null)
                    : tabla.porId(mid).orElse(null);
            return m != null && m.esMetalElaborado() && m.oxidacion() != null
                    && m.oxidacion().puedeOxidar();
        }
        FormaMaterial forma = forma(stack);
        if (forma != FormaMaterial.LINGOTE && forma != FormaMaterial.LAMINA
                && forma != FormaMaterial.BLOQUE && forma != FormaMaterial.MARCO) {
            return false;
        }
        String mid = materialId(stack);
        Material m = tabla == null ? Materiales.porId(mid).orElse(null)
                : tabla.porId(mid).orElse(null);
        return m != null && m.esMetalElaborado() && m.oxidacion() != null
                && m.oxidacion().puedeOxidar();
    }

    /** Masa unitaria del ítem en mB (pepita = 16, lingote/lámina = 144, bloque = 1296). */
    public static double masaUnitariaMb(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0.0;
        if (stack.getItem() instanceof ItemPepitaMetal) return 16.0;
        return ModeloTemperatura.masaMbDe(Termica.idItem(stack));
    }

    /** Avanza la oxidación del ítem si está caliente y expuesto. */
    public static double avanzarItem(ItemStack stack, Material material, double tempC,
                                     double dtSeg, boolean expuestoAire, boolean bajoAgua,
                                     double perdidaMaxFrac) {
        if (stack == null || stack.isEmpty() || material == null) return 0.0;
        double antes = oxidacion(stack);
        double nueva = Oxidacion.avanzar(antes, material, tempC, dtSeg,
                expuestoAire, bajoAgua);
        if (nueva <= antes + 1e-9) return antes;
        double masa = masaUnitariaMb(stack);
        int base = perdidaBaseMb(stack);
        int objetivo = Oxidacion.perdidaTotalMb(masa, base, nueva, perdidaMaxFrac);
        int perdida = Math.max(perdidaMb(stack), objetivo);
        escribir(stack, nueva, perdida, base);
        return nueva;
    }

    /** Escribe oxidación recalculando la pérdida desde la masa unitaria del ítem. */
    public static void escribirConPerdida(ItemStack stack, double oxidacion, int baseMb,
                                          double perdidaMaxFrac) {
        if (stack == null || stack.isEmpty()) return;
        double ox = Oxidacion.limitarPorcentaje(oxidacion);
        int base = Math.max(0, baseMb);
        int perdida = Oxidacion.perdidaTotalMb(masaUnitariaMb(stack), base, ox, perdidaMaxFrac);
        escribir(stack, ox, perdida, base);
    }

    public static void escribir(ItemStack stack, double oxidacion, int perdidaMb, int baseMb) {
        if (stack == null || stack.isEmpty()) return;
        double ox = Oxidacion.limitarPorcentaje(oxidacion);
        int perdida = Math.max(0, perdidaMb);
        int base = Math.max(0, Math.min(perdida, baseMb));
        if (ox <= 0.0 && perdida <= 0) {
            quitar(stack);
            return;
        }
        CompoundTag tag = stack.getOrCreateTag();
        if (ox > 0.0) tag.putDouble(TAG_OXIDACION, ox);
        else tag.remove(TAG_OXIDACION);
        if (perdida > 0) tag.putInt(TAG_PERDIDA_MB, perdida);
        else tag.remove(TAG_PERDIDA_MB);
        if (base > 0) tag.putInt(TAG_PERDIDA_BASE_MB, base);
        else tag.remove(TAG_PERDIDA_BASE_MB);
    }

    /** Cascarilla que soltaría UNA unidad del ítem en el ciclo actual (mB). */
    public static int cicloMb(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0;
        double frac = OxidacionTermica.perdidaMaxima();
        return Oxidacion.perdidaCicloMb(masaUnitariaMb(stack), perdidaBaseMb(stack),
                oxidacion(stack), frac);
    }

    /** Limpia la oxidación del ítem y devuelve la cascarilla del ciclo actual (mB=ítems). */
    public static int limpiarItem(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return 0;
        int perdida = perdidaMb(stack);
        int base = perdidaBaseMb(stack);
        int ciclo = Math.max(0, perdida - base);
        escribir(stack, 0.0, perdida, perdida);
        return ciclo;
    }

    public static void quitar(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return;
        CompoundTag tag = stack.getTag();
        tag.remove(TAG_OXIDACION);
        tag.remove(TAG_PERDIDA_MB);
        tag.remove(TAG_PERDIDA_BASE_MB);
        if (tag.isEmpty()) stack.setTag(null);
    }

    public static void fijarDesdeDato(ItemStack stack, OxidacionMundo.Dato dato) {
        if (stack == null || stack.isEmpty() || dato == null) return;
        escribir(stack, dato.oxidacion, dato.perdidaMb, dato.perdidaBaseMb);
    }

    public static OxidacionMundo.Dato aDato(ItemStack stack) {
        return new OxidacionMundo.Dato(oxidacion(stack), perdidaMb(stack), perdidaBaseMb(stack));
    }
}
