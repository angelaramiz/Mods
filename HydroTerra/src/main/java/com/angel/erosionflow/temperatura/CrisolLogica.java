package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.materiales.Aleacion;
import com.angel.erosionflow.materiales.Aleaciones;
import com.angel.erosionflow.materiales.ResultadoMezcla;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lógica pura del crisol (H3-F7): temperatura con fuentes y aislamiento,
 * fusión al alcanzar el punto de fusión, mezcla de aleaciones validadas con
 * H1-F3 conservando cantidades, y descomposición de mB en piezas.
 */
public final class CrisolLogica {
    private CrisolLogica() {}

    public static final double MASA_PARTE_MB = 144.0;
    public static final double CAPACIDAD_DEFECTO_MB = 2592.0;

    public record Mezcla(boolean aceptada, String material, double mB, String detalle) {}

    /** Avanza la temperatura del crisol hacia la fuente, acotada al uso del crisol. */
    public static double avanzarTemperatura(double actual, double fuenteC, double maxUsoC,
                                            int ticks, double tauTicks, double velocidad) {
        double ambiente = ModeloTemperatura.AMBIENTE_C;
        if (!Double.isFinite(actual)) actual = ambiente;
        double limite = Double.isFinite(maxUsoC) && maxUsoC > ambiente ? maxUsoC : 2000.0;
        double destino = Double.isFinite(fuenteC) ? Math.min(Math.max(fuenteC, ambiente), limite)
                : ambiente;
        if (ticks <= 0 || tauTicks <= 0) return Math.min(actual, limite);
        double tau = Math.max(0.05, tauTicks / ModeloTemperatura.velocidadSegura(velocidad));
        double t = destino + (actual - destino) * Math.exp(-ticks / tau);
        return Math.max(ambiente, Math.min(Math.max(limite, actual), t));
    }

    /** Fusión completa: al alcanzar fusionMaxC (para rangos, al completar el máximo). */
    public static boolean aceptaMetal(com.angel.erosionflow.materiales.FormaMaterial forma,
                                      com.angel.erosionflow.materiales.Material mat) {
        return forma != null && forma.fundible() && mat != null && mat.esMetalElaborado();
    }

    public static boolean fusionCompleta(double tempC, double fusionMaxC) {
        return Double.isFinite(tempC) && tempC >= fusionMaxC;
    }

    public static boolean solidifica(double tempC, double fusionMinC) {
        return tempC < fusionMinC;
    }

    /** Intenta agregar metal ya elaborado al contenido del crisol (aleaciones H1-F3). */
    public static Mezcla agregarMetal(String materialActual, double mBActual,
                                      String materialNuevo, double mBNuevo) {
        if (materialNuevo == null || materialNuevo.isEmpty() || mBNuevo <= 0) {
            return new Mezcla(false, materialActual, mBActual, "Metal inválido");
        }
        if ((materialActual == null || materialActual.isEmpty() || mBActual <= 0)) {
            return new Mezcla(true, materialNuevo, mBNuevo, "Metal cargado");
        }
        if (materialActual.equals(materialNuevo)) {
            return new Mezcla(true, materialActual, mBActual + mBNuevo, "Mismo metal");
        }
        double total = mBActual + mBNuevo;
        if (!multiploDe144(mBActual) || !multiploDe144(mBNuevo)) {
            return new Mezcla(false, materialActual, mBActual,
                    "Las cantidades deben ser múltiplos de 144 mB para mezclar aleaciones");
        }
        Map<String, Integer> partes = new LinkedHashMap<>();
        partes.put(materialActual, (int) Math.round(mBActual / MASA_PARTE_MB));
        partes.put(materialNuevo, (int) Math.round(mBNuevo / MASA_PARTE_MB));
        ResultadoMezcla r = Aleaciones.evaluar(partes);
        if (r.valida() && r.aleacion() != null) {
            return new Mezcla(true, r.aleacion().materialSalida(), total,
                    "Aleación válida: " + r.aleacion().nombre() + " (" + partes + ")");
        }
        return new Mezcla(false, materialActual, mBActual,
                "Mezcla rechazada: " + r.detalle());
    }

    public static boolean multiploDe144(double mB) {
        if (!Double.isFinite(mB)) return false;
        double r = Math.abs(mB) % MASA_PARTE_MB;
        return r < 1e-6 || Math.abs(r - MASA_PARTE_MB) < 1e-6;
    }

    /** Pieza resultante de descomponer metal en mB (conserva la masa total). */
    public record Pieza(String itemId, int cantidad, boolean gota, double masaGotaMb) {}

    public static List<Pieza> descomponer(String materialId, double mB) {
        List<Pieza> out = new ArrayList<>();
        if (materialId == null || mB <= 0) return out;
        double resto = mB;
        int bloques = (int) Math.floor(resto / ModeloTemperatura.MASA_BLOQUE_MB + 1e-9);
        if (bloques > 0) {
            out.add(new Pieza(FormasMetal.idBloque(materialId), bloques, false, 0));
            resto -= bloques * ModeloTemperatura.MASA_BLOQUE_MB;
        }
        int lingotes = (int) Math.floor(resto / 144.0 + 1e-9);
        if (lingotes > 0) {
            out.add(new Pieza(FormasMetal.idLingote(materialId), lingotes, false, 0));
            resto -= lingotes * 144.0;
        }
        if (resto > 1e-6) {
            out.add(new Pieza("erosionflow:molten_drop", 1, true, resto));
        }
        return out;
    }

    public static double masaTotal(List<Pieza> piezas) {
        double total = 0;
        for (Pieza p : piezas) {
            if (p.gota()) total += p.masaGotaMb();
            else if (p.itemId().endsWith("_block")) total += p.cantidad() * ModeloTemperatura.MASA_BLOQUE_MB;
            else total += p.cantidad() * 144.0;
        }
        return total;
    }
}
