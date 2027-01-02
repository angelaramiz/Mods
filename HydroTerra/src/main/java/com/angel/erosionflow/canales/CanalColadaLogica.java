package com.angel.erosionflow.canales;

import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.temperatura.Aislamiento;
import com.angel.erosionflow.temperatura.CrisolLogica;
import com.angel.erosionflow.temperatura.FormasMetal;
import com.angel.erosionflow.temperatura.MetalPepitas;
import com.angel.erosionflow.temperatura.ModeloTemperatura;

import java.util.ArrayList;
import java.util.List;

/**
 * Lógica pura de los canales de colada (H3-F11 + H3-F15): capacidad 81
 * pepitas (1,296 mB), caudal 15 pepitas (240 mB) por intervalo de 8 ticks,
 * límite térmico del revestimiento de nivel 1 (~1,500 °C), recepción en
 * pepitas enteras conservando temperatura y solidificación en tapón.
 */
public final class CanalColadaLogica {
    private CanalColadaLogica() {}

    public static final double CAPACIDAD_DEFECTO_MB = 1296.0;
    public static final double CAUDAL_DEFECTO_MB = 240.0;
    public static final int CAPACIDAD_PEPITAS = MetalPepitas.PEPITAS_CANAL;
    public static final int CAUDAL_PEPITAS = 15;
    public static final int INTERVALO_DEFECTO_TICKS = 8;
    public static final double TAU_DEFECTO_TICKS = 1200.0;
    public static final double LIMITE_NIVEL1_DEFECTO_C = 1500.0;
    public static final double FUSION_ARABIO_C = 1150.0;

    public static int capacidadPepitas() {
        return Math.max(1, MetalPepitas.redondearPepitas(capacidad()));
    }

    public static double capacidad() {
        try {
            double v = EFConfig.CANAL_CAPACIDAD_MB.get();
            // Migración H3-F15: configuración vieja con el antiguo 1,000 mB.
            if (Math.abs(v - 1000.0) < 1e-9) return CAPACIDAD_DEFECTO_MB;
            return Double.isFinite(v) && v > 0 ? v : CAPACIDAD_DEFECTO_MB;
        } catch (RuntimeException | LinkageError sinConfig) {
            return CAPACIDAD_DEFECTO_MB;
        }
    }

    public static int caudalPepitas() {
        try {
            double v = EFConfig.CANAL_CAUDAL_MB.get();
            if (!Double.isFinite(v) || v <= 0) return CAUDAL_PEPITAS;
            // Configuración vieja 250 mB -> 240 mB (15 pepitas).
            if (Math.abs(v - 250.0) < 1e-9) return CAUDAL_PEPITAS;
            return Math.max(1, MetalPepitas.redondearPepitas(v));
        } catch (RuntimeException | LinkageError sinConfig) {
            return CAUDAL_PEPITAS;
        }
    }

    public static double caudal() {
        return MetalPepitas.mb(caudalPepitas());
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

    /** Espacio libre en pepitas para un material en un canal. */
    public static int espacioParaPepitas(String materialActual, int pepitasActual, String materialNuevo) {
        if (materialNuevo == null || materialNuevo.isEmpty()) return 0;
        if (materialActual != null && !materialActual.isEmpty() && !materialActual.equals(materialNuevo)) {
            return 0;
        }
        return Math.max(0, capacidadPepitas() - Math.max(0, pepitasActual));
    }

    /** Compatibilidad en mB. */
    public static double espacioPara(String materialActual, double mbActual, String materialNuevo) {
        return MetalPepitas.mb(espacioParaPepitas(materialActual,
                Math.max(0, (int) Math.ceil(Math.max(0, mbActual) / MetalPepitas.MB_POR_PEPITA)),
                materialNuevo));
    }

    public record Recepcion(int pepitasAceptadas, int pepitasTotal, double tempC,
                            boolean rechazadoPorTemperatura, boolean rechazadoPorMaterial) {
        public boolean aceptada() {
            return pepitasAceptadas > 0;
        }
        public double aceptadoMb() {
            return MetalPepitas.mb(pepitasAceptadas);
        }
        public double totalMb() {
            return MetalPepitas.mb(pepitasTotal);
        }
    }

    /**
     * Recepción en pepitas enteras: conserva masa y temperatura (media
     * ponderada), rechaza por encima del límite del nivel 1 o de otro metal.
     */
    public static Recepcion recibirPepitas(String materialActual, int pepitasActual, double tempActual,
                                           String materialNuevo, int pepitasNuevas, double tempNuevo) {
        int actual = Math.max(0, pepitasActual);
        if (materialNuevo == null || materialNuevo.isEmpty() || pepitasNuevas <= 0
                || !Double.isFinite(tempNuevo)) {
            return new Recepcion(0, actual, tempActual, false, false);
        }
        if (!aceptaTemperatura(tempNuevo)) {
            return new Recepcion(0, actual, tempActual, true, false);
        }
        boolean vacio = materialActual == null || materialActual.isEmpty() || actual <= 0;
        if (!vacio && !materialActual.equals(materialNuevo)) {
            return new Recepcion(0, actual, tempActual, false, true);
        }
        int espacio = Math.max(0, capacidadPepitas() - actual);
        int aceptado = Math.min(pepitasNuevas, espacio);
        if (aceptado <= 0) {
            return new Recepcion(0, actual, tempActual, false, false);
        }
        int total = actual + aceptado;
        double nuevaTemp = vacio ? tempNuevo
                : (actual * tempActual + aceptado * tempNuevo) / (double) total;
        return new Recepcion(aceptado, total, nuevaTemp, false, false);
    }

    /** Compatibilidad: recibe mB y los convierte a pepitas enteras. */
    public static Recepcion recibir(String materialActual, double mbActual, double tempActual,
                                    String materialNuevo, double mbNuevo, double tempNuevo) {
        int actualP = MetalPepitas.pepitasDesdeMb(mbActual, "canal");
        int nuevoP = MetalPepitas.pepitasDesdeMb(mbNuevo, "canal");
        return recibirPepitas(materialActual, actualP, tempActual, materialNuevo, nuevoP, tempNuevo);
    }

    /** Enfriamiento analítico del metal en el canal con el tau propio del canal. */
    public static double enfriar(double tempC, int ticks, double velocidad) {
        if (!Double.isFinite(tempC) || ticks <= 0) return tempC;
        double vel = ModeloTemperatura.velocidadSegura(velocidad);
        double tau = Math.max(1.0, tauTicks() / vel);
        return ModeloTemperatura.enfriar(tempC, ModeloTemperatura.AMBIENTE_C, ticks, tau);
    }

    /** Descompone metal en mB (compatibilidad) en piezas recuperables. */
    public static List<CrisolLogica.Pieza> piezas(String materialId, double mb) {
        List<CrisolLogica.Pieza> out = new ArrayList<>();
        if (materialId == null || materialId.isEmpty() || mb <= 1e-6) return out;
        if (!FormasMetal.esMetal(materialId)) {
            out.add(new CrisolLogica.Pieza("erosionflow:molten_drop", 1, true, mb));
            return out;
        }
        out.addAll(CrisolLogica.descomponer(materialId, mb));
        return out;
    }

    public static double masaTotal(List<CrisolLogica.Pieza> piezas) {
        return CrisolLogica.masaTotal(piezas);
    }
}
