package com.angel.erosionflow.cobre;

/**
 * Atributos comparables de las herramientas de la Edad del Cobre y del Bronce
 * (H18-F2). El cobre es más blando que el bronce: todas sus herramientas
 * tienen menos durabilidad, menor velocidad de minado y menor daño que sus
 * equivalentes de bronce. Las de bronce se registran solo para creativo
 * (sin receta) y su producción pertenece a H8.
 */
public final class AtributosHerramientas {
    private AtributosHerramientas() {}

    public enum Tipo {
        PICO("pickaxe"), HACHA("axe"), PALA("shovel"), AZADA("hoe"), MARTILLO("hammer");
        private final String sufijo;
        Tipo(String sufijo) { this.sufijo = sufijo; }
        public String sufijo() { return sufijo; }
    }

    public enum Metal {
        COBRE("copper", 1), BRONCE("bronze", 2);
        private final String id;
        private final int nivel;
        Metal(String id, int nivel) { this.id = id; this.nivel = nivel; }
        public String id() { return id; }
        public int nivel() { return nivel; }
    }

    public record Atributos(int durabilidad, float velocidad, float danio, float velocidadAtaque,
                            int nivel, int encantamiento) {}

    // Matriz explícita: el cobre queda por debajo del bronce en cada magnitud.
    private static final Atributos[] COBRE = {
            new Atributos(110, 3.0f, 1.0f, -2.8f, 1, 5),   // pico: lento para pozos y zanjas
            new Atributos(110, 3.6f, 4.0f, -3.1f, 1, 5),   // hacha
            new Atributos(110, 3.5f, 1.5f, -3.0f, 1, 5),   // pala
            new Atributos(110, 2.8f, 1.0f, -3.0f, 1, 5),   // azada
            new Atributos(90, 2.0f, 2.0f, -3.2f, 1, 5)     // martillo
    };
    private static final Atributos[] BRONCE = {
            new Atributos(180, 5.5f, 2.0f, -2.8f, 2, 9),
            new Atributos(180, 6.0f, 5.5f, -3.1f, 2, 9),
            new Atributos(180, 5.5f, 2.5f, -3.0f, 2, 9),
            new Atributos(180, 4.2f, 2.0f, -3.0f, 2, 9),
            new Atributos(150, 3.0f, 3.0f, -3.2f, 2, 9)
    };

    public static Atributos de(Metal metal, Tipo tipo) {
        if (metal == null || tipo == null) throw new IllegalArgumentException("metal/tipo nulos");
        return (metal == Metal.COBRE ? COBRE : BRONCE)[tipo.ordinal()];
    }

    public static Atributos cobre(Tipo tipo) { return de(Metal.COBRE, tipo); }
    public static Atributos bronce(Tipo tipo) { return de(Metal.BRONCE, tipo); }

    /** El cobre es estrictamente más blando que el bronce en todos los tipos. */
    public static boolean cobreMasBlandoQueBronce(Tipo tipo) {
        Atributos c = cobre(tipo), b = bronce(tipo);
        return c.durabilidad() < b.durabilidad()
                && c.velocidad() < b.velocidad()
                && c.danio() < b.danio()
                && c.nivel() <= b.nivel();
    }
}
