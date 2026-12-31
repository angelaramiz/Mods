package com.angel.erosionflow.corrode;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.Map;

/**
 * Decisión pura de corrosión ácida: qué devuelve cada bloque en contacto
 * con sulfuro (cadena geológica piedra→grava→arena). Sin fluidos ni tiers:
 * solo mapea bloque→bloque. El que llama (capas/concentraciones) decide
 * cada cuánto y con qué probabilidad se aplica.
 */
public final class CorrosionRule {
    private CorrosionRule() {}

    static final Map<Block, Block> CHAIN = Map.of(
            Blocks.STONE, Blocks.COBBLESTONE,
            Blocks.DEEPSLATE, Blocks.COBBLED_DEEPSLATE,
            Blocks.COBBLESTONE, Blocks.GRAVEL,
            Blocks.SANDSTONE, Blocks.SAND,
            Blocks.GRAVEL, Blocks.SAND);

    /** Resultado de corroeir el bloque, o null si es inmune. */
    public static Block next(Block current) {
        return CHAIN.get(current);
    }
}
