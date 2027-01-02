package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.materiales.AsociacionMaterial;
import com.angel.erosionflow.materiales.Materiales;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Puente entre el mundo de Minecraft y el motor térmico (H3-F1): consulta y
 * fija la temperatura de un bloque coordinando el {@link MapaCalor} disperso
 * con el NBT de los BlockEntity térmicos.
 */
public final class TemperaturaMundo {

    private TemperaturaMundo() {}

    public static String idBloque(BlockState state) {
        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        return key == null ? "" : key.toString();
    }

    public static String materialIdDe(BlockState state) {
        return Materiales.asociacionDe(idBloque(state))
                .map(AsociacionMaterial::materialId).orElse("");
    }

    public static double masaDe(BlockState state) {
        return Materiales.asociacionDe(idBloque(state))
                .map(AsociacionMaterial::forma)
                .map(ModeloTemperatura::masaMb)
                .orElse(ModeloTemperatura.MASA_BLOQUE_MB);
    }

    /** Temperatura actual del bloque (BE si tiene datos, si no mapa disperso). */
    public static double getTemperatura(Level level, BlockPos pos, long ahora) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel sl)) {
            return com.angel.erosionflow.client.ClientCalorCache.temperatura(pos);
        }
        double vel = EFConfig.velocidadTermica();
        double t = 0;
        BlockEntity be = sl.getBlockEntity(pos);
        if (be instanceof TermicaBlockEntity) {
            t = Termica.leerTemperaturaBE(be, ahora, vel);
        }
        double enMapa = MapaCalor.get(sl).getTemperatura(pos, ahora, vel);
        double fundido = FundidosActivos.temperatura(sl, pos);
        return Math.max(t, Math.max(enMapa, fundido));
    }

    public static double getTemperatura(Level level, BlockPos pos) {
        long ahora = level == null ? 0L : level.getGameTime();
        return getTemperatura(level, pos, ahora);
    }

    /** Fija la temperatura de un bloque y actualiza BE/NBT si corresponde. */
    public static double setTemperatura(net.minecraft.server.level.ServerLevel sl,
                                        BlockPos pos, double tempC, long ahora) {
        BlockState state = sl.getBlockState(pos);
        // H3-F13/F14: el metal fundido en el mundo vive en FundidosActivos.
        if (state.getBlock() instanceof com.angel.erosionflow.blocks.MoltenMetalBlock) {
            return FundidosActivos.fijarTemperatura(sl, pos, tempC);
        }
        double antes = getTemperatura(sl, pos, ahora);
        String mat = materialIdDe(state);
        double masa = masaDe(state);
        double efectiva = MapaCalor.get(sl).setTemperatura(pos, tempC, ahora, mat, masa);
        BlockEntity be = sl.getBlockEntity(pos);
        if (be instanceof TermicaBlockEntity) {
            Termica.escribirTemperaturaBE(be, efectiva, ahora);
        }
        if (state.getBlock() instanceof BloqueTermicoVigilado vigilado) {
            vigilado.alCambiarTemperatura(sl, pos, state, antes, efectiva, ahora);
        }
        // H3-F13: única regla de fusión para cualquier fuente de calor.
        if (state.getBlock() != sl.getBlockState(pos).getBlock()) {
            // El bloque cambió (p. ej. el marco de cobre ya se fundió en su vigilado).
            return efectiva;
        }
        if (FundicionMetal.evaluarBloque(sl, pos, state, efectiva, ahora)) {
            BlockState nueva = sl.getBlockState(pos);
            if (nueva.getBlock() instanceof com.angel.erosionflow.blocks.MoltenMetalBlock) {
                return FundidosActivos.temperatura(sl, pos);
            }
        }
        return efectiva;
    }

    public static double setTemperatura(net.minecraft.server.level.ServerLevel sl,
                                        BlockPos pos, double tempC) {
        return setTemperatura(sl, pos, tempC, sl.getGameTime());
    }

    /** Suma o resta temperatura a un bloque (para conducción/radiación en H3-F4). */
    public static void aplicarDelta(net.minecraft.server.level.ServerLevel sl, BlockPos pos,
                                    double delta, long ahora, double tempMaxima) {
        double actual = getTemperatura(sl, pos, ahora);
        double nueva = actual + delta;
        nueva = Math.max(ModeloTemperatura.AMBIENTE_C, Math.min(tempMaxima, nueva));
        if (Math.abs(nueva - actual) < 1e-4) return;
        setTemperatura(sl, pos, nueva, ahora);
    }

    /** Extrae el id del material de una asociación (vacío si no tiene). */
    public static String materialId(String objetoId) {
        return Materiales.asociacionDe(objetoId)
                .map(AsociacionMaterial::materialId).orElse("");
    }
}
