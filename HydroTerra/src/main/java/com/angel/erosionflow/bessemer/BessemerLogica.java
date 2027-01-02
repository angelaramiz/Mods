package com.angel.erosionflow.bessemer;

import com.angel.erosionflow.cobre.EstadoAcero;
import com.angel.erosionflow.cobre.RevestimientoHorno;
import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.edad.Era;

/**
 * Lógica pura del convertidor Bessemer (H12-F2): carga de arrabio por
 * arriba, soplado con aire movido a vapor (sin combustible), calentamiento
 * por oxidación del carbono hasta ~1,600 °C, resultado según los ticks
 * soplados (en su punto / frágil / degradado) y vida de campaña del
 * revestimiento de sílice.
 */
public final class BessemerLogica {
    private BessemerLogica() {}

    public static final int DURACION_OPTIMA_TICKS = 400;
    public static final int VENTANA_LISTO_INICIO = 360;
    public static final int VENTANA_LISTO_FIN = 440;
    public static final double TEMP_MAX_BANO_C = 1600.0;
    /** Temperatura de salida del acero, compatible con el límite de 1,500 °C del canal nivel 1. */
    public static final double TEMP_SANGRADO_MAX_C = 1500.0;
    public static final double PERDIDA_POR_TICK_EXCESO = 0.0005;
    public static final double PERDIDA_MAXIMA = 0.25;
    public static final int ESCORIA_ITEMS_BASE = 2;
    public static final double ESCORIA_MB_BASE = 50.0;

    public static final double CAPACIDAD_DEFECTO_MB = 1296.0;
    public static final int CAPACIDAD_PEPITAS = 81;
    public static final double CAUDAL_DEFECTO_MB_TICK = 16.0;
    public static final int CAUDAL_PEPITAS_TICK = 1;
    public static final double VAPOR_DEFECTO_MB_TICK = 1.0;
    public static final int INTERVALO_DEFECTO_TICKS = 5;
    public static final int VIDA_DEFECTO_COLADAS = 12;

    // ---- configuración con respaldo (pruebas sin config cargada) ----
    public static int vidaColadas() {
        try {
            return Math.max(2, EFConfig.BESSEMER_VIDA_COLADAS.get());
        } catch (RuntimeException | LinkageError sinConfig) {
            return VIDA_DEFECTO_COLADAS;
        }
    }

    public static double capacidadCargaMb() {
        try {
            double v = EFConfig.BESSEMER_CAPACIDAD_MB.get();
            // Migración H3-F15: configuración vieja con 1,000 mB -> 1,296 mB.
            if (Math.abs(v - 1000.0) < 1e-9) return CAPACIDAD_DEFECTO_MB;
            return Double.isFinite(v) && v > 0 ? v : CAPACIDAD_DEFECTO_MB;
        } catch (RuntimeException | LinkageError sinConfig) {
            return CAPACIDAD_DEFECTO_MB;
        }
    }

    public static int capacidadPepitas() {
        return Math.max(1, com.angel.erosionflow.temperatura.MetalPepitas
                .redondearPepitas(capacidadCargaMb()));
    }

    public static double caudalSangradoPorTick() {
        try {
            double v = EFConfig.BESSEMER_CAUDAL_SANGRADO_MB.get();
            // Migración: el caudal viejo de 25 mB/tick no era pepita entera -> 16 mB (1 pepita).
            if (Math.abs(v - 25.0) < 1e-9) return CAUDAL_DEFECTO_MB_TICK;
            return Double.isFinite(v) && v > 0
                    ? Math.max(16.0, Math.round(v / 16.0) * 16.0) : CAUDAL_DEFECTO_MB_TICK;
        } catch (RuntimeException | LinkageError sinConfig) {
            return CAUDAL_DEFECTO_MB_TICK;
        }
    }

    public static int caudalSangradoPepitasTick() {
        return Math.max(1, com.angel.erosionflow.temperatura.MetalPepitas
                .redondearPepitas(caudalSangradoPorTick()));
    }

    public static double vaporPorTick() {
        try {
            double v = EFConfig.BESSEMER_VAPOR_POR_TICK.get();
            return Double.isFinite(v) && v > 0 ? v : VAPOR_DEFECTO_MB_TICK;
        } catch (RuntimeException | LinkageError sinConfig) {
            return VAPOR_DEFECTO_MB_TICK;
        }
    }

    public static int intervaloTicks() {
        try {
            return Math.max(1, EFConfig.BESSEMER_INTERVALO_TICKS.get());
        } catch (RuntimeException | LinkageError sinConfig) {
            return INTERVALO_DEFECTO_TICKS;
        }
    }

    public static double velocidadTermica() {
        try {
            return EFConfig.velocidadTermica();
        } catch (RuntimeException | LinkageError sinConfig) {
            return 1.0;
        }
    }

    // ---- carga ----
    public enum Rechazo {
        NINGUNO, MATERIAL_NO_ARRABIO, TEMPERATURA_BAJA, LLENO, SOPLANDO, ESPERANDO_SANGRADO, REVESTIMIENTO_AGOTADO
    }

    public record RecepcionCarga(double aceptadoMb, double cargaMb, double tempC, Rechazo rechazo) {
        public boolean aceptada() {
            return aceptadoMb > 1e-9;
        }
    }

    public static boolean esArrabioValido(String material, double tempC) {
        return Arrabio.esArrabio(material) && Arrabio.estaLiquidoYCaliente(tempC);
    }

    public static RecepcionCarga recibirCarga(double cargaMb, double tempActual, boolean soplando,
                                              boolean esperaSangrado, boolean revestimientoAgotado,
                                              String material, double mbNueva, double tempNueva) {
        double actual = Math.max(0, cargaMb);
        if (soplando) return new RecepcionCarga(0, actual, tempActual, Rechazo.SOPLANDO);
        if (esperaSangrado) return new RecepcionCarga(0, actual, tempActual, Rechazo.ESPERANDO_SANGRADO);
        if (revestimientoAgotado) return new RecepcionCarga(0, actual, tempActual, Rechazo.REVESTIMIENTO_AGOTADO);
        if (!Arrabio.esArrabio(material)) return new RecepcionCarga(0, actual, tempActual, Rechazo.MATERIAL_NO_ARRABIO);
        if (!Arrabio.estaLiquidoYCaliente(tempNueva)) {
            return new RecepcionCarga(0, actual, tempActual, Rechazo.TEMPERATURA_BAJA);
        }
        if (mbNueva <= 1e-9 || !Double.isFinite(mbNueva)) {
            return new RecepcionCarga(0, actual, tempActual, Rechazo.LLENO);
        }
        double espacio = Math.max(0, capacidadCargaMb() - actual);
        double aceptado = Math.min(mbNueva, espacio);
        if (aceptado <= 1e-9) return new RecepcionCarga(0, actual, tempActual, Rechazo.LLENO);
        double total = actual + aceptado;
        double temp = actual <= 1e-9 ? tempNueva
                : (actual * tempActual + aceptado * tempNueva) / total;
        return new RecepcionCarga(aceptado, total, temp, Rechazo.NINGUNO);
    }

    public record RecepcionCargaPepitas(int aceptadas, int carga, double tempC, Rechazo rechazo) {
        public boolean aceptada() { return aceptadas > 0; }
    }

    /** H3-F15/F18: recepción en pepitas enteras (capacidad 81). */
    public static RecepcionCargaPepitas recibirCargaPepitas(int cargaPepitas, double tempActual,
                                                           boolean soplando, boolean esperaSangrado,
                                                           boolean revestimientoAgotado,
                                                           String material, int pepitasNuevas,
                                                           double tempNueva) {
        int actual = Math.max(0, cargaPepitas);
        if (soplando) return new RecepcionCargaPepitas(0, actual, tempActual, Rechazo.SOPLANDO);
        if (esperaSangrado) return new RecepcionCargaPepitas(0, actual, tempActual, Rechazo.ESPERANDO_SANGRADO);
        if (revestimientoAgotado) return new RecepcionCargaPepitas(0, actual, tempActual, Rechazo.REVESTIMIENTO_AGOTADO);
        if (!Arrabio.esArrabio(material)) return new RecepcionCargaPepitas(0, actual, tempActual, Rechazo.MATERIAL_NO_ARRABIO);
        if (!Arrabio.estaLiquidoYCaliente(tempNueva)) {
            return new RecepcionCargaPepitas(0, actual, tempActual, Rechazo.TEMPERATURA_BAJA);
        }
        if (pepitasNuevas <= 0) return new RecepcionCargaPepitas(0, actual, tempActual, Rechazo.LLENO);
        int espacio = Math.max(0, capacidadPepitas() - actual);
        int aceptado = Math.min(pepitasNuevas, espacio);
        if (aceptado <= 0) return new RecepcionCargaPepitas(0, actual, tempActual, Rechazo.LLENO);
        int total = actual + aceptado;
        double temp = actual <= 0 ? tempNueva
                : (actual * tempActual + aceptado * tempNueva) / (double) total;
        return new RecepcionCargaPepitas(aceptado, total, temp, Rechazo.NINGUNO);
    }

    // ---- soplado ----
    /** Avance de ticks de proceso con el multiplicador global de tiempo. */
    public static double avanceTicks(int dt, double velocidad) {
        double v = Double.isFinite(velocidad) && velocidad > 0 ? velocidad : 1.0;
        return dt * v;
    }

    /** Calentamiento por oxidación del carbono: de la temperatura de carga hacia ~1,600 °C. */
    public static double temperaturaBano(double ticksSoplados, double tempInicial) {
        double t0 = Double.isFinite(tempInicial) ? Math.max(20.0, Math.min(TEMP_MAX_BANO_C, tempInicial))
                : Arrabio.FUSION_C;
        double t = Math.max(0, ticksSoplados);
        double v = TEMP_MAX_BANO_C - (TEMP_MAX_BANO_C - t0) * Math.exp(-t / 150.0);
        return Math.min(TEMP_MAX_BANO_C, Math.max(t0, v));
    }

    /** Carbono restante aproximado en el baño (% en peso). */
    public static double carbonoPct(double ticksSoplados, double carbonoInicialPct) {
        double t = Math.max(0, ticksSoplados);
        return Math.max(0.0, carbonoInicialPct * (1.0 - t / DURACION_OPTIMA_TICKS));
    }

    public static boolean debeSeguirSoplando(int ticksSoplados) {
        return ticksSoplados < DURACION_OPTIMA_TICKS + 1000;
    }

    /** Estado de la llama sobre la boca: 0 sin llama, 1 soplado, 2 listo (baja), 3 exceso. */
    public static int llama(int ticksSoplados, boolean soplando) {
        if (!soplando) return 0;
        if (ticksSoplados < VENTANA_LISTO_INICIO) return 1;
        if (ticksSoplados <= VENTANA_LISTO_FIN) return 2;
        return 3;
    }

    /** Acero en su punto, frágil por soplado corto o degradado por soplado excesivo. */
    public record Resultado(double aceroMb, String estadoAcero, double metalPerdidoMb,
                            double escoriaMb, int escoriaItems, String detalle) {
        public boolean enSuPunto() {
            return EstadoAcero.EN_SU_PUNTO.equals(estadoAcero);
        }

        public boolean fragil() {
            return EstadoAcero.FRAGIL.equals(estadoAcero);
        }

        public boolean degradado() {
            return EstadoAcero.DEGRADADO.equals(estadoAcero);
        }
    }

    public static Resultado evaluar(int ticksSoplados, double cargaMb) {
        double carga = Math.max(0, cargaMb);
        int t = Math.max(0, ticksSoplados);
        if (t < VENTANA_LISTO_INICIO) {
            return new Resultado(carga, EstadoAcero.FRAGIL, 0.0, ESCORIA_MB_BASE,
                    ESCORIA_ITEMS_BASE, "Soplado detenido antes de tiempo: acero frágil");
        }
        if (t <= VENTANA_LISTO_FIN) {
            return new Resultado(carga, EstadoAcero.EN_SU_PUNTO, 0.0, ESCORIA_MB_BASE,
                    ESCORIA_ITEMS_BASE, "Acero en su punto");
        }
        double fraccion = Math.min(PERDIDA_MAXIMA, (t - VENTANA_LISTO_FIN) * PERDIDA_POR_TICK_EXCESO);
        double perdido = carga * fraccion;
        double acero = carga - perdido;
        int items = ESCORIA_ITEMS_BASE + (perdido > 1e-9 ? 1 : 0);
        return new Resultado(acero, EstadoAcero.DEGRADADO, perdido,
                ESCORIA_MB_BASE + perdido, items,
                "Soplado excesivo: se quemó el hierro");
    }

    public record ResultadoPepitas(int aceroPepitas, int metalPerdidoPepitas,
                                   int escoriaItems, double escoriaMb, String estadoAcero,
                                   String detalle) {}

    /** Evaluación del soplado en pepitas enteras conservando acero + perdido = carga. */
    public static ResultadoPepitas evaluarPepitas(int cargaPepitas, int ticksSoplados) {
        int carga = Math.max(0, cargaPepitas);
        int t = Math.max(0, ticksSoplados);
        if (t < VENTANA_LISTO_INICIO) {
            return new ResultadoPepitas(carga, 0, ESCORIA_ITEMS_BASE, ESCORIA_MB_BASE,
                    EstadoAcero.FRAGIL, "Soplado detenido antes de tiempo: acero frágil");
        }
        if (t <= VENTANA_LISTO_FIN) {
            return new ResultadoPepitas(carga, 0, ESCORIA_ITEMS_BASE, ESCORIA_MB_BASE,
                    EstadoAcero.EN_SU_PUNTO, "Acero en su punto");
        }
        double fraccion = Math.min(PERDIDA_MAXIMA, (t - VENTANA_LISTO_FIN) * PERDIDA_POR_TICK_EXCESO);
        int perdido = (int) Math.round(carga * fraccion);
        if (fraccion > 0 && perdido <= 0 && carga > 0) perdido = 1;
        if (perdido > carga) perdido = carga;
        int acero = carga - perdido;
        int items = ESCORIA_ITEMS_BASE + (perdido > 0 ? 1 : 0);
        return new ResultadoPepitas(acero, perdido, items,
                ESCORIA_MB_BASE + com.angel.erosionflow.temperatura.MetalPepitas.mb(perdido),
                EstadoAcero.DEGRADADO, "Soplado excesivo: se quemó el hierro");
    }

    /** mB que se pueden derivar del acero pendiente (pepitas enteras). */
    public static int derivarPepitas(int aceroPepitas, int huecoPepitas, int dt) {
        if (aceroPepitas <= 0 || huecoPepitas <= 0 || dt <= 0) return 0;
        int caudal = Math.max(0, dt) * caudalSangradoPepitasTick();
        return Math.min(aceroPepitas, Math.min(huecoPepitas, caudal));
    }

    /** Temperatura de salida del acero: apta para el canal de nivel 1 (≤ 1,500 °C). */
    public static double temperaturaSangrado(double tempBanoC) {
        double t = Double.isFinite(tempBanoC) ? tempBanoC : TEMP_SANGRADO_MAX_C;
        return Math.min(TEMP_SANGRADO_MAX_C, Math.max(Arrabio.FUSION_C, t));
    }

    public static double caudalSangrado(int dt) {
        return Math.max(0, dt) * caudalSangradoPorTick();
    }

    /** mB que se pueden derivar del acero pendiente hacia un destino con hueco. */
    public static double derivar(double aceroMb, double huecoDestino, int dt) {
        if (!(aceroMb > 0) || !(huecoDestino > 0)) return 0;
        return Math.min(aceroMb, Math.min(huecoDestino, caudalSangrado(dt)));
    }

    public static boolean valvulaAbierta(boolean palanca, boolean redstone) {
        return palanca || redstone;
    }

    public static boolean puedeSoplar(boolean tieneSoplador, boolean tieneVapor, double cargaMb,
                                      boolean estructuraValida, boolean revestimientoAgotado) {
        return tieneSoplador && tieneVapor && cargaMb > 1e-9 && estructuraValida && !revestimientoAgotado;
    }

    public static double vaporNecesario(int dt) {
        return Math.max(0, dt) * vaporPorTick();
    }

    // ---- actividad / rendimiento ----
    public static boolean debeTickear(boolean soplando, double cargaMb, double aceroPendienteMb) {
        return soplando || cargaMb > 1e-9 || aceroPendienteMb > 1e-9;
    }

    public static boolean tieneDatosActivos(boolean soplando, double cargaMb, double aceroPendienteMb,
                                            int usadosRevestimiento) {
        return debeTickear(soplando, cargaMb, aceroPendienteMb) || usadosRevestimiento > 0;
    }

    // ---- revestimiento de sílice (vida de campaña) ----
    public static int trasColada(int usados, int max) {
        return RevestimientoHorno.trasCiclo(usados, max);
    }

    public static int grietas(int usados, int max) {
        return RevestimientoHorno.grietas(usados, max);
    }

    public static boolean revestimientoAgotado(int usados, int max) {
        int m = Math.max(1, max);
        return RevestimientoHorno.normalizarCiclos(usados, m) >= m;
    }

    public static int revestirNuevo() {
        return 0;
    }

    // ---- era ----
    public static boolean eraPermite(Era era, boolean creativo) {
        return creativo || (era != null && era.esAlMenos(Era.ACERO));
    }
}
