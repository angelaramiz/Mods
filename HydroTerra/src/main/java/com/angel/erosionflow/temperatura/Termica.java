package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Guardado y lectura de temperatura en °C sobre objetos de Minecraft
 * (H3-F1): {@link ItemStack}, {@link BlockEntity} y {@link FluidStack}.
 *
 * <p>La ausencia de datos significa temperatura ambiente (20 °C). Lo único
 * que se guarda es la muestra (temperatura y tick de juego); la temperatura
 * actual se calcula de forma analítica al consultarla, sin tick por ítem.
 * Al volver al ambiente se borran las claves NBT para que los objetos
 * equivalentes vuelvan a apilarse.</p>
 */
public final class Termica {

    private Termica() {}

    public static final String TAG_TEMP = DatosTermicos.TAG_TEMP;
    public static final String TAG_TICK = DatosTermicos.TAG_TICK;

    // ------------------------------------------------------------------
    // ItemStack
    // ------------------------------------------------------------------

    public static String idItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return key == null ? "" : key.toString();
    }

    /** τ de un ítem según su id, la tabla activa y el multiplicador global. */
    public static double tauItem(ItemStack stack, double velocidad) {
        return ModeloTemperatura.tauTicksObjeto(
                idItem(stack), Materiales.tablaActiva(), velocidad);
    }

    public static boolean tieneTemperatura(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.hasTag()
                && stack.getTag().contains(TAG_TEMP);
    }

    /** Temperatura almacenada sin aplicar tiempo (para inspección rápida). */
    public static double temperaturaCrudaItem(ItemStack stack) {
        if (!tieneTemperatura(stack)) return ModeloTemperatura.AMBIENTE_C;
        double t = stack.getTag().getDouble(TAG_TEMP);
        return Double.isFinite(t) ? Math.max(ModeloTemperatura.AMBIENTE_C, t)
                : ModeloTemperatura.AMBIENTE_C;
    }

    /** Temperatura actual del ítem en °C (calculada al consultar). */
    public static double leerTemperaturaItem(ItemStack stack, long ahora, double velocidad) {
        if (!tieneTemperatura(stack)) return ModeloTemperatura.AMBIENTE_C;
        CompoundTag tag = stack.getTag();
        double t0 = tag.getDouble(TAG_TEMP);
        if (!Double.isFinite(t0) || t0 <= ModeloTemperatura.AMBIENTE_C) {
            return ModeloTemperatura.AMBIENTE_C;
        }
        long tick = tag.getLong(TAG_TICK);
        long dt = Math.max(0L, ahora - tick);
        double tau = tauItem(stack, velocidad);
        return ModeloTemperatura.enfriar(t0, ModeloTemperatura.AMBIENTE_C, dt, tau);
    }

    /** Como {@link #leerTemperaturaItem} con el multiplicador global de config. */
    public static double leerTemperaturaItem(ItemStack stack, long ahora) {
        return leerTemperaturaItem(stack, ahora, EFConfig.velocidadTermica());
    }

    /** Fija la temperatura del ítem; si es ambiente limpia el NBT. */
    public static void escribirTemperaturaItem(ItemStack stack, double tempC, long ahora) {
        if (stack == null || stack.isEmpty()) return;
        if (!Double.isFinite(tempC) || tempC <= ModeloTemperatura.AMBIENTE_C + 0.5) {
            quitarTemperaturaItem(stack);
            return;
        }
        CompoundTag tag = stack.getOrCreateTag();
        tag.putDouble(TAG_TEMP, tempC);
        tag.putLong(TAG_TICK, ahora);
    }

    /** Calcula la temperatura actual, actualiza la muestra y limpia si ya es ambiente. */
    public static double actualizarTemperaturaItem(ItemStack stack, long ahora, double velocidad) {
        if (stack == null || stack.isEmpty()) return ModeloTemperatura.AMBIENTE_C;
        double t = leerTemperaturaItem(stack, ahora, velocidad);
        escribirTemperaturaItem(stack, t, ahora);
        return t;
    }

    public static double actualizarTemperaturaItem(ItemStack stack, long ahora) {
        return actualizarTemperaturaItem(stack, ahora, EFConfig.velocidadTermica());
    }

    /** Borra la temperatura y, si el CompoundTag queda vacío, lo elimina para apilar. */
    public static void quitarTemperaturaItem(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return;
        CompoundTag tag = stack.getTag();
        tag.remove(TAG_TEMP);
        tag.remove(TAG_TICK);
        if (tag.isEmpty()) stack.setTag(null);
    }

    // ------------------------------------------------------------------
    // FluidStack
    // ------------------------------------------------------------------

    public static boolean tieneTemperatura(FluidStack stack) {
        return stack != null && !stack.isEmpty() && stack.hasTag()
                && stack.getTag().contains(TAG_TEMP);
    }

    public static double temperaturaCrudaFluido(FluidStack stack) {
        if (!tieneTemperatura(stack)) return ModeloTemperatura.AMBIENTE_C;
        double t = stack.getTag().getDouble(TAG_TEMP);
        return Double.isFinite(t) ? Math.max(ModeloTemperatura.AMBIENTE_C, t)
                : ModeloTemperatura.AMBIENTE_C;
    }

    /** Material del fluido si el id sigue {@code erosionflow:molten_<material>}. */
    public static Material materialDeFluido(FluidStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        ResourceLocation key = ForgeRegistries.FLUIDS.getKey(stack.getFluid());
        if (key == null) return null;
        String path = key.getPath();
        if (path.startsWith("molten_")) path = path.substring("molten_".length());
        if (path.endsWith("_flowing")) path = path.substring(0, path.length() - "_flowing".length());
        return Materiales.tablaActiva().porId(path).orElse(null);
    }

    public static double masaFluido(FluidStack stack) {
        // Un bloque de fluido en el mundo/tanque se modela como 1,000 mB;
        // los metales fundidos usan su masa estándar (bloque 1,296 mB).
        return stack == null ? 1000.0 : Math.max(1.0, stack.getAmount());
    }

    public static double leerTemperaturaFluido(FluidStack stack, long ahora, double velocidad) {
        if (!tieneTemperatura(stack)) return ModeloTemperatura.AMBIENTE_C;
        CompoundTag tag = stack.getTag();
        double t0 = tag.getDouble(TAG_TEMP);
        if (!Double.isFinite(t0) || t0 <= ModeloTemperatura.AMBIENTE_C) {
            return ModeloTemperatura.AMBIENTE_C;
        }
        long tick = tag.getLong(TAG_TICK);
        long dt = Math.max(0L, ahora - tick);
        Material material = materialDeFluido(stack);
        double masa = material != null ? ModeloTemperatura.MASA_BLOQUE_MB : 1000.0;
        double tau = ModeloTemperatura.tauTicks(material, masa, velocidad);
        return ModeloTemperatura.enfriar(t0, ModeloTemperatura.AMBIENTE_C, dt, tau);
    }

    public static double leerTemperaturaFluido(FluidStack stack, long ahora) {
        return leerTemperaturaFluido(stack, ahora, EFConfig.velocidadTermica());
    }

    public static void escribirTemperaturaFluido(FluidStack stack, double tempC, long ahora) {
        if (stack == null || stack.isEmpty()) return;
        if (!Double.isFinite(tempC) || tempC <= ModeloTemperatura.AMBIENTE_C + 0.5) {
            quitarTemperaturaFluido(stack);
            return;
        }
        CompoundTag tag = stack.getOrCreateTag();
        tag.putDouble(TAG_TEMP, tempC);
        tag.putLong(TAG_TICK, ahora);
    }

    public static void quitarTemperaturaFluido(FluidStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return;
        CompoundTag tag = stack.getTag();
        tag.remove(TAG_TEMP);
        tag.remove(TAG_TICK);
        if (tag.isEmpty()) stack.setTag(null);
    }

    /** Devuelve una copia del Fluido con la temperatura indicada. */
    public static FluidStack conTemperatura(FluidStack stack, double tempC, long ahora) {
        if (stack == null || stack.isEmpty()) return FluidStack.EMPTY;
        FluidStack copia = stack.copy();
        escribirTemperaturaFluido(copia, tempC, ahora);
        return copia;
    }

    // ------------------------------------------------------------------
    // BlockEntity (los que implementan TermicaBlockEntity)
    // ------------------------------------------------------------------

    public static double leerTemperaturaBE(BlockEntity be, long ahora, double velocidad) {
        if (!(be instanceof TermicaBlockEntity termica)) return ModeloTemperatura.AMBIENTE_C;
        DatosTermicos datos = termica.datosTermicos();
        if (!datos.presente()) return ModeloTemperatura.AMBIENTE_C;
        long dt = Math.max(0L, ahora - datos.tick());
        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(be.getBlockState().getBlock());
        String id = key == null ? "" : key.toString();
        double tau = ModeloTemperatura.tauTicksObjeto(id, Materiales.tablaActiva(), velocidad);
        double t = ModeloTemperatura.enfriar(datos.temperaturaCruda(),
                ModeloTemperatura.AMBIENTE_C, dt, tau);
        return t;
    }

    public static double leerTemperaturaBE(BlockEntity be, long ahora) {
        return leerTemperaturaBE(be, ahora, EFConfig.velocidadTermica());
    }

    public static void escribirTemperaturaBE(BlockEntity be, double tempC, long ahora) {
        if (!(be instanceof TermicaBlockEntity termica)) return;
        DatosTermicos datos = termica.datosTermicos();
        boolean antes = datos.presente();
        datos.fijar(tempC, ahora);
        if (antes || datos.presente()) be.setChanged();
    }

    public static void cargarDatosTermicos(BlockEntity be, CompoundTag tag) {
        if (be instanceof TermicaBlockEntity termica) {
            termica.datosTermicos().leerNBT(tag);
        }
    }

    public static void guardarDatosTermicos(BlockEntity be, CompoundTag tag) {
        if (be instanceof TermicaBlockEntity termica) {
            termica.datosTermicos().escribirNBT(tag);
        }
    }
}
