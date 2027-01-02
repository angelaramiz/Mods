package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.blocks.MoltenMetalBlock;
import com.angel.erosionflow.items.ItemGotaFundida;
import com.angel.erosionflow.materiales.AsociacionMaterial;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.registry.EFFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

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
        MapaCalor.get(sl).eliminar(pos);
        // onPlace de MoltenMetalBlock registra en FundidosActivos con su temperatura inicial.
        sl.setBlockAndUpdate(pos, liquido.defaultBlockState());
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

    /** Mismo sonido y partículas para todas las rutas de fusión. */
    public static void efectos(ServerLevel sl, BlockPos pos) {
        sl.sendParticles(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                8, 0.25, 0.2, 0.25, 0.02);
        sl.playSound(null, pos, SoundEvents.BUCKET_EMPTY_LAVA, SoundSource.BLOCKS, 0.7F, 0.8F);
    }
}
