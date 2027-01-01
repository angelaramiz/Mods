package com.angel.erosionflow.cobre;

/**
 * Lógica pura de la colada en moldes abiertos (H18-F2-C1): capacidad,
 * conservación de mB al verter, solidificación por temperatura y pieza
 * resultante. El molde de barra produce {@code erosionflow:copper_bar} para
 * cobre y cae al lingote para otros metales.
 */
public final class ColadaLogica {
    private ColadaLogica() {}

    public record Vertido(boolean aceptado, double mBVertido, double mBRestoFuente, String detalle) {}

    public static double falta(double mBActual, double capacidadMb) {
        if (!Double.isFinite(mBActual) || !Double.isFinite(capacidadMb)) return 0;
        return Math.max(0.0, capacidadMb - Math.max(0.0, mBActual));
    }

    /** Vierte de una fuente a un molde conservando exactamente los mB. */
    public static Vertido verter(double mBActualMolde, double capacidadMb, double mBDisponibleFuente,
                                 String materialMolde, String materialFuente) {
        if (materialMolde != null && !materialMolde.isEmpty()
                && materialFuente != null && !materialFuente.isEmpty()
                && !materialMolde.equals(materialFuente)) {
            return new Vertido(false, 0, mBDisponibleFuente, "El molde ya contiene otro metal");
        }
        double falta = falta(mBActualMolde, capacidadMb);
        if (falta <= 1e-9) return new Vertido(false, 0, mBDisponibleFuente, "El molde ya está lleno");
        if (!Double.isFinite(mBDisponibleFuente) || mBDisponibleFuente <= 0) {
            return new Vertido(false, 0, Math.max(0, mBDisponibleFuente), "No hay metal fundido en la fuente");
        }
        double vertido = Math.min(falta, mBDisponibleFuente);
        double resto = mBDisponibleFuente - vertido;
        double total = mBActualMolde + vertido + resto;
        double original = mBActualMolde + mBDisponibleFuente;
        if (Math.abs(total - original) > 1e-6) {
            throw new IllegalStateException("La colada no conservó los mB");
        }
        return new Vertido(true, vertido, resto, "Vertido " + Math.round(vertido) + " mB");
    }

    public static boolean lleno(double mBActual, double capacidadMb) {
        return mBActual >= capacidadMb - 1e-6;
    }

    /** El metal solidifica al bajar de su punto de fusión mínimo (solidus). */
    public static boolean solidifica(double tempC, double fusionMinC) {
        return Double.isFinite(tempC) && Double.isFinite(fusionMinC) && tempC < fusionMinC;
    }

    public static String itemResultante(com.angel.erosionflow.blocks.MoldBlock.Tipo tipo, String materialId) {
        if (tipo == null) tipo = com.angel.erosionflow.blocks.MoldBlock.Tipo.LINGOTE;
        if (tipo == com.angel.erosionflow.blocks.MoldBlock.Tipo.BARRA) {
            if ("copper".equals(materialId)) return "erosionflow:copper_bar";
            return com.angel.erosionflow.temperatura.FormasMetal.idLingote(materialId);
        }
        return switch (tipo) {
            case LINGOTE -> com.angel.erosionflow.temperatura.FormasMetal.idLingote(materialId);
            case LAMINA -> com.angel.erosionflow.temperatura.FormasMetal.idLamina(materialId);
            case BLOQUE -> com.angel.erosionflow.temperatura.FormasMetal.idBloque(materialId);
            default -> com.angel.erosionflow.temperatura.FormasMetal.idLingote(materialId);
        };
    }
}
