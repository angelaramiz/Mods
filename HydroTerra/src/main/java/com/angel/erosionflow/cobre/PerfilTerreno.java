package com.angel.erosionflow.cobre;

/**
 * Consulta de la superficie del terreno (H1-F6). Desacopla la generación de
 * vetas del generador de terreno: hoy la implementación por defecto devuelve
 * una superficie plana o el heightmap de Minecraft, y en el futuro (terreno
 * tipo Tectonic) se podrá sustituir sin tocar la lógica de mena, grado o roca.
 */
@FunctionalInterface
public interface PerfilTerreno {
    /** Y del primer bloque de aire/superficie menos 1 (último bloque sólido) en x,z. */
    int superficieY(int x, int z);

    static PerfilTerreno plano(int superficieY) {
        return (x, z) -> superficieY;
    }
}
