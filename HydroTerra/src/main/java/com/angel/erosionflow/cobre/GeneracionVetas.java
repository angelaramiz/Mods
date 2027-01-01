package com.angel.erosionflow.cobre;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Generación pura y determinista de vetas finitas y poco profundas de cobre
 * (H18-F4): malaquita en caliza y cobre nativo en basalto. Se calcula una
 * sola vez por chunk nuevo con la semilla del mundo; no se regenera al
 * extraer. Produce las celdas de mena con su grado, la roca anfitriona
 * alrededor y las manchas superficiales de malaquita agrupadas.
 */
public final class GeneracionVetas {
    private GeneracionVetas() {}

    public record Contexto(int chunkX, int chunkZ, long seed, int superficieY,
                           boolean garantizada, int minY) {}

    public record Celda(int x, int y, int z, Grado grado) {}

    public record Mancha(int x, int y, int z) {}

    public record Veta(MineralesCobre.Tipo tipo, List<Celda> menas, List<Celda> anfitrion,
                       List<Mancha> manchas, int centroX, int centroY, int centroZ) {
        public String bloqueAnfitrion() {
            return Rocas.anfitrion(tipo == MineralesCobre.Tipo.MALAQUITA
                    ? Rocas.Mineral.MALAQUITA : Rocas.Mineral.COBRE_NATIVO).orElse("minecraft:stone");
        }
        public String bloqueMena() {
            return tipo == MineralesCobre.Tipo.MALAQUITA ? "erosionflow:malachite_ore"
                    : "erosionflow:native_copper_ore";
        }
    }

    private record Pos(int x, int y, int z) {}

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
        Random r = new Random(semillaChunk(ctx.seed(), ctx.chunkX(), ctx.chunkZ()));
        boolean hay = ctx.garantizada() || r.nextFloat() < 0.40f;
        if (!hay) return List.of();
        MineralesCobre.Tipo tipo = r.nextBoolean()
                ? MineralesCobre.Tipo.MALAQUITA : MineralesCobre.Tipo.NATIVO;
        return List.of(crearVeta(ctx, tipo, r));
    }

    private static Veta crearVeta(Contexto ctx, MineralesCobre.Tipo tipo, Random r) {
        int baseX = ctx.chunkX() * 16;
        int baseZ = ctx.chunkZ() * 16;
        int cx = baseX + 4 + r.nextInt(8);
        int cz = baseZ + 4 + r.nextInt(8);
        int superficie = ctx.superficieY();
        int minY = ctx.minY() + 2;
        int maxTop = Math.max(minY + 3, superficie - 2);
        int cy = Math.min(maxTop, Math.max(minY + 2, superficie - (3 + r.nextInt(2))));
        // Recorrido aleatorio de la veta: finita (8–13 celdas de mena).
        Set<Pos> posiciones = new LinkedHashSet<>();
        int x = cx, y = cy, z = cz;
        int objetivo = 8 + r.nextInt(6);
        int dirX = 0, dirZ = 0;
        for (int paso = 0; paso < objetivo * 4 && posiciones.size() < objetivo; paso++) {
            if (x >= baseX + 2 && x <= baseX + 13 && z >= baseZ + 2 && z <= baseZ + 13
                    && y >= minY && y <= superficie - 1) {
                posiciones.add(new Pos(x, y, z));
            }
            if (r.nextFloat() < 0.35f) {
                dirX = r.nextInt(3) - 1;
                dirZ = r.nextInt(3) - 1;
            }
            x += dirX + (r.nextInt(3) - 1) * (r.nextInt(2) == 0 ? 1 : 0);
            z += dirZ + (r.nextInt(3) - 1) * (r.nextInt(2) == 0 ? 1 : 0);
            if (r.nextFloat() < 0.35f) y -= 1;
            else if (r.nextFloat() < 0.15f) y += 1;
            x = Math.max(baseX + 1, Math.min(baseX + 14, x));
            z = Math.max(baseZ + 1, Math.min(baseZ + 14, z));
            y = Math.max(minY, Math.min(superficie - 1, y));
        }
        if (posiciones.isEmpty()) posiciones.add(new Pos(cx, cy, cz));
        // Grado por distancia al centro: rico en el núcleo, normal y pobre en el borde.
        List<Celda> menas = new ArrayList<>();
        for (Pos p : posiciones) {
            double d = Math.sqrt((p.x() - cx) * (p.x() - cx) + (p.y() - cy) * (p.y() - cy) * 1.5
                    + (p.z() - cz) * (p.z() - cz));
            Grado g = d <= 1.2 ? Grado.RICO : (d <= 2.7 ? Grado.NORMAL : Grado.POBRE);
            menas.add(new Celda(p.x(), p.y(), p.z(), g));
        }
        if (menas.stream().noneMatch(c -> c.grado() == Grado.RICO)) {
            Celda c0 = menas.get(0);
            menas.set(0, new Celda(c0.x(), c0.y(), c0.z(), Grado.RICO));
        }
        if (menas.stream().noneMatch(c -> c.grado() == Grado.NORMAL)) {
            Celda c1 = menas.get(menas.size() - 1);
            menas.set(menas.size() - 1, new Celda(c1.x(), c1.y(), c1.z(), Grado.NORMAL));
        }
        menas.sort(Comparator.comparingInt(Celda::y).thenComparingInt(Celda::x).thenComparingInt(Celda::z));
        // Roca anfitriona alrededor de la veta (envoltura de radio ~2).
        Set<Pos> anfitrion = new LinkedHashSet<>();
        Set<Pos> setMenas = new HashSet<>();
        for (Celda m : menas) setMenas.add(new Pos(m.x(), m.y(), m.z()));
        for (Celda m : menas) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = -2; dy <= 2; dy++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        if (dx * dx + dy * dy * 1.4 + dz * dz > 4.6) continue;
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
        List<Celda> rocas = new ArrayList<>();
        for (Pos p : anfitrion) rocas.add(new Celda(p.x(), p.y(), p.z(), null));
        rocas.sort(Comparator.comparingInt(Celda::y).thenComparingInt(Celda::x).thenComparingInt(Celda::z));
        // Manchas verdes superficiales agrupadas sobre la veta (4–7 celdas).
        int nManchas = 4 + r.nextInt(4);
        Set<Pos> manchasSet = new LinkedHashSet<>();
        int intentos = 0;
        while (manchasSet.size() < nManchas && intentos++ < 40) {
            int mx = cx + r.nextInt(5) - 2;
            int mz = cz + r.nextInt(5) - 2;
            if (mx < baseX + 1 || mx > baseX + 14 || mz < baseZ + 1 || mz > baseZ + 14) continue;
            manchasSet.add(new Pos(mx, superficie, mz));
        }
        int[][] offsets = {{0, 0}, {1, 0}, {0, 1}, {1, 1}, {-1, 0}, {0, -1}};
        for (int[] off : offsets) {
            if (manchasSet.size() >= 4) break;
            int mx = cx + off[0], mz = cz + off[1];
            if (mx >= baseX + 1 && mx <= baseX + 14 && mz >= baseZ + 1 && mz <= baseZ + 14) {
                manchasSet.add(new Pos(mx, superficie, mz));
            }
        }
        List<Mancha> manchas = new ArrayList<>();
        for (Pos p : manchasSet) manchas.add(new Mancha(p.x(), p.y(), p.z()));
        manchas.sort(Comparator.comparingInt(Mancha::z).thenComparingInt(Mancha::x));
        return new Veta(tipo, List.copyOf(menas), List.copyOf(rocas), List.copyOf(manchas), cx, cy, cz);
    }

    /** Mapeo puro de grado a ítem obtenido al minar una mena (1 pieza del mismo grado). */
    public static String botin(MineralesCobre.Tipo tipo, Grado grado) {
        return MineralesCobre.id(tipo, grado == null ? Grado.NORMAL : grado);
    }
}
