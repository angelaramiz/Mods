package com.angel.erosionflow.blocks;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * Marco estructural del multibloque: ocupa las 8 esquinas del cubo y
 * DELIMITA el área (el controlador mide la distancia entre esquinas para
 * detectar el nivel: half=1 basic, half=2 mid). Sin BlockEntity.
 */
public class ScaffoldFrameBlock extends Block {
    public ScaffoldFrameBlock() {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3F).requiresCorrectToolForDrops());
    }
}
