package com.angel.erosionflow.cobre;

/**
 * Proveedor de la roca anfitriona de cada mena (H1-F6). La implementación por
 * defecto lee el catálogo único {@link Rocas}; un generador de terreno futuro
 * puede aportar otra implementación (mapas de litología, capas, etc.) sin
 * reescribir {@link GeneracionVetas}.
 */
@FunctionalInterface
public interface ProveedorRocaAnfitriona {
    /** Id del bloque de roca anfitriona para la mena en este contexto. */
    String rocaPara(Rocas.Mineral mineral, GeneracionVetas.Contexto ctx);

    /** Implementación oficial: el mapeo fijo documentado en {@link Rocas}. */
    static ProveedorRocaAnfitriona porDefecto() {
        return (mineral, ctx) -> Rocas.anfitrion(mineral).orElse("minecraft:stone");
    }
}
