package com.angel.erosionflow.cobre;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.Set;

/**
 * Generación pura y determinista de vetas finitas y agrupadas de todas las
 * menas (H18-F4 para el cobre; H1-F6 la amplía al resto de minerales y la
 * ronda 1 de corrección sube la densidad jugable y coloca varias vetas por
 * chunk en capas de profundidad). Cada veta es un cuerpo continuo y denso
 * (filón, lente o bolsada) de 8–15 celdas de mena, con grado
 * pobre/normal/rico, envuelto por su roca anfitriona; las vetas superficiales
 * llevan indicadores agrupados (manchas + fragmentos) sobre la veta.
 *
 * <p>Se calcula una sola vez por chunk nuevo con la semilla del mundo; no se
 * regenera al extraer. La lógica no toca Minecraft: recibe un
 * {@link PerfilTerreno} y un {@link ProveedorRocaAnfitriona}, de modo que un
 * generador de terreno futuro puede sustituirlos sin reescribir mineral, grado
 * ni roca.</p>
 */
public final class GeneracionVetas {
    private GeneracionVetas() {}

    /** Probabilidad histórica de H18-F4 (se conserva como referencia documental). */
    public static final float PROBABILIDAD_COBRE = 0.40f;
    /** Vetas base de cobre por chunk (malaquita/cobre nativo). */
    public static final int VETAS_COBRE_BASE = 2;
    /** Veta extra de cobre por chunk (probabilidad). */
    public static final float PROBABILIDAD_COBRE_EXTRA = 0.40f;
    /** Vetas base de hematita (hierro) por chunk. */
    public static final int VETAS_HIERRO_BASE = 1;
    /** Veta extra de hematita por chunk (probabilidad). */
    public static final float PROBABILIDAD_HIERRO_EXTRA = 0.50f;
    /** Probabilidad de una veta del mineral primario del distrito 4x4. */
    public static final float PROBABILIDAD_OTRAS = 0.50f;
    /** Lado del distrito minero en chunks (4x4 = 64x64 bloques). */
    public static final int DISTRITO_CHUNKS = 4;
    /** Máximo de vetas por chunk entre todos los proveedores. */
    public static final int MAX_VETAS_POR_CHUNK = 6;
    /** Profundidad máxima (bloques bajo la superficie) para llevar indicadores. */
    public static final int PROFUNDIDAD_MAX_INDICADORES = 8;

    /** Peso relativo de cada mineral no-cobre al elegir el distrito. */
    private static final int[] PESOS_OTRAS = {22, 14, 22, 10, 10, 7, 5, 10};

    public record Contexto(int chunkX, int chunkZ, long seed, int superficieY,
                           boolean garantizada, int minY, int focoX, int focoZ, int focoY) {
        /** Constructor histórico de H18-F4: foco en el centro del chunk. */
        public Contexto(int chunkX, int chunkZ, long seed, int superficieY,
                        boolean garantizada, int minY) {
            this(chunkX, chunkZ, seed, superficieY, garantizada, minY,
                    chunkX * 16 + 8, chunkZ * 16 + 8, superficieY + 1);
        }
        /** Constructor H1-F6 con foco X/Z; la Y del foco es la superficie + 1. */
        public Contexto(int chunkX, int chunkZ, long seed, int superficieY,
                        boolean garantizada, int minY, int focoX, int focoZ) {
            this(chunkX, chunkZ, seed, superficieY, garantizada, minY,
                    focoX, focoZ, superficieY + 1);
        }
    }

    public record Celda(int x, int y, int z, Grado grado) {}

    public record Mancha(int x, int y, int z) {}

    public record Veta(Rocas.Mineral mineral, String bloqueAnfitrion, List<Celda> menas,
                       List<Celda> anfitrion, List<Mancha> manchas, List<Celda> fragmentos,
                       int centroX, int centroY, int centroZ, int profundidad) {
        public Veta(Rocas.Mineral mineral, String bloqueAnfitrion, List<Celda> menas,
                    List<Celda> anfitrion, List<Mancha> manchas, List<Celda> fragmentos,
                    int centroX, int centroY, int centroZ) {
            this(mineral, bloqueAnfitrion, menas, anfitrion, manchas, fragmentos,
                    centroX, centroY, centroZ, 0);
        }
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
        /** Solo las vetas superficiales llevan indicadores en superficie. */
        public boolean llevaIndicadores() {
            return !manchas.isEmpty() || !fragmentos.isEmpty();
        }
    }

    private record Pos(int x, int y, int z) {}

    private enum Forma { FILON, LENTE, BOLSADA }

    private record Solicitud(Rocas.Mineral mineral, int profundidad, boolean indicadores) {}

    private record CachePlan(Contexto ctx, List<Veta> vetas) {}

    private static final ThreadLocal<CachePlan> CACHE = new ThreadLocal<>();

    /** Solo los chunks nuevos reciben vetas; jamás se tocan chunks ya generados. */
    public static boolean debeGenerar(boolean esChunkNuevo) {
        return esChunkNuevo;
    }

    public static long semillaChunk(long seed, int cx, int cz) {
        return seed * 6364136223846793005L + cx * 341873128712L + cz * 132897987541L + 0x5EEDC0DEL;
    }

    /** Todas las vetas del chunk (plan completo, determinista). */
    public static List<Veta> generarTodas(Contexto ctx) {
        return plan(ctx, null, null);
    }

    public static List<Veta> generarTodas(Contexto ctx, PerfilTerreno perfil,
                                          ProveedorRocaAnfitriona rocas) {
        if (ctx == null) return List.of();
        if (perfil == null && rocas == null) return plan(ctx, null, null);
        return ejecutarPlan(ctx, perfil, rocas);
    }

    /** Genera las vetas de cobre del chunk (2–3 por chunk; 1 garantizada en el spawn). */
    public static List<Veta> generarCobre(Contexto ctx) {
        if (ctx == null) return List.of();
        return filtrar(plan(ctx, null, null), true);
    }

    public static List<Veta> generarCobre(Contexto ctx, PerfilTerreno perfil,
                                          ProveedorRocaAnfitriona rocas) {
        if (ctx == null) return List.of();
        return filtrar(ejecutarPlan(ctx, perfil, rocas), true);
    }

    /**
     * Genera las vetas del mineral indicado dentro del plan completo del chunk
     * (el cobre usa el tramo de cobre; el resto, la capa común de hematita o el
     * mineral primario de su distrito 4x4).
     */
    public static List<Veta> generar(Rocas.Mineral mineral, Contexto ctx) {
        if (mineral == null || ctx == null) return List.of();
        List<Veta> todas = plan(ctx, null, null);
        if (mineral == Rocas.Mineral.MALAQUITA || mineral == Rocas.Mineral.COBRE_NATIVO) {
            return filtrar(todas, true);
        }
        return filtrar(todas, false, mineral);
    }

    public static List<Veta> generar(Rocas.Mineral mineral, Contexto ctx, PerfilTerreno perfil,
                                     ProveedorRocaAnfitriona rocas) {
        if (mineral == null || ctx == null) return List.of();
        List<Veta> todas = ejecutarPlan(ctx, perfil, rocas);
        if (mineral == Rocas.Mineral.MALAQUITA || mineral == Rocas.Mineral.COBRE_NATIVO) {
            return filtrar(todas, true);
        }
        return filtrar(todas, false, mineral);
    }

    private static List<Veta> filtrar(List<Veta> todas, boolean cobre) {
        List<Veta> out = new ArrayList<>();
        for (Veta v : todas) {
            boolean esCobre = v.mineral() == Rocas.Mineral.MALAQUITA
                    || v.mineral() == Rocas.Mineral.COBRE_NATIVO;
            if (cobre && esCobre) out.add(v);
        }
        return List.copyOf(out);
    }

    private static List<Veta> filtrar(List<Veta> todas, boolean cobre, Rocas.Mineral mineral) {
        List<Veta> out = new ArrayList<>();
        for (Veta v : todas) if (v.mineral() == mineral) out.add(v);
        return List.copyOf(out);
    }

    private static List<Veta> plan(Contexto ctx, PerfilTerreno perfil, ProveedorRocaAnfitriona rocas) {
        if (ctx == null) return List.of();
        if (perfil != null || rocas != null) return ejecutarPlan(ctx, perfil, rocas);
        CachePlan c = CACHE.get();
        if (c != null && c.ctx.equals(ctx)) return c.vetas;
        List<Veta> vs = ejecutarPlan(ctx, null, null);
        CACHE.set(new CachePlan(ctx, vs));
        return vs;
    }

    /**
     * Genera una veta de cobre enfocada al punto de aparición (para el respaldo
     * de garantía del spawn). Usa la semilla del chunk y el foco real del
     * contexto; la veta queda completa y cerca del foco en 3D.
     */
    public static Veta vetaCobreEnfocada(Contexto ctx) {
        if (ctx == null) return null;
        PerfilTerreno perfil = PerfilTerreno.plano(ctx.superficieY());
        ProveedorRocaAnfitriona rocas = ProveedorRocaAnfitriona.porDefecto();
        Random r = new Random(semillaChunk(ctx.seed(), ctx.chunkX(), ctx.chunkZ())
                ^ 0x9E3779B97F4A7C15L ^ ((long) ctx.focoX() * 31L) ^ ctx.focoZ());
        Rocas.Mineral mineral = r.nextBoolean() ? Rocas.Mineral.MALAQUITA : Rocas.Mineral.COBRE_NATIVO;
        Set<Long> ocupado = new HashSet<>();
        Set<Long> supUsada = new HashSet<>();
        int baseX = ctx.chunkX() * 16, baseZ = ctx.chunkZ() * 16;
        int cx = Math.max(baseX + 2, Math.min(baseX + 13, ctx.focoX()));
        int cz = Math.max(baseZ + 2, Math.min(baseZ + 13, ctx.focoZ()));
        int minTarget = ctx.minY() + 2;
        int maxTarget = Math.max(minTarget, ctx.superficieY() - 2);
        int cy = Math.max(minTarget, Math.min(maxTarget, ctx.focoY()));
        boolean indicadores = ctx.superficieY() - cy <= PROFUNDIDAD_MAX_INDICADORES;
        for (int intento = 0; intento < 8; intento++) {
            Veta v = construirVeta(ctx, mineral, perfil, rocas, r, ocupado, supUsada,
                    cx, cy, cz, indicadores);
            if (v != null) return v;
        }
        return null;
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
        int idx = 0;
        for (Rocas.Mineral m : Rocas.Mineral.values()) {
            if (m == Rocas.Mineral.MALAQUITA || m == Rocas.Mineral.COBRE_NATIVO) continue;
            int w = idx < PESOS_OTRAS.length ? PESOS_OTRAS[idx] : 0;
            idx++;
            t -= w;
            if (t < 0) return m;
        }
        return Rocas.Mineral.CASITERITA;
    }

    private static List<Veta> ejecutarPlan(Contexto ctx, PerfilTerreno perfilIn,
                                           ProveedorRocaAnfitriona rocasIn) {
        PerfilTerreno perfil = perfilIn != null ? perfilIn : PerfilTerreno.plano(ctx.superficieY());
        ProveedorRocaAnfitriona rocas = rocasIn != null ? rocasIn : ProveedorRocaAnfitriona.porDefecto();
        Random r = new Random(semillaChunk(ctx.seed(), ctx.chunkX(), ctx.chunkZ()));
        List<Veta> out = new ArrayList<>();
        Set<Long> ocupado = new HashSet<>();
        Set<Long> supUsada = new HashSet<>();
        int baseX = ctx.chunkX() * 16, baseZ = ctx.chunkZ() * 16;

        if (ctx.garantizada()) {
            // El chunk del spawn garantiza exactamente una veta de cobre enfocada
            // al punto de aparición real (X, Z e Y); el resto de minerales espera.
            Rocas.Mineral mineral = r.nextBoolean() ? Rocas.Mineral.MALAQUITA : Rocas.Mineral.COBRE_NATIVO;
            int cx = Math.max(baseX + 2, Math.min(baseX + 13, ctx.focoX()));
            int cz = Math.max(baseZ + 2, Math.min(baseZ + 13, ctx.focoZ()));
            int perfilSup = Math.max(ctx.superficieY(), perfil.superficieY(cx, cz));
            int minTarget = ctx.minY() + 2;
            int maxTarget = Math.max(minTarget, perfilSup - 2);
            int focoY = ctx.focoY();
            if (focoY == ctx.superficieY() + 1) focoY = perfilSup + 1;
            int cyObjetivo = Math.max(minTarget, Math.min(maxTarget, focoY));
            for (int intento = 0; intento < 10; intento++) {
                int cy = cyObjetivo;
                if (intento >= 4) cy = Math.max(minTarget, cyObjetivo - (intento - 3));
                boolean indicadores = perfilSup - cy <= PROFUNDIDAD_MAX_INDICADORES;
                Veta v = construirVeta(ctx, mineral, perfil, rocas, r, ocupado, supUsada,
                        cx, cy, cz, indicadores);
                if (v != null) {
                    out.add(v);
                    break;
                }
            }
            return List.copyOf(out);
        }

        // Sorteos fijos (deterministas) antes de construir los cuerpos.
        int extraCobre = r.nextFloat() < PROBABILIDAD_COBRE_EXTRA ? 1 : 0;
        int extraHierro = r.nextFloat() < PROBABILIDAD_HIERRO_EXTRA ? 1 : 0;
        boolean hayDistrito = r.nextFloat() < PROBABILIDAD_OTRAS;
        Rocas.Mineral mineralDistrito = hayDistrito
                ? mineralDelDistrito(ctx.seed(), ctx.chunkX(), ctx.chunkZ()) : null;

        List<Solicitud> solicitudes = new ArrayList<>();
        // 1) Una veta de cobre y una de hematita siempre cerca de la superficie
        //    (llevan indicadores); el mineral del distrito también es superficial.
        solicitudes.add(new Solicitud(r.nextBoolean() ? Rocas.Mineral.MALAQUITA
                : Rocas.Mineral.COBRE_NATIVO, 2, true));
        solicitudes.add(new Solicitud(Rocas.Mineral.HEMATITA, 4, true));
        if (hayDistrito) solicitudes.add(new Solicitud(mineralDistrito, 6, true));
        // 2) Segunda veta de cobre (profunda), extras de cobre/hierro profundas.
        solicitudes.add(new Solicitud(r.nextBoolean() ? Rocas.Mineral.MALAQUITA
                : Rocas.Mineral.COBRE_NATIVO, 13, false));
        if (extraCobre > 0) {
            solicitudes.add(new Solicitud(r.nextBoolean() ? Rocas.Mineral.MALAQUITA
                    : Rocas.Mineral.COBRE_NATIVO, 20, false));
        }
        if (extraHierro > 0) solicitudes.add(new Solicitud(Rocas.Mineral.HEMATITA, 28, false));

        for (Solicitud s : solicitudes) {
            if (out.size() >= MAX_VETAS_POR_CHUNK) break;
            Veta v = intentarCrear(ctx, s.mineral(), s.profundidad(), s.indicadores(),
                    perfil, rocas, r, ocupado, supUsada, baseX, baseZ);
            if (v != null) out.add(v);
        }
        return List.copyOf(out);
    }

    private static Veta intentarCrear(Contexto ctx, Rocas.Mineral mineral, int profundidad,
                                      boolean indicadores, PerfilTerreno perfil,
                                      ProveedorRocaAnfitriona rocas, Random r,
                                      Set<Long> ocupado, Set<Long> supUsada,
                                      int baseX, int baseZ) {
        int[] profundidades = indicadores
                ? new int[]{profundidad, 2, 4, 6}
                : new int[]{profundidad, 13, 20, 28};
        for (int intento = 0; intento < 12; intento++) {
            int prof = profundidades[intento % profundidades.length];
            if (prof < 1) prof = 1;
            int cx = baseX + 4 + r.nextInt(8);
            int cz = baseZ + 4 + r.nextInt(8);
            int minY = ctx.minY();
            int cy = Math.max(minY + 1, Math.min(ctx.superficieY() - 2, ctx.superficieY() - prof));
            Veta v = construirVeta(ctx, mineral, perfil, rocas, r, ocupado, supUsada,
                    cx, cy, cz, indicadores);
            if (v != null) return v;
        }
        return null;
    }

    private static Veta construirVeta(Contexto ctx, Rocas.Mineral mineral, PerfilTerreno perfil,
                                      ProveedorRocaAnfitriona rocas, Random r,
                                      Set<Long> ocupado, Set<Long> supUsada,
                                      int cx, int cy, int cz, boolean indicadores) {
        int baseX = ctx.chunkX() * 16;
        int baseZ = ctx.chunkZ() * 16;
        int minY = ctx.minY();
        int superficie = Math.max(ctx.superficieY(), perfil.superficieY(cx, cz));
        int maxY = Math.max(minY + 1, superficie - 1);
        int cyFit = Math.max(minY + 1, Math.min(maxY - 1, cy));

        Forma forma = switch (r.nextInt(3)) {
            case 0 -> Forma.FILON;
            case 1 -> Forma.LENTE;
            default -> Forma.BOLSADA;
        };
        int objetivo = 8 + r.nextInt(8); // 8..15 celdas: finita y compacta
        Set<Pos> cuerpo = construirCuerpo(cx, cyFit, cz, objetivo, forma, r,
                baseX, baseZ, minY, maxY);
        if (cuerpo.size() < 8) return null;

        // Grados por distancia al núcleo: rico dentro, normal intermedio, pobre fuera.
        List<Pos> ordenadas = new ArrayList<>(cuerpo);
        ordenadas.sort(Comparator.comparingDouble((Pos p) -> metrica(p, cx, cyFit, cz))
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

        List<Celda> rocasLista = envoltura(menas, baseX, baseZ, minY, superficie);
        // No pisar otra veta del chunk (cuerpo ni corona de roca anfitriona).
        for (Celda m : menas) if (ocupado.contains(clave(m.x(), m.y(), m.z()))) return null;
        for (Celda h : rocasLista) if (ocupado.contains(clave(h.x(), h.y(), h.z()))) return null;
        for (Celda m : menas) ocupado.add(clave(m.x(), m.y(), m.z()));
        for (Celda h : rocasLista) ocupado.add(clave(h.x(), h.y(), h.z()));

        List<Mancha> manchas = new ArrayList<>();
        List<Celda> fragmentos = new ArrayList<>();
        if (indicadores) {
            elegirIndicadores(cx, cz, baseX, baseZ, perfil, r, supUsada, manchas, fragmentos);
        }
        manchas.sort(Comparator.comparingInt(Mancha::z).thenComparingInt(Mancha::x));
        fragmentos.sort(Comparator.comparingInt(Celda::z).thenComparingInt(Celda::x));

        String host = rocas.rocaPara(mineral, ctx);
        if (host == null || host.isBlank()) host = Rocas.anfitrion(mineral).orElse("minecraft:stone");
        int profReal = Math.max(0, superficie - cyFit);
        return new Veta(mineral, host, List.copyOf(menas), List.copyOf(rocasLista),
                List.copyOf(manchas), List.copyOf(fragmentos), cx, cyFit, cz, profReal);
    }

    /** Corona de roca anfitriona (vecinos 26 de cada celda) dentro del chunk y bajo la superficie. */
    static List<Celda> envoltura(List<Celda> menas, int baseX, int baseZ, int minY, int superficie) {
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
                        if (hy >= superficie || hy < minY + 1) continue;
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
        return rocasLista;
    }

    private static void elegirIndicadores(int cx, int cz, int baseX, int baseZ,
                                          PerfilTerreno perfil, Random r,
                                          Set<Long> supUsada, List<Mancha> manchas,
                                          List<Celda> fragmentos) {
        int nManchas = 4 + r.nextInt(4);
        int nFragmentos = 2 + r.nextInt(3);
        List<Pos> offsets = offsetsCluster(r);
        // Manchas: radio <=3 del centro (agrupadas).
        for (Pos off : offsets) {
            if (manchas.size() >= nManchas) break;
            if (!indicadorValido(cx, cz, baseX, baseZ, off.x(), off.z(), 3)) continue;
            if (!marcarSuperficie(supUsada, cx + off.x(), cz + off.z())) continue;
            int mx = cx + off.x(), mz = cz + off.z();
            manchas.add(new Mancha(mx, perfil.superficieY(mx, mz), mz));
        }
        if (manchas.size() < 4) {
            for (int dx = -3; dx <= 3 && manchas.size() < 4; dx++) {
                for (int dz = -3; dz <= 3 && manchas.size() < 4; dz++) {
                    if (dx * dx + dz * dz > 10) continue;
                    if (!indicadorValido(cx, cz, baseX, baseZ, dx, dz, 3)) continue;
                    if (!marcarSuperficie(supUsada, cx + dx, cz + dz)) continue;
                    int mx = cx + dx, mz = cz + dz;
                    manchas.add(new Mancha(mx, perfil.superficieY(mx, mz), mz));
                }
            }
        }
        // Fragmentos: radio <=4 del centro.
        for (Pos off : offsets) {
            if (fragmentos.size() >= nFragmentos) break;
            if (!indicadorValido(cx, cz, baseX, baseZ, off.x(), off.z(), 4)) continue;
            if (!marcarSuperficie(supUsada, cx + off.x(), cz + off.z())) continue;
            int fx = cx + off.x(), fz = cz + off.z();
            fragmentos.add(new Celda(fx, perfil.superficieY(fx, fz), fz, null));
        }
        if (fragmentos.isEmpty()) {
            for (int dx = -4; dx <= 4 && fragmentos.size() < nFragmentos; dx++) {
                for (int dz = -4; dz <= 4 && fragmentos.size() < nFragmentos; dz++) {
                    if (dx * dx + dz * dz > 18) continue;
                    if (!indicadorValido(cx, cz, baseX, baseZ, dx, dz, 4)) continue;
                    if (!marcarSuperficie(supUsada, cx + dx, cz + dz)) continue;
                    int fx = cx + dx, fz = cz + dz;
                    fragmentos.add(new Celda(fx, perfil.superficieY(fx, fz), fz, null));
                }
            }
        }
    }

    private static boolean indicadorValido(int cx, int cz, int baseX, int baseZ,
                                           int dx, int dz, int radio) {
        if (Math.abs(dx) > radio || Math.abs(dz) > radio) return false;
        int x = cx + dx, z = cz + dz;
        return x >= baseX + 1 && x <= baseX + 14 && z >= baseZ + 1 && z <= baseZ + 14;
    }

    private static boolean marcarSuperficie(Set<Long> usada, int x, int z) {
        long key = ((long) x << 32) ^ (z & 0xffffffffL);
        return usada.add(key);
    }

    private static long clave(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 36) | ((long) (z & 0x3FFFFFF) << 10) | (y & 0x3FFL);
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
            if (y < minY + 1 || y > maxY) continue;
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
