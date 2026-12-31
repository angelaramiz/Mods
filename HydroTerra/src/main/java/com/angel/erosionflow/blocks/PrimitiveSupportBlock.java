package com.angel.erosionflow.blocks;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * Soporte de estructura primitivo: andamio tier 1 del multibloque
 * (en vez de roca pelada). Madera + arcilla + roca: estética de era
 * primitiva, textura de ladrillos de adobe vanilla.
 */
public class PrimitiveSupportBlock extends Block {
    public PrimitiveSupportBlock() {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.0F)
                .requiresCorrectToolForDrops());
    }
}
