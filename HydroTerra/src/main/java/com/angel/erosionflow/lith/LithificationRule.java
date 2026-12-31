package com.angel.erosionflow.lith;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

/**
 * Regla pura de conversión arena↔arenisca por contacto con fluidos.
 *
 * <p>Separa la decisión (testeable sin servidor) de la orquestación con
 * mundo ({@link LithificationTicker}). La adyacencia al fluido la comprueba
 * el ticker; aquí solo importa el bloque objetivo:</p>
 * <ul>
 *   <li>fluido cementante + arena → arenisca (litificación)</li>
 *   <li>fluido ácido + arenisca → arena (erosión)</li>
 * </ul>
 */
public final class LithificationRule {
    private LithificationRule() {}

    /** Arena junto a fluido cementante → arenisca; otro bloque → vacío. */
    public static Optional<BlockState> convertForCementing(BlockState target) {
        if (target.is(Blocks.SAND)) {
            return Optional.of(Blocks.SANDSTONE.defaultBlockState());
        }
        return Optional.empty();
    }

    /** Arenisca junto a fluido ácido → arena; otro bloque → vacío. */
    public static Optional<BlockState> convertForAcidic(BlockState target) {
        if (target.is(Blocks.SANDSTONE)) {
            return Optional.of(Blocks.SAND.defaultBlockState());
        }
        return Optional.empty();
    }
}
