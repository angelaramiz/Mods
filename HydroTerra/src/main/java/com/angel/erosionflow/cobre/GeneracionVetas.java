package com.angel.erosionflow.cobre;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.Set;

/**
 * Generación pura y determinista de vetas finitas y agrupadas de todas las
 * menas (H18-F4 para el cobre; H1-F6 la amplía al resto de minerales). Cada
 * veta es un cuerpo continuo y denso (filón, lente o bolsada) de 8–15 celdas
 * de mena, con grado pobre/normal/rico, envuelto por su roca anfitriona y con
 * indicadores superficiales agrupados (manchas + fragmentos) sobre la veta.
 *
 * <p>Se calcula una sola vez por chunk nuevo con la semilla del mundo; no se
 * regenera al extraer. La lógica no toca Minecraft: recibe un
 * {@link PerfilTerreno} y un {@link ProveedorRocaAnfitriona}, de modo que un
 * generador de terreno futuro puede sustituirlos sin reescribir mineral, grado
 * ni roca.</p>
 */
public final class GeneracionVetas {
    private GeneracionVetas() {}

    /** Probabilidad de veta de cobre por chunk (se conserva de H18-F4). */
    public static final float PROBABILIDAD_COBRE = 0.40f;
    /** Probabilidad adicional de veta de otro mineral (agrupada por distrito). */
    public static final float PROBABILIDAD_OTRAS = 0.25f;
    /** Lado del distrito minero en chunks (4x4 = 64x64 bloques). */
    public static final int DISTRITO_CHUNKS = 4;

    /** Peso relativo de cada mineral no-cobre al elegir el distrito. */
    private static final int[] PESOS_OTRAS = {22, 22, 14, 10, 10, 7, 5, 10};

    public record Contexto(int chunkX, int chunkZ, long seed, int superficieY,
                           boolean garantizada, int minY, int focoX, int focoZ) {
        /** Constructor histórico de H18-F4: el foco es el centro del chunk. */
        public Contexto(int chunkX, int chunkZ, long seed, int superficieY,
                        boolean garantizada, int minY) {
            this(chunkX, chunkZ, seed, superficieY, garantizada, minY,
                    chunkX * 16 + 8, chunkZ * 16 + 8);
        }
    }

    public record Celda(int x, int y, int z, Grado grado) {}

    public record Mancha(int x, int y, int z) {}

    public record Veta(Rocas.Mineral mineral, String bloqueAnfitrion, List<Celda> menas,
                       List<Celda> anfitrion, List<Mancha> manchas, List<Celda> fragmentos,
                       int centroX, int centroY, int centroZ) {
        public String bloqueMena() {
            return mineral.bloqueMena();
        }
        public String bloqueMancha() {
            return mineral.bloqueMancha();
        }
        public String bloqueFragmento() {
            return mineral.bloqueFragmento();
        }
        /** Compatibilidad H18-F4: tipo de cobre, o null para otros minerales. */
        public MineralesCobre.Tipo tipo() {
            if (mineral == Rocas.Mineral.MALAQUITA) return MineralesCobre.Tipo.MALAQUITA;
            if (mineral == Rocas.Mineral.COBRE_NATIVO) return MineralesCobre.Tipo.NATIVO;
            return null;
        }
    }

    private record Pos(int x, int y, int z) {}

    private enum Forma { FILON, LENTE, BOLSADA }

    /** Solo los chunks nuevos reciben vetas; jamás se tocan chunks ya generados. */
    public static boolean debeGenerar(boolean esChunkNuevo) {
        return esChunkNuevo;
    }

    public static long semillaChunk(long seed, int cx, int cz) {
        return seed * 6364136223846793005L + cx * 341873128712L + cz * 132897987541L + 0x5EEDC0DEL;
    }

    /** Genera como máximo una veta de cobre por chunk (40 %, o siempre en el chunk de aparición). */
    public static List<Veta> generarCobre(Contexto ctx) {
        if (ctx == null) return List.of();
        return generarCobre(ctx, PerfilTerreno.plano(ctx.superficieY()),
                ProveedorRocaAnfitriona.porDefecto());
    }

    public static List<Veta> generarCobre(Contexto ctx, PerfilTerreno perfil,
                                          ProveedorRocaAnfitriona rocas) {
        if (ctx == null) return List.of();
        Random r = new Random(semillaChunk(ctx.seed(), ctx.chunkX(), ctx.chunkZ()));
        float roll = r.nextFloat();
        boolean hay = ctx.garantizada() || roll < PROBABILIDAD_COBRE;
        if (!hay) return List.of();
        Rocas.Mineral mineral = r.nextBoolean() ? Rocas.Mineral.MALAQUITA : Rocas.Mineral.COBRE_NATIVO;
        return List.of(crearVeta(ctx, mineral, perfil, rocas, r));
    }

    /**
     * Genera la veta del mineral indicado (sin cobre) si este chunk cae dentro
     * de su distrito minero; como máximo una veta por chunk entre todos los
     * proveedores (el cobre ocupa el primer tramo del sorteo compartido).
     */
    public static List<Veta> generar(Rocas.Mineral mineral, Contexto ctx) {
        if (mineral == null || ctx == null) return List.of();
        return generar(mineral, ctx, PerfilTerreno.plano(ctx.superficieY()),
                ProveedorRocaAnfitriona.porDefecto());
    }

    public static List<Veta> generar(Rocas.Mineral mineral, Contexto ctx, PerfilTerreno perfil,
                                     ProveedorRocaAnfitriona rocas) {
        if (mineral == null || ctx == null) return List.of();
        if (mineral == Rocas.Mineral.MALAQUITA || mineral == Rocas.Mineral.COBRE_NATIVO) {
            return generarCobre(ctx, perfil, rocas);
        }
        if (ctx.garantizada()) return List.of(); // el chunk de aparición garantiza cobre
        Random r = new Random(semillaChunk(ctx.seed(), ctx.chunkX(), ctx.chunkZ()));
        float roll = r.nextFloat();
        if (roll < PROBABILIDAD_COBRE || roll >= PROBABILIDAD_COBRE + PROBABILIDAD_OTRAS) {
            return List.of();
        }
        if (mineralDelDistrito(ctx.seed(), ctx.chunkX(), ctx.chunkZ()) != mineral) {
            return List.of();
        }
        return List.of(crearVeta(ctx, mineral, perfil, rocas, r));
    }

    /** Mineral primario no-cobre de un distrito 4x4 de chunks (determinista). */
    public static Rocas.Mineral mineralDelDistrito(long seed, int cx, int cz) {
        int rx = Math.floorDiv(cx, DISTRITO_CHUNKS);
        int rz = Math.floorDiv(cz, DISTRITO_CHUNKS);
        long semilla = seed * 0x9E3779B97F4A7C15L
                + rx * 0xD1B54A32D192ED03L + rz * 0x94D049BB133111EBL + 0xD157;
        Random rr = new Random(semilla);
        int total = 0;
        for (int p : PESOS_OTRAS) total += p;
        int t = rr.nextInt(total);
        Rocas.Mineral[] todas = Rocas.Mineral.values();
        int idx = 0;
        for (Rocas.Mineral m : todas) {
            if (m == Rocas.Mineral.MALAQUITA || m == Rocas.Mineral.COBRE_NATIVO) continue;
            t -= PESOS_OTRAS[idx++];
            if (t < 0) return m;
        }
        return Rocas.Mineral.CASITERITA;
    }

    private static Veta crearVeta(Contexto ctx, Rocas.Mineral mineral, PerfilTerreno perfil,
                                  ProveedorRocaAnfitriona rocas, Random r) {
        int baseX = ctx.chunkX() * 16;
        int baseZ = ctx.chunkZ() * 16;
        int cx, cz;
        if (ctx.garantizada()) {
            // Cerca del foco real (punto de aparición) dentro del chunk.
            cx = baseX + Math.max(4, Math.min(11, ctx.focoX() - baseX));
            cz = baseZ + Math.max(4, Math.min(11, ctx.focoZ() - baseZ));
        } else {
            cx = baseX + 4 + r.nextInt(8);
            cz = baseZ + 4 + r.nextInt(8);
        }
        int superficie = perfil.superficieY(cx, cz);
        int minY = ctx.minY() + 1;
        int prof = 3 + r.nextInt(2);
        int cy = Math.max(minY + 1, Math.min(superficie - 2, superficie - prof));

        Forma forma = switch (r.nextInt(3)) {
            case 0 -> Forma.FILON;
            case 1 -> Forma.LENTE;
            default -> Forma.BOLSADA;
        };
        int objetivo = 8 + r.nextInt(8); // 8..15 celdas: finita y compacta
        Set<Pos> cuerpo = construirCuerpo(cx, cy, cz, objetivo, forma, r,
                baseX, baseZ, minY, superficie - 1);
        if (cuerpo.isEmpty()) cuerpo.add(new Pos(cx, cy, cz));

        // Grados por distancia al núcleo: rico dentro, normal intermedio, pobre fuera.
        List<Pos> ordenadas = new ArrayList<>(cuerpo);
        ordenadas.sort(Comparator.comparingDouble((Pos p) -> metrica(p, cx, cy, cz))
                .thenComparingInt(Pos::y).thenComparingInt(Pos::x).thenComparingInt(Pos::z));
        int n = ordenadas.size();
        int nRico = Math.max(1, Math.round(n * 0.28f));
        int nNormal = Math.max(1, Math.round(n * 0.42f));
        if (nRico + nNormal > n) nNormal = Math.max(1, n - nRico);
        List<Celda> menas = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Pos p = ordenadas.get(i);
            Grado g = i < nRico ? Grado.RICO : (i < nRico + nNormal ? Grado.NORMAL : Grado.POBRE);
            menas.add(new Celda(p.x(), p.y(), p.z(), g));
        }
        menas.sort(Comparator.comparingInt(Celda::y).thenComparingInt(Celda::x).thenComparingInt(Celda::z));

        // Envoltura de roca anfitriona (una corona de 3x3x3 alrededor de la mena).
        Set<Pos> setMenas = new HashSet<>();
        for (Celda m : menas) setMenas.add(new Pos(m.x(), m.y(), m.z()));
        Set<Pos> anfitrion = new LinkedHashSet<>();
        for (Celda m : menas) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        int hx = m.x() + dx, hy = m.y() + dy, hz = m.z() + dz;
                        if (hx < baseX || hx > baseX + 15 || hz < baseZ || hz > baseZ + 15) continue;
                        if (hy >= superficie || hy < ctx.minY() + 1) continue;
                        Pos hp = new Pos(hx, hy, hz);
                        if (setMenas.contains(hp)) continue;
                        anfitrion.add(hp);
                    }
                }
            }
        }
        List<Celda> rocasLista = new ArrayList<>();
        for (Pos p : anfitrion) rocasLista.add(new Celda(p.x(), p.y(), p.z(), null));
        rocasLista.sort(Comparator.comparingInt(Celda::y).thenComparingInt(Celda::x).thenComparingInt(Celda::z));

        // Indicadores superficiales agrupados: 4-7 manchas + 2-4 fragmentos.
        int nManchas = 4 + r.nextInt(4);
        int nFragmentos = 2 + r.nextInt(3);
        List<Pos> offsets = offsetsCluster(r);
        List<Mancha> manchas = new ArrayList<>();
        List<Celda> fragmentos = new ArrayList<>();
        Set<Long> usados = new HashSet<>();
        for (Pos off : offsets) {
            int mx = cx + off.x(), mz = cz + off.z();
            if (mx < baseX + 1 || mx > baseX + 14 || mz < baseZ + 1 || mz > baseZ + 14) continue;
            if (Math.abs(mx - cx) > 3 || Math.abs(mz - cz) > 3) continue;
            if (manchas.size() >= nManchas) break;
            long clave = (long) mx * 31L + mz;
            if (!usados.add(clave)) continue;
            manchas.add(new Mancha(mx, perfil.superficieY(mx, mz), mz));
        }
        // Relleno garantizado con vecinos para llegar a 4 manchas si el azar no bastó.
        if (manchas.size() < 4) {
            int[][] base = {{0, 0}, {1, 0}, {0, 1}, {1, 1}, {-1, 0}, {0, -1}, {-1, -1}, {1, -1}};
            for (int[] off : base) {
                if (manchas.size() >= 4) break;
                int mx = cx + off[0], mz = cz + off[1];
                if (mx < baseX + 1 || mx > baseX + 14 || mz < baseZ + 1 || mz > baseZ + 14) continue;
                long clave = (long) mx * 31L + mz;
                if (!usados.add(clave)) continue;
                manchas.add(new Mancha(mx, perfil.superficieY(mx, mz), mz));
            }
        }
        for (Pos off : offsets) {
            if (fragmentos.size() >= nFragmentos) break;
            int fx = cx + off.x(), fz = cz + off.z();
            if (fx < baseX + 1 || fx > baseX + 14 || fz < baseZ + 1 || fz > baseZ + 14) continue;
            if (Math.abs(fx - cx) > 4 || Math.abs(fz - cz) > 4) continue;
            long clave = (long) fx * 31L + fz;
            if (!usados.add(clave)) continue;
            fragmentos.add(new Celda(fx, perfil.superficieY(fx, fz), fz, null));
        }
        if (fragmentos.isEmpty()) {
            int fx = Math.max(baseX + 1, Math.min(baseX + 14, cx + 1));
            fragmentos.add(new Celda(fx, perfil.superficieY(fx, cz), cz, null));
        }
        manchas.sort(Comparator.comparingInt(Mancha::z).thenComparingInt(Mancha::x));
        fragmentos.sort(Comparator.comparingInt(Celda::z).thenComparingInt(Celda::x));

        String host = rocas == null ? Rocas.anfitrion(mineral).orElse("minecraft:stone")
                : rocas.rocaPara(mineral, ctx);
        if (host == null || host.isBlank()) {
            host = Rocas.anfitrion(mineral).orElse("minecraft:stone");
        }
        return new Veta(mineral, host, List.copyOf(menas), List.copyOf(rocasLista),
                List.copyOf(manchas), List.copyOf(fragmentos), cx, cy, cz);
    }

    private static double metrica(Pos p, int cx, int cy, int cz) {
        double dx = p.x() - cx;
        double dy = (p.y() - cy) * 1.25;
        double dz = p.z() - cz;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /**
     * Crecimiento conectado desde el centro hasta el tamaño objetivo. La
     * prioridad de cada vecino depende de la forma (filón alargado, lente
     * achatada o bolsada compacta), así que el cuerpo siempre es continuo,
     * denso y reconocible.
     */
    private static Set<Pos> construirCuerpo(int cx, int cy, int cz, int objetivo, Forma forma,
                                            Random r, int baseX, int baseZ, int minY, int maxY) {
        int dirX = 0, dirZ = 0;
        if (forma == Forma.FILON) {
            double ang = r.nextDouble() * Math.PI * 2.0;
            dirX = (int) Math.round(Math.cos(ang));
            dirZ = (int) Math.round(Math.sin(ang));
            if (dirX == 0 && dirZ == 0) dirX = 1;
        }
        Set<Pos> cuerpo = new LinkedHashSet<>();
        Set<Pos> enFrontera = new HashSet<>();
        PriorityQueue<Object[]> cola = new PriorityQueue<>(Comparator
                .comparingDouble((Object[] a) -> (Double) a[0])
                .thenComparingInt(a -> ((Pos) a[1]).y())
                .thenComparingInt(a -> ((Pos) a[1]).x())
                .thenComparingInt(a -> ((Pos) a[1]).z()));
        Pos inicio = new Pos(cx, cy, cz);
        cuerpo.add(inicio);
        encolarVecinos(cola, enFrontera, inicio, cx, cy, cz, forma, dirX, dirZ, r,
                baseX, baseZ, minY, maxY);
        while (cuerpo.size() < objetivo && !cola.isEmpty()) {
            Object[] top = cola.poll();
            Pos p = (Pos) top[1];
            if (cuerpo.contains(p)) continue;
            cuerpo.add(p);
            encolarVecinos(cola, enFrontera, p, cx, cy, cz, forma, dirX, dirZ, r,
                    baseX, baseZ, minY, maxY);
        }
        return cuerpo;
    }

    private static void encolarVecinos(PriorityQueue<Object[]> cola, Set<Pos> enFrontera,
                                       Pos desde, int cx, int cy, int cz, Forma forma,
                                       int dirX, int dirZ, Random r,
                                       int baseX, int baseZ, int minY, int maxY) {
        int[][] dirs = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (int[] d : dirs) {
            int x = desde.x() + d[0], y = desde.y() + d[1], z = desde.z() + d[2];
            if (x < baseX + 2 || x > baseX + 13 || z < baseZ + 2 || z > baseZ + 13) continue;
            if (y < minY || y > maxY) continue;
            Pos np = new Pos(x, y, z);
            if (!enFrontera.add(np)) continue;
            double dx = x - cx, dy = y - cy, dz = z - cz;
            double score;
            switch (forma) {
                case FILON -> {
                    double along = dx * dirX + dz * dirZ;
                    double perp = Math.abs(dx * dirZ - dz * dirX);
                    score = perp * 3.2 + Math.abs(dy) * 1.8 + Math.abs(along) * 0.20;
                }
                case LENTE -> score = (Math.abs(dx) + Math.abs(dz)) * 0.9 + Math.abs(dy) * 2.8;
                default -> score = Math.sqrt(dx * dx + dy * dy * 1.6 + dz * dz);
            }
            score += r.nextDouble() * 0.35;
            cola.add(new Object[]{score, np});
        }
    }

    /** Desplazamientos agrupados alrededor del centro (barajados de forma determinista). */
    private static List<Pos> offsetsCluster(Random r) {
        List<Pos> out = new ArrayList<>();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (dx * dx + dz * dz > 10) continue;
                out.add(new Pos(dx, 0, dz));
            }
        }
        // Mezcla Fisher-Yates determinista.
        for (int i = out.size() - 1; i > 0; i--) {
            int j = r.nextInt(i + 1);
            Pos tmp = out.get(i);
            out.set(i, out.get(j));
            out.set(j, tmp);
        }
        return out;
    }

    /** Mapeo puro de grado a ítem obtenido al minar una mena (1 pieza del mismo grado). */
    public static String botin(MineralesCobre.Tipo tipo, Grado grado) {
        return MineralesCobre.id(tipo, grado == null ? Grado.NORMAL : grado);
    }

    /** Mapeo puro de mineral y grado al ítem graduado que suelta la mena. */
    public static String botin(Rocas.Mineral mineral, Grado grado) {
        return mineral.itemPieza(grado == null ? Grado.NORMAL : grado);
    }
}
