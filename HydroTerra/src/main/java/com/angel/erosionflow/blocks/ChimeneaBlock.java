package com.angel.erosionflow.blocks;

import com.angel.erosionflow.atmos.EraContaminacion;
import net.minecraft.world.level.block.Block;

/**
 * Chimenea apilable (H6-F3): bloque normal, sin BlockEntity. Cada bloque
 * de altura eleva el punto de emisión del emisor conectado (encima o al
 * lado) y aumenta la dispersión a favor del viento. No elimina la
 * contaminación por sí sola; el filtro es el que captura.
 */
public class ChimeneaBlock extends Block {
    private final EraContaminacion era;

    public ChimeneaBlock(EraContaminacion era, Properties props) {
        super(props);
        this.era = era;
    }

    public EraContaminacion era() {
        return era;
    }
}
