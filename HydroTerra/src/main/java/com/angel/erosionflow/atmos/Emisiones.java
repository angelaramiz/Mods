package com.angel.erosionflow.atmos;

/**
 * Cálculo centralizado de emisiones de contaminantes (H6-F1). Puro (sin
 * Minecraft): lo usan las máquinas, los hornos vanilla, las fogatas, las
 * chimeneas y los filtros, y lo comprueban las pruebas JUnit.
 *
 * <p>Perfiles por combustible (unidades por segundo de combustión continua):</p>
 * <ul>
 *   <li>Carbón mineral: mucho polvo y SO2 por su azufre.</li>
 *   <li>Carbón vegetal: menos SO2 y menos polvo que el mineral.</li>
 *   <li>Coque: menos polvo que el mineral, pero sigue emitiendo CO2.</li>
 *   <li>Creosota: residuo líquido, poca emisión.</li>
 *   <li>Madera/fogata: emisión pequeña (fuente temprana).</li>
 * </ul>
 *
 * <p>La temperatura multiplica las emisiones de forma limitada (factor
 * 0.75..1.25 entre 300 °C y 1,600 °C). Una combustión con poco aire o baja
 * temperatura produce más CO; el aire forzado reduce la proporción de CO a
 * un 35 %. El crisol calentado solo por lava no tiene perfil de combustible
 * y por tanto no emite gases de combustión.</p>
 */
public final class Emisiones {
    private Emisiones() {}

    /** Combustibles reconocidos por el motor de emisiones. */
    public enum Perfil {
        CARBON_MINERAL, CARBON_VEGETAL, COQUE, CREOSOTA, MADERA, ALMA, NINGUNO
    }

    /** Tipo de proceso que emite (ajusta el caudal con un factor acotado). */
    public enum TipoEmisor {
        HORNO(1.0f), ALTO_HORNO(1.25f), AHUMADOR(0.8f), CALDERA(0.85f),
        FUNDIDORA(0.35f), CRISOL(0.5f), FOGATA(1.0f), GENERICO(1.0f);

        public final float factor;
        TipoEmisor(float factor) { this.factor = factor; }
    }

    /** Tasas por segundo indexadas por {@link AtmosGas#index}. */
    public record Tasa(int co2, int ch4, int n2o, int so2, int hfc, int sf6,
                       int steam, int co, int dust) {
        public static final Tasa VACIA = new Tasa(0, 0, 0, 0, 0, 0, 0, 0, 0);

        public int get(AtmosGas gas) {
            return switch (gas) {
                case CO2 -> co2;
                case CH4 -> ch4;
                case N2O -> n2o;
                case SO2 -> so2;
                case HFC -> hfc;
                case SF6 -> sf6;
                case STEAM -> steam;
                case CO -> co;
                case DUST -> dust;
            };
        }

        public int[] aArreglo() {
            int[] v = new int[AtmosGas.values().length];
            for (AtmosGas g : AtmosGas.values()) v[g.index] = get(g);
            return v;
        }

        public static Tasa deArreglo(int[] v) {
            if (v == null) return VACIA;
            return new Tasa(
                    v.length > AtmosGas.CO2.index ? v[AtmosGas.CO2.index] : 0,
                    v.length > AtmosGas.CH4.index ? v[AtmosGas.CH4.index] : 0,
                    v.length > AtmosGas.N2O.index ? v[AtmosGas.N2O.index] : 0,
                    v.length > AtmosGas.SO2.index ? v[AtmosGas.SO2.index] : 0,
                    v.length > AtmosGas.HFC.index ? v[AtmosGas.HFC.index] : 0,
                    v.length > AtmosGas.SF6.index ? v[AtmosGas.SF6.index] : 0,
                    v.length > AtmosGas.STEAM.index ? v[AtmosGas.STEAM.index] : 0,
                    v.length > AtmosGas.CO.index ? v[AtmosGas.CO.index] : 0,
                    v.length > AtmosGas.DUST.index ? v[AtmosGas.DUST.index] : 0);
        }

        public Tasa mas(Tasa o) {
            if (o == null) return this;
            return new Tasa(co2 + o.co2, ch4 + o.ch4, n2o + o.n2o, so2 + o.so2,
                    hfc + o.hfc, sf6 + o.sf6, steam + o.steam, co + o.co, dust + o.dust);
        }

        public Tasa escalar(double f) {
            if (f <= 0) return VACIA;
            return new Tasa(redondear(co2, f), redondear(ch4, f), redondear(n2o, f),
                    redondear(so2, f), redondear(hfc, f), redondear(sf6, f),
                    redondear(steam, f), redondear(co, f), redondear(dust, f));
        }

        private static int redondear(int v, double f) {
            if (v <= 0) return 0;
            return Math.max(1, (int) Math.round(v * f));
        }

        public boolean vacia() {
            return co2 == 0 && ch4 == 0 && n2o == 0 && so2 == 0 && hfc == 0
                    && sf6 == 0 && steam == 0 && co == 0 && dust == 0;
        }

        public int totalDanino() {
            return co2 + ch4 + n2o + so2 + hfc + sf6 + co + dust;
        }

        public AtmosGas dominante() {
            return AtmosphereSim.dominant(aArreglo());
        }
    }

    /** Perfil base del combustible (antes de temperatura y del proceso). */
    public static Tasa perfilBase(Perfil perfil) {
        if (perfil == null) return Tasa.VACIA;
        return switch (perfil) {
            case CARBON_MINERAL -> new Tasa(18, 0, 0, 5, 0, 0, 0, 4, 8);
            case CARBON_VEGETAL -> new Tasa(14, 0, 0, 1, 0, 0, 0, 3, 3);
            case COQUE -> new Tasa(20, 0, 0, 2, 0, 0, 0, 2, 1);
            case CREOSOTA -> new Tasa(10, 0, 0, 1, 0, 0, 0, 2, 0);
            case MADERA -> new Tasa(4, 0, 0, 0, 0, 0, 0, 1, 1);
            case ALMA -> new Tasa(2, 0, 0, 4, 0, 0, 0, 1, 1);
            case NINGUNO -> Tasa.VACIA;
        };
    }

    /** Factor de temperatura acotado: 0.75 a 300 °C → 1.25 a 1,600 °C o más. */
    public static double factorTemperatura(double tempC) {
        if (!Double.isFinite(tempC)) return 1.0;
        double t = Math.max(0.0, Math.min(1.0, (tempC - 300.0) / 1300.0));
        return 0.75 + 0.5 * t;
    }

    /** Factor de CO por temperatura (poco aire en frío produce más CO). */
    public static double factorCoTemperatura(double tempC) {
        if (tempC < 700.0) return 1.6;
        if (tempC < 1000.0) return 1.0;
        return 0.6;
    }

    /** Reduce el CO cuando hay aire forzado (fuelle o alto horno). */
    public static final double FACTOR_CO_AIRE_FORZADO = 0.35;

    /**
     * Emisión de combustión continua por segundo para un perfil, temperatura
     * real y si hay aire forzado.
     */
    public static Tasa paraCombustion(Perfil perfil, double tempC, boolean aireForzado) {
        if (perfil == null || perfil == Perfil.NINGUNO) return Tasa.VACIA;
        Tasa base = perfilBase(perfil);
        double ft = factorTemperatura(tempC);
        double fco = factorCoTemperatura(tempC) * (aireForzado ? FACTOR_CO_AIRE_FORZADO : 1.0);
        return new Tasa(
                redondear(base.co2, ft), redondear(base.ch4, ft), redondear(base.n2o, ft),
                redondear(base.so2, ft), redondear(base.hfc, ft), redondear(base.sf6, ft),
                redondear(base.steam, ft), redondear(base.co, ft * fco),
                redondear(base.dust, ft));
    }

    private static int redondear(int v, double f) {
        if (v <= 0) return 0;
        return Math.max(1, (int) Math.round(v * f));
    }

    /** Emisión de un tipo de proceso concreto (aplica su factor acotado). */
    public static Tasa paraTipo(TipoEmisor tipo, Perfil perfil, double tempC, boolean aireForzado) {
        Tasa t = paraCombustion(perfil, tempC, aireForzado);
        if (tipo == null || tipo.factor == 1.0f) return t;
        return t.escalar(tipo.factor);
    }

    /** Fogata (madera) o fogata de almas (azufre): fuente temprana pequeña. */
    public static Tasa paraFogata(boolean almas) {
        return paraCombustion(almas ? Perfil.ALMA : Perfil.MADERA, almas ? 700.0 : 600.0, false);
    }

    /** Gas de coquería de la pirolisis (CH4 + CO2 + algo de CO y polvo). */
    public static Tasa paraCoqueria(double tempC) {
        double ft = factorTemperatura(tempC);
        return new Tasa(redondear(4, ft), redondear(4, ft), 0, redondear(2, ft),
                0, 0, 0, redondear(2, ft), redondear(1, ft));
    }

    /** Perfil por id de combustible (acepta namespace o path). */
    public static Perfil perfilDeFuel(String id) {
        if (id == null || id.isEmpty()) return null;
        String p = id;
        int sep = p.indexOf(':');
        if (sep >= 0) p = p.substring(sep + 1);
        return switch (p) {
            case "coal", "coal_block" -> Perfil.CARBON_MINERAL;
            case "charcoal", "charcoal_block" -> Perfil.CARBON_VEGETAL;
            case "coke", "medium_coke_pile", "coal_coke", "coal_coke_block" -> Perfil.COQUE;
            case "creosote", "creosote_oil" -> Perfil.CREOSOTA;
            case "oak_planks", "spruce_planks", "birch_planks", "jungle_planks",
                    "acacia_planks", "dark_oak_planks", "mangrove_planks", "cherry_planks",
                    "bamboo_planks", "oak_log", "spruce_log", "birch_log", "jungle_log",
                    "acacia_log", "dark_oak_log", "mangrove_log", "cherry_log",
                    "stick", "bamboo", "dead_bush" -> Perfil.MADERA;
            default -> null;
        };
    }

    /** Perfil de respaldo por tier de FuelTiers (0..3). */
    public static Perfil perfilPorTier(int tier) {
        return switch (tier) {
            case 1 -> Perfil.CREOSOTA;
            case 2 -> Perfil.CARBON_VEGETAL;
            case 3 -> Perfil.CARBON_MINERAL;
            default -> Perfil.NINGUNO;
        };
    }

    /** Fila de la tabla de emisiones para documentación/comandos. */
    public static String describir(Tasa t) {
        StringBuilder sb = new StringBuilder();
        for (AtmosGas g : AtmosGas.values()) {
            int v = t.get(g);
            if (v > 0) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(g.name()).append(' ').append(v);
            }
        }
        return sb.length() == 0 ? "-" : sb.toString();
    }
}
