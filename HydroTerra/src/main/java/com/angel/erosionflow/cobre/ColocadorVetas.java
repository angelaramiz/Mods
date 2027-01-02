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
    /**
     * Coloca la veta completa (mena + corona de roca anfitriona) devolviendo
     * cuántas celdas quedaron realmente colocadas y si está completa.
     */
    ResultadoColocacion colocar(ServerLevel nivel, GeneracionVetas.Veta veta);

    /**
     * Coloca los indicadores superficiales de una veta ya colocada. Solo debe
     * llamarse cuando {@link ResultadoColocacion#completo()} es true.
     * Devuelve cuántos indicadores se colocaron.
     */
    default int colocarIndicadores(ServerLevel nivel, GeneracionVetas.Veta veta,
                                   ResultadoColocacion resultado) {
        return 0;
    }
}
