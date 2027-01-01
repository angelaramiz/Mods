package com.angel.erosionflow.materiales;

/**
 * Entrada de la tabla común de materiales (H1-F1).
 *
 * <p>Unidades (documentadas en {@code docs/MATERIALES.md}):</p>
 * <ul>
 *   <li>{@code fusionC} / {@code fusionMaxC}: punto de fusión en °C. Si el
 *   material tiene un intervalo (acero, bronce, rocas) ambos difieren; si es
 *   un valor único son iguales.</li>
 *   <li>{@code capacidadCalorifica}: J/(g·K), equivalente a kJ/(kg·K).</li>
 *   <li>{@code conduccionTermica}: W/(m·K).</li>
 *   <li>{@code dureza}: escala de Mohs (0–10).</li>
 * </ul>
 */
public record Material(
        String id,
        String nombre,
        double fusionC,
        double fusionMaxC,
        double capacidadCalorifica,
        double conduccionTermica,
        double dureza,
        TipoMaterial tipo,
        boolean refractario,
        boolean aislante,
        String notas) {

    public Material {
        notas = notas == null ? "" : notas;
    }

    /** {@code true} si el punto de fusión es un intervalo (p. ej. acero 1370–1510 °C). */
    public boolean rangoFusion() {
        return fusionMaxC > fusionC;
    }

    public boolean esMena() {
        return tipo != null && tipo.esMena();
    }

    public boolean esMetalElaborado() {
        return tipo != null && tipo.esMetalElaborado();
    }
}
