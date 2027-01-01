package com.angel.erosionflow.cobre;

/**
 * Catálogo puro de los minerales de cobre de la Edad del Cobre: cobre nativo
 * (metal natural, no requiere reductor) y malaquita (mena, requiere carbono).
 * Cada mineral existe en tres grados con su propia pieza de 72/144/216 mB.
 */
public final class MineralesCobre {
    private MineralesCobre() {}

    public enum Tipo {
        NATIVO("native_copper", true, false),
        MALAQUITA("malachite", false, true);

        private final String prefijo;
        private final boolean metalNativo;
        private final boolean requiereCarbono;

        Tipo(String prefijo, boolean metalNativo, boolean requiereCarbono) {
            this.prefijo = prefijo;
            this.metalNativo = metalNativo;
            this.requiereCarbono = requiereCarbono;
        }

        public String prefijo() {
            return prefijo;
        }

        public boolean metalNativo() {
            return metalNativo;
        }

        public boolean requiereCarbono() {
            return requiereCarbono;
        }

        public String id(Grado grado) {
            return "erosionflow:" + prefijo + "_" + grado.id();
        }
    }

    public record Mineral(Tipo tipo, Grado grado, String itemId) {
        public double mB() {
            return grado.mB();
        }
    }

    public static String id(Tipo tipo, Grado grado) {
        return tipo.id(grado);
    }

    /** Reconoce los seis ítems de mineral de cobre; {@code null} si no es uno de ellos. */
    public static Mineral parsear(String itemId) {
        if (itemId == null) return null;
        String p = itemId;
        int sep = p.indexOf(':');
        if (sep >= 0) p = p.substring(sep + 1);
        for (Tipo t : Tipo.values()) {
            String base = t.prefijo + "_";
            if (!p.startsWith(base)) continue;
            String sufijo = p.substring(base.length());
            for (Grado g : Grado.values()) {
                if (g.id().equals(sufijo)) return new Mineral(t, g, itemId);
            }
        }
        return null;
    }

    public static boolean esMineralDeCobre(String itemId) {
        return parsear(itemId) != null;
    }
}
