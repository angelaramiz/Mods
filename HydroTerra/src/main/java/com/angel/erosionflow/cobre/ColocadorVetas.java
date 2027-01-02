package com.angel.erosionflow.cobre;

import net.minecraft.server.level.ServerLevel;

/**
 * Adaptador de colocación de una {@link GeneracionVetas.Veta} ya calculada
 * (H1-F6). {@link VetasMundo} solo decide cuándo (chunk nuevo, cola diferida);
 * la escritura real en el mundo vive detrás de esta interfaz para poder
 * cambiarla junta con un generador de terreno futuro.
 */
@FunctionalInterface
public interface ColocadorVetas {
    boolean colocar(ServerLevel nivel, GeneracionVetas.Veta veta, boolean colocarIndicadores);
}
