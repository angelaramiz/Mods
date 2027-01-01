package com.angel.erosionflow.temperatura;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Bloque normal (sin BlockEntity) que necesita enterarse cuando el motor
 * térmico de H3 cambia su temperatura (H18-F5, p. ej. el marco de cobre:
 * fundirse a 1,085 °C y avisar al controlador al cruzar 300 °C).
 */
public interface BloqueTermicoVigilado {
    void alCambiarTemperatura(ServerLevel sl, BlockPos pos, BlockState state,
                              double antesC, double ahoraC, long tick);
}
