package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.blocks.MoltenMetalBlock;
import com.angel.erosionflow.items.ItemGotaFundida;
import com.angel.erosionflow.materiales.AsociacionMaterial;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.oxidacion.OxidacionMundo;
import com.angel.erosionflow.registry.EFFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * H3-F13: aplicación al mundo de {@link ReglasFundicion}. Único punto que
 * convierte metal sólido caliente en bloque de fluido fundido o en gota, y
 * punto compartido con la ruta de lava, el marco de cobre y el crisol para
 * que todos nazcan con {@link MetalFundido#temperaturaInicial} en el mismo
 * tick (lo registra {@link MoltenMetalBlock#onPlace}).
 */
public final class FundicionMetal {

    private FundicionMetal() {}

    /** Evalúa un bloque activo tras cambiar su temperatura; true si se fundió. */
    public static boolean evaluarBloque(ServerLevel sl, BlockPos pos, BlockState state,
                                        double tempC, long ahora) {
        if (sl == null || pos == null || state == null || state.isAir()) return false;
        String id = TemperaturaMundo.idBloque(state);
        AsociacionMaterial asoc = Materiales.asociacionDe(id).orElse(null);
        if (asoc == null) return false;
        Material mat = Materiales.tablaActiva().porId(asoc.materialId()).orElse(null);
        boolean hayFluido = EFFluids.bloqueFundido(asoc.materialId()) != null;
        ReglasFundicion.Resultado r = ReglasFundicion.evaluar(
                id, asoc.forma(), mat, tempC, hayFluido);
        if (!r.funde()) return false;
        aplicar(sl, pos, r);
        return true;
    }

    /** Aplica una decisión ya tomada (bloque fundido o gota) conservando la masa. */
    public static void aplicar(ServerLevel sl, BlockPos pos, ReglasFundicion.Resultado r) {
        if (!r.funde()) return;
        if (r.via() == ReglasFundicion.Via.BLOQUE_FUNDIDO) {
            LiquidBlock liquido = EFFluids.bloqueFundido(r.materialId());
            if (liquido != null) {
                colocarBloqueFundido(sl, pos, liquido);
                return;
            }
        }
        soltarGota(sl, pos, r.materialId(), r.masaMb());
    }

    /**
     * Coloca el bloque de metal fundido y lo deja registrado con su
     * temperatura inicial (onPlace de {@link MoltenMetalBlock} llama a
     * {@link FundidosActivos#registrar}). Mismo sonido/partículas que la lava.
     */
    public static void colocarBloqueFundido(ServerLevel sl, BlockPos pos, String materialId) {
        LiquidBlock liquido = EFFluids.bloqueFundido(materialId);
        if (liquido != null) colocarBloqueFundido(sl, pos, liquido);
    }

    private static void colocarBloqueFundido(ServerLevel sl, BlockPos pos, LiquidBlock liquido) {
        OxidacionMundo.Dato oxidacion = OxidacionMundo.get(sl).datoCopia(pos);
        if (oxidacion != null) OxidacionMundo.get(sl).eliminar(pos);
        MapaCalor.get(sl).eliminar(pos);
        // onPlace de MoltenMetalBlock registra en FundidosActivos con su temperatura inicial.
        sl.setBlockAndUpdate(pos, liquido.defaultBlockState());
        // H3-F20: la celda fundida conserva la oxidación/déficit del sólido que fundió.
        if (oxidacion != null
                && sl.getBlockEntity(pos) instanceof com.angel.erosionflow.multiblock.MoltenMetalBlockEntity m
                && m.tieneDatosActivos()) {
            m.fijarOxidacion(oxidacion.oxidacion, oxidacion.perdidaMb, oxidacion.perdidaBaseMb);
        }
        efectos(sl, pos);
    }

    /**
     * Suelta una gota de metal fundido con la masa equivalente (misma lógica
     * que usaba el marco de cobre, ahora compartida).
     */
    public static ItemEntity soltarGota(ServerLevel sl, BlockPos pos, String materialId, double masaMb) {
        sl.setBlock(pos, Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
        MapaCalor.get(sl).eliminar(pos);
        ItemEntity gota = new ItemEntity(sl, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                ItemGotaFundida.crear(materialId, masaMb));
        gota.setDefaultPickUpDelay();
        sl.addFreshEntity(gota);
        efectos(sl, pos);
        return gota;
    }

    /**
     * H3-F13 (adenda): suelta las pepitas de una celda de flujo no-fuente que
     * solidificó. Cada pepita conserva el material en NBT y cuenta como una
     * unidad recogible; nunca se borra el metal en silencio.
     */
    public static ItemEntity soltarPepitas(ServerLevel sl, BlockPos pos, String materialId, int pepitas) {
        if (sl == null || pos == null || pepitas <= 0) return null;
        ItemEntity primero = null;
        int resto = pepitas;
        while (resto > 0) {
            // Las pilas de Minecraft admiten hasta 64; una fuente con 65–81
            // pepitas restantes se reparte en varias pilas sin perder ninguna.
            int n = Math.min(64, resto);
            resto -= n;
            ItemEntity item = new ItemEntity(sl, pos.getX() + 0.5, pos.getY() + 0.35, pos.getZ() + 0.5,
                    com.angel.erosionflow.items.ItemPepitaMetal.crear(materialId, n));
            item.setDefaultPickUpDelay();
            sl.addFreshEntity(item);
            if (primero == null) primero = item;
        }
        return primero;
    }

    /**
     * H3-F15: suelta piezas canónicas (bloque/lingotes/pepitas) por una cuenta
     * exacta de pepitas, sin perder ni inventar metal.
     */
    public static void soltarPiezas(ServerLevel sl, BlockPos pos, String materialId, int pepitas) {
        if (sl == null || pos == null || pepitas <= 0) return;
        MetalPepitas.Desglose d = MetalPepitas.desglose(pepitas);
        int sueltas = d.pepitas();
        if (d.bloques() > 0) {
            Block bloque = ForgeRegistries.BLOCKS.getValue(
                    new ResourceLocation(MetalFundido.idBloqueAlSolidificar(materialId)));
            if (bloque != null) {
                ItemStack st = new ItemStack(bloque.asItem(), d.bloques());
                if (!st.isEmpty()) Block.popResource(sl, pos, st);
            } else {
                sueltas += d.bloques() * MetalPepitas.PEPITAS_BLOQUE;
            }
        }
        if (d.lingotes() > 0) {
            Item lingote = ForgeRegistries.ITEMS.getValue(
                    new ResourceLocation(com.angel.erosionflow.temperatura.FormasMetal.idLingote(materialId)));
            if (lingote != null && lingote != net.minecraft.world.item.Items.AIR) {
                Block.popResource(sl, pos, new ItemStack(lingote, d.lingotes()));
            } else {
                sueltas += d.lingotes() * MetalPepitas.PEPITAS_LINGOTE;
            }
        }
        if (sueltas > 0) soltarPepitas(sl, pos, materialId, sueltas);
    }

    /**
     * H3-F15/F18: piezas recuperables exactas para una cuenta entera de
     * pepitas: bloques, lingotes y pepitas (1 por pepita). Conserva masa y
     * opcionalmente hereda temperatura (caliente) en cada pila.
     */
    public static java.util.List<ItemStack> crearPiezas(String materialId, int pepitas,
                                                         double tempC, long ahora) {
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        if (materialId == null || materialId.isEmpty() || pepitas <= 0) return out;
        if (!FormasMetal.esMetal(materialId)) {
            out.add(ItemGotaFundida.crear(materialId, MetalPepitas.mb(pepitas)));
            aplicarTemperatura(out.get(0), tempC, ahora);
            return out;
        }
        MetalPepitas.Desglose d = MetalPepitas.desglose(pepitas);
        if (d.bloques() > 0) {
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(FormasMetal.idBloque(materialId)));
            if (item != null && item != net.minecraft.world.item.Items.AIR) {
                ItemStack st = new ItemStack(item, d.bloques());
                aplicarTemperatura(st, tempC, ahora);
                out.add(st);
            } else {
                // Sin ítem de bloque registrado: se conserva como lingotes equivalentes.
                int lingotesEquiv = d.bloques() * MetalPepitas.PEPITAS_LINGOTE;
                Item ling = ForgeRegistries.ITEMS.getValue(new ResourceLocation(FormasMetal.idLingote(materialId)));
                if (ling != null && ling != net.minecraft.world.item.Items.AIR) {
                    ItemStack st = new ItemStack(ling, lingotesEquiv);
                    aplicarTemperatura(st, tempC, ahora);
                    out.add(st);
                }
            }
        }
        if (d.lingotes() > 0) {
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(FormasMetal.idLingote(materialId)));
            if (item != null && item != net.minecraft.world.item.Items.AIR) {
                ItemStack st = new ItemStack(item, d.lingotes());
                aplicarTemperatura(st, tempC, ahora);
                out.add(st);
            }
        }
        if (d.pepitas() > 0) {
            ItemStack st = com.angel.erosionflow.items.ItemPepitaMetal.crear(materialId, d.pepitas());
            aplicarTemperatura(st, tempC, ahora);
            out.add(st);
        }
        return out;
    }

    /** H3-F20: como crearPiezas pero heredando la oxidación de un molde/contenedor. */
    public static java.util.List<ItemStack> crearPiezasConOxidacion(
            String materialId, int pepitas, double tempC, long ahora,
            double oxidacion, int perdidaMb, int perdidaBaseMb) {
        java.util.List<ItemStack> out = crearPiezas(materialId, pepitas, tempC, ahora);
        double ox = com.angel.erosionflow.oxidacion.Oxidacion.limitarPorcentaje(oxidacion);
        if (ox <= 0.0) return out;
        double frac = com.angel.erosionflow.oxidacion.OxidacionTermica.perdidaMaxima();
        double masaTotal = Math.max(1.0, MetalPepitas.mb(pepitas));
        double baseTotal = Math.max(0, Math.min(perdidaMb, perdidaBaseMb));
        for (ItemStack st : out) {
            if (st.isEmpty()) continue;
            double masaItem = com.angel.erosionflow.oxidacion.OxidacionNbt.masaUnitariaMb(st);
            int baseItem = (int) Math.round(baseTotal * (masaItem / masaTotal));
            com.angel.erosionflow.oxidacion.OxidacionNbt.escribirConPerdida(st, ox, baseItem, frac);
        }
        return out;
    }

    public static void aplicarTemperatura(ItemStack stack, double tempC, long ahora) {
        if (stack == null || stack.isEmpty()) return;
        if (Double.isFinite(tempC) && tempC > ModeloTemperatura.AMBIENTE_C + 0.5) {
            Termica.escribirTemperaturaItem(stack, tempC, ahora);
            stack.getOrCreateTag().putBoolean("Costra", true);
        }
    }

    /**
     * H3-F17 mejora ronda 1: piezas recuperadas de un derrame ya solidificado
     * (bloque parcial roto en supervivencia). No escriben {@code efTempC} ni
     * {@code efTempTick} en el NBT: así todas las pepitas/lingotes del mismo
     * metal comparten etiqueta y se apilan limpiamente en el inventario, sin
     * importar en qué tick o a qué temperatura se rompió cada bloque parcial.
     * Conservan la marca {@code Costra} y la masa exacta.
     */
    public static java.util.List<ItemStack> crearPiezasDerrameSolidificado(String materialId,
                                                                           int pepitas, long ahora) {
        return crearPiezasCostra(materialId, pepitas, ModeloTemperatura.AMBIENTE_C, ahora);
    }

    /** Como {@link #crearPiezas} para pedazos de salpicadura/plancha: siempre con costra. */
    public static java.util.List<ItemStack> crearPiezasCostra(String materialId, int pepitas,
                                                              double tempC, long ahora) {
        java.util.List<ItemStack> out = crearPiezas(materialId, pepitas, tempC, ahora);
        for (ItemStack st : out) {
            if (!st.isEmpty()) {
                if (Double.isFinite(tempC) && tempC > ModeloTemperatura.AMBIENTE_C + 0.5) {
                    Termica.escribirTemperaturaItem(st, tempC, ahora);
                }
                st.getOrCreateTag().putBoolean("Costra", true);
            }
        }
        return out;
    }

    /** Mismo sonido y partículas para todas las rutas de fusión. */
    public static void efectos(ServerLevel sl, BlockPos pos) {
        sl.sendParticles(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                8, 0.25, 0.2, 0.25, 0.02);
        sl.playSound(null, pos, SoundEvents.BUCKET_EMPTY_LAVA, SoundSource.BLOCKS, 0.7F, 0.8F);
    }
}
