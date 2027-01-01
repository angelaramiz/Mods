package com.angel.erosionflow.cobre;

import com.angel.erosionflow.atmos.ApiEmisiones;
import com.angel.erosionflow.atmos.AtmosGas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;

/**
 * Regla mínima de fractura por fuego (H18-F4, anticipo de H7-F6): solo
 * funciona en roca común y en mena de cobre o estaño expuesta; deja el
 * bloque en un estado fracturado fijo y registra vapor y humo con
 * {@code ApiEmisiones.emitir}. H7-F6 completará el comportamiento.
 */
public final class FracturaFuego {
    private FracturaFuego() {}

    public static final String BLOQUE_FRACTURADO = "erosionflow:fractured_rock";

    public static final Set<String> ROCA_COMUN = Set.of(
            "minecraft:stone", "minecraft:cobblestone", "minecraft:deepslate",
            "minecraft:cobbled_deepslate", "minecraft:andesite", "minecraft:diorite",
            "minecraft:granite", "minecraft:tuff", "minecraft:calcite",
            "minecraft:basalt", "erosionflow:limestone");

    public static final Set<String> MENAS_COBRE_ESTANO = Set.of(
            "minecraft:copper_ore", "minecraft:deepslate_copper_ore",
            "erosionflow:malachite_ore", "erosionflow:native_copper_ore",
            "erosionflow:tin_ore", "erosionflow:cassiterite_ore");

    public static boolean esRocaComun(String bloqueId) {
        return bloqueId != null && ROCA_COMUN.contains(bloqueId);
    }

    public static boolean esMenaCobreOEstano(String bloqueId) {
        return bloqueId != null && MENAS_COBRE_ESTANO.contains(bloqueId);
    }

    /** Regla pura: roca común o mena de cobre/estaño, siempre y cuando esté expuesta. */
    public static boolean puedeFracturar(String bloqueId, boolean expuesta) {
        if (bloqueId == null || !expuesta) return false;
        return esRocaComun(bloqueId) || esMenaCobreOEstano(bloqueId);
    }

    public static boolean expuesta(Level level, BlockPos pos) {
        if (level == null || pos == null) return false;
        for (Direction d : Direction.values()) {
            BlockPos np = pos.relative(d);
            if (!level.isLoaded(np)) continue;
            BlockState ns = level.getBlockState(np);
            if (ns.isAir() || ns.is(Blocks.FIRE) || ns.is(Blocks.SOUL_FIRE)) return true;
        }
        return false;
    }

    /**
     * Aplica la fractura mínima si la regla lo permite: bloque fijo
     * {@code fractured_rock}, vapor y humo (polvo) por ApiEmisiones.
     */
    public static boolean aplicar(ServerLevel sl, BlockPos pos) {
        if (sl == null || pos == null) return false;
        BlockState state = sl.getBlockState(pos);
        String id = com.angel.erosionflow.temperatura.TemperaturaMundo.idBloque(state);
        if (!puedeFracturar(id, expuesta(sl, pos))) return false;
        sl.setBlockAndUpdate(pos, com.angel.erosionflow.blocks.EFBlocks.FRACTURED_ROCK.get().defaultBlockState());
        ApiEmisiones.emitir(sl, pos, AtmosGas.STEAM, 8);
        ApiEmisiones.emitir(sl, pos, AtmosGas.DUST, 4);
        sl.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5,
                6, 0.25, 0.2, 0.25, 0.02);
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5,
                4, 0.2, 0.15, 0.2, 0.01);
        return true;
    }
}
