package com.angel.erosionflow.canales;

import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.temperatura.Aislamiento;
import com.angel.erosionflow.temperatura.CrisolLogica;
import com.angel.erosionflow.temperatura.FormasMetal;
import com.angel.erosionflow.temperatura.ModeloTemperatura;

import java.util.ArrayList;
import java.util.List;

/**
 * Lógica pura de los canales de colada (H3-F11): capacidad en mB por bloque,
 * límite térmico del revestimiento de ladrillo de arcilla refractaria de
 * nivel 1 (≈1,500 °C), recepción conservando mB y temperatura, y
 * solidificación del metal dentro del canal.
 *
 * <p>La gravedad solo se aplica al metal fundido dentro de canales (y a los
 * fluidos de Minecraft); ningún bloque sólido se mueve ni existe un motor
 * general de física.</p>
 */
public final class CanalColadaLogica {
    private CanalColadaLogica() {}

    public static final double CAPACIDAD_DEFECTO_MB = 1000.0;
    public static final double CAUDAL_DEFECTO_MB = 250.0;
    public static final int INTERVALO_DEFECTO_TICKS = 8;
    public static final double TAU_DEFECTO_TICKS = 1200.0;
    /** Límite de uso del nivel 1 (arcilla refractaria, H3-F3). */
    public static final double LIMITE_NIVEL1_DEFECTO_C = 1500.0;
    /** Punto de fusión del arrabio (sustituto H12-F2; sin ficha en el datapack H1). */
    public static final double FUSION_ARABIO_C = 1150.0;

    public static double capacidad() {
        try {
            double v = EFConfig.CANAL_CAPACIDAD_MB.get();
            return Double.isFinite(v) && v > 0 ? v : CAPACIDAD_DEFECTO_MB;
        } catch (RuntimeException | LinkageError sinConfig) {
            return CAPACIDAD_DEFECTO_MB;
        }
    }

    public static double caudal() {
        try {
            double v = EFConfig.CANAL_CAUDAL_MB.get();
            return Double.isFinite(v) && v > 0 ? v : CAUDAL_DEFECTO_MB;
        } catch (RuntimeException | LinkageError sinConfig) {
            return CAUDAL_DEFECTO_MB;
        }
    }

    public static int intervaloTicks() {
        try {
            return Math.max(1, EFConfig.CANAL_INTERVALO_TICKS.get());
        } catch (RuntimeException | LinkageError sinConfig) {
            return INTERVALO_DEFECTO_TICKS;
        }
    }

    public static double tauTicks() {
        try {
            double v = EFConfig.CANAL_TAU_TICKS.get();
            return Double.isFinite(v) && v > 0 ? v : TAU_DEFECTO_TICKS;
        } catch (RuntimeException | LinkageError sinConfig) {
            return TAU_DEFECTO_TICKS;
        }
    }

    /** Temperatura máxima que soporta el revestimiento de nivel 1 (~1,500 °C). */
    public static double limiteTemperatura() {
        try {
            double v = Aislamiento.activos().usoTemperaturaNivel1C();
            return Double.isFinite(v) && v > 0 ? v : LIMITE_NIVEL1_DEFECTO_C;
        } catch (RuntimeException | LinkageError sinConfig) {
            return LIMITE_NIVEL1_DEFECTO_C;
        }
    }

    public static boolean aceptaTemperatura(double tempC) {
        return Double.isFinite(tempC) && tempC <= limiteTemperatura() + 1e-9;
    }

    /** Punto de fusión (solidus) del metal, o NaN si el material no es metálico conocido. */
    public static double fusionC(String materialId) {
        if (materialId == null || materialId.isEmpty()) return Double.NaN;
        if ("pig_iron".equals(materialId)) return FUSION_ARABIO_C;
        try {
            return Materiales.tablaActiva().porId(materialId).map(Material::fusionC).orElse(Double.NaN);
        } catch (RuntimeException | LinkageError sinTabla) {
            return Double.NaN;
        }
    }

    public static boolean solidifica(String materialId, double tempC) {
        double f = fusionC(materialId);
        return Double.isFinite(f) && Double.isFinite(tempC) && tempC < f;
    }

    /** Espacio libre para un material en un canal con contenido actual. */
    public static double espacioPara(String materialActual, double mbActual, String materialNuevo) {
        if (materialNuevo == null || materialNuevo.isEmpty()) return 0;
        if (materialActual != null && !materialActual.isEmpty() && !materialActual.equals(materialNuevo)) {
            return 0;
        }
        return Math.max(0.0, capacidad() - Math.max(0.0, mbActual));
    }

    public record Recepcion(double aceptadoMb, double totalMb, double tempC,
                            boolean rechazadoPorTemperatura, boolean rechazadoPorMaterial) {
        public boolean aceptada() {
            return aceptadoMb > 1e-9;
        }
    }

    /**
     * Recepción de metal en un canal: conserva mB, mezcla temperatura por
     * masa y rechaza metal por encima del límite del nivel 1 o de otro
     * material.
     */
    public static Recepcion recibir(String materialActual, double mbActual, double tempActual,
                                    String materialNuevo, double mbNuevo, double tempNuevo) {
        double actual = Math.max(0.0, mbActual);
        if (materialNuevo == null || materialNuevo.isEmpty() || mbNuevo <= 0
                || !Double.isFinite(mbNuevo) || !Double.isFinite(tempNuevo)) {
            return new Recepcion(0, actual, tempActual, false, false);
        }
        if (!aceptaTemperatura(tempNuevo)) {
            return new Recepcion(0, actual, tempActual, true, false);
        }
        boolean vacio = materialActual == null || materialActual.isEmpty() || actual <= 1e-9;
        if (!vacio && !materialActual.equals(materialNuevo)) {
            return new Recepcion(0, actual, tempActual, false, true);
        }
        double espacio = Math.max(0.0, capacidad() - actual);
        double aceptado = Math.min(mbNuevo, espacio);
        if (aceptado <= 1e-9) {
            return new Recepcion(0, actual, tempActual, false, false);
        }
        double total = actual + aceptado;
        double nuevaTemp = vacio ? tempNuevo
                : (actual * tempActual + aceptado * tempNuevo) / total;
        return new Recepcion(aceptado, total, nuevaTemp, false, false);
    }

    /** Enfriamiento analítico del metal en el canal con el tau propio del canal. */
    public static double enfriar(double tempC, int ticks, double velocidad) {
        if (!Double.isFinite(tempC) || ticks <= 0) return tempC;
        double vel = ModeloTemperatura.velocidadSegura(velocidad);
        double tau = Math.max(1.0, tauTicks() / vel);
        return ModeloTemperatura.enfriar(tempC, ModeloTemperatura.AMBIENTE_C, ticks, tau);
    }

    /** Descompone el metal de un canal (o tapón) en piezas recuperables sin perder masa. */
    public static List<CrisolLogica.Pieza> piezas(String materialId, double mb) {
        List<CrisolLogica.Pieza> out = new ArrayList<>();
        if (materialId == null || materialId.isEmpty() || mb <= 1e-6) return out;
        if (!FormasMetal.esMetal(materialId)) {
            // Arrabio u otro metal fuera de las formas de H1: gota con su masa exacta.
            out.add(new CrisolLogica.Pieza("erosionflow:molten_drop", 1, true, mb));
            return out;
        }
        out.addAll(CrisolLogica.descomponer(materialId, mb));
        return out;
    }

    /** Masa total que representan unas piezas (para pruebas de conservación). */
    public static double masaTotal(List<CrisolLogica.Pieza> piezas) {
        return CrisolLogica.masaTotal(piezas);
    }
}
