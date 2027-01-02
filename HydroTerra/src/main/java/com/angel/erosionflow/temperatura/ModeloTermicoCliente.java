package com.angel.erosionflow.temperatura;

/**
 * H3-F14 fix ronda 4: predicción cliente de la temperatura entre
 * sincronizaciones (cada 20 ticks). El servidor enfría con el modelo
 * analítico {@code Tamb + (T0-Tamb)·e^(-t/τ)}; aquí se estima τ a partir de
 * dos muestras consecutivas del servidor y se extrapola el mismo modelo en
 * cada fotograma, de modo que el brillo/color baja de forma continua durante
 * toda la vida del líquido (y del sólido caliente) en vez de dar escalones de
 * 1 s. Ante una corrección residual pequeña (redondeo/float) se mezcla con
 * vida media de 0,2 s para no dar saltos. Clase pura, sin dependencias de
 * Minecraft, testeable en JUnit.
 */
public final class ModeloTermicoCliente {

    public static final double AMBIENTE = ModeloTemperatura.AMBIENTE_C;
    public static final double TAU_MIN = 0.5;
    public static final double TAU_MAX = 1.0e7;
    /** Constante (ticks) de desvanecimiento del residuo de predicción. */
    public static final double TAU_ERROR_TICKS = 4.0;

    private boolean valido;
    private double anclaTemp = AMBIENTE;
    private double anclaTick;
    private double tauTicks = -1.0;
    private double errorTemp;
    private double errorTick;
    private boolean pendiente;
    private double pendienteTemp = AMBIENTE;
    private double pendienteFallback = -1.0;
    private boolean pendienteEstimar = true;
    private boolean usarEstimacion = true;
    private double mostrada = AMBIENTE;

    /** Programa una sincronización; se aplica en el siguiente avance con el tick actual. */
    public void solicitar(double tempC, double fallbackTauTicks) {
        solicitar(tempC, fallbackTauTicks, true);
    }

    /**
     * Programa una sincronización indicando si se permite estimar τ con las
     * muestras (útil para líquidos y sólidos, donde se conoce el τ del modelo
     * del servidor y un cambio de comando no debe confundirse con enfriamiento).
     */
    public void solicitar(double tempC, double fallbackTauTicks, boolean estimarTau) {
        this.pendiente = true;
        this.pendienteTemp = Double.isFinite(tempC) ? tempC : AMBIENTE;
        this.pendienteFallback = fallbackTauTicks;
        this.pendienteEstimar = estimarTau;
    }

    public boolean tienePendiente() {
        return pendiente;
    }

    /** Aplica la sincronización pendiente si existe; devuelve true si la aplicó. */
    public boolean aplicarPendiente(double tickNow) {
        if (!pendiente) return false;
        pendiente = false;
        sincronizar(pendienteTemp, tickNow, pendienteFallback, pendienteEstimar);
        return true;
    }

    /** Reinicia con una temperatura y tick conocidos (entrada nueva o cambio de mundo). */
    public void reiniciar(double tempC, double tickNow, double fallbackTauTicks) {
        valido = true;
        pendiente = false;
        anclaTemp = Double.isFinite(tempC) ? tempC : AMBIENTE;
        anclaTick = tickNow;
        tauTicks = fallbackTauTicks > 0.0 ? Math.min(TAU_MAX, Math.max(TAU_MIN, fallbackTauTicks)) : -1.0;
        errorTemp = 0.0;
        errorTick = tickNow;
        mostrada = anclaTemp;
    }

    /**
     * Recibe una nueva temperatura del servidor. Si baja respecto a la
     * anterior, estima τ con el intervalo transcurrido; si sube (calentamiento
     * o agua), reinicia la predicción con el τ de respaldo.
     */
    public void sincronizar(double tempC, double tickNow, double fallbackTauTicks) {
        sincronizar(tempC, tickNow, fallbackTauTicks, true);
    }

    public void sincronizar(double tempC, double tickNow, double fallbackTauTicks, boolean estimarTau) {
        if (!Double.isFinite(tempC)) tempC = AMBIENTE;
        if (!valido) {
            reiniciar(tempC, tickNow, fallbackTauTicks);
            return;
        }
        double predAntes = predecir(tickNow);
        double dt = tickNow - anclaTick;
        if (tempC > anclaTemp + 0.05) {
            // Calentamiento: no extrapolar hacia abajo con τ viejo.
            tauTicks = fallbackTauTicks > 0.0 ? Math.min(TAU_MAX, Math.max(TAU_MIN, fallbackTauTicks)) : tauTicks;
        } else if (estimarTau && dt >= 10.0 && tempC < anclaTemp - 1e-5
                && anclaTemp > AMBIENTE + 0.05 && tempC > AMBIENTE + 0.05) {
            double ratio = (anclaTemp - AMBIENTE) / (tempC - AMBIENTE);
            if (ratio > 1.0 + 1e-9) {
                double tauEst = dt / Math.log(ratio);
                if (tauEst >= TAU_MIN && tauEst <= TAU_MAX) tauTicks = tauEst;
            }
        } else if (tempC <= AMBIENTE + 0.5) {
            tauTicks = -1.0;
        }
        if (fallbackTauTicks > 0.0 && (!estimarTau || tauTicks <= 0.0)) {
            tauTicks = Math.min(TAU_MAX, Math.max(TAU_MIN, fallbackTauTicks));
        }
        // Ancla nueva; el residuo predAntes - tempC se desvanece suavemente.
        errorTemp = predAntes - tempC;
        // Un salto grande (calentamiento por comando, teletransporte de
        // datos, etc.) no debe interpolarse durante segundos: se aplica directo.
        if (Math.abs(errorTemp) < 0.05 || Math.abs(errorTemp) > 40.0) errorTemp = 0.0;
        errorTick = tickNow;
        anclaTemp = tempC;
        anclaTick = tickNow;
        mostrada = predecir(tickNow);
    }

    /** Temperatura predicha/mezclada en el tick continuo dado. */
    public double predecir(double tickNow) {
        if (!valido) return AMBIENTE;
        double t = anclaTemp;
        double dt = tickNow - anclaTick;
        if (dt > 0.0 && tauTicks > 0.0 && t > AMBIENTE) {
            t = ModeloTemperatura.enfriar(t, AMBIENTE, dt, tauTicks);
        }
        if (errorTemp != 0.0) {
            double de = Math.max(0.0, tickNow - errorTick);
            t += errorTemp * Math.exp(-de / TAU_ERROR_TICKS);
        }
        return Math.max(AMBIENTE, t);
    }

    /** Avanza hasta el tick indicado y devuelve la temperatura mostrada. */
    public double avanzarYMostrar(double tickNow) {
        aplicarPendiente(tickNow);
        mostrada = predecir(tickNow);
        return mostrada;
    }

    /** Última temperatura mostrada (sin volver a evaluar). */
    public double mostrada() {
        return mostrada;
    }

    public double tauEstimada() {
        return tauTicks;
    }

    public double anclaTemp() {
        return anclaTemp;
    }

    public double anclaTick() {
        return anclaTick;
    }

    public boolean valido() {
        return valido;
    }

    public void limpiar() {
        valido = false;
        pendiente = false;
        anclaTemp = AMBIENTE;
        anclaTick = 0.0;
        tauTicks = -1.0;
        errorTemp = 0.0;
        errorTick = 0.0;
        mostrada = AMBIENTE;
    }

    /** τ de referencia del metal líquido con la configuración activa (ticks). */
    public static double tauLiquidoPorDefecto() {
        try {
            return MetalFundido.activos().tauTicks()
                    / ModeloTemperatura.velocidadSegura(
                            com.angel.erosionflow.config.EFConfig.velocidadTermica());
        } catch (RuntimeException | LinkageError sinConfig) {
            return MetalFundido.Parametros.POR_DEFECTO.tauTicks();
        }
    }

    /** τ de referencia de un bloque sólido de masa completa (ticks). */
    public static double tauSolidoPorDefecto() {
        try {
            return 9.0 * ModeloTemperatura.TAU_LINGOTE_HIERRO_TICKS
                    / ModeloTemperatura.velocidadSegura(
                            com.angel.erosionflow.config.EFConfig.velocidadTermica());
        } catch (RuntimeException | LinkageError sinConfig) {
            return 9.0 * ModeloTemperatura.TAU_LINGOTE_HIERRO_TICKS;
        }
    }
}
