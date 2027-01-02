package com.angel.erosionflow.cobre;

import com.angel.erosionflow.blocks.OreMineralBlock;
import com.angel.erosionflow.config.EFConfig;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Diagnóstico de geología H1-F6: info, features, ubicar, contar, medir, auditar y spawn. */
public final class ComandosGeologia {
    private ComandosGeologia() {}

    public static void agregar(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("geologia")
                .requires(src -> src.hasPermission(0))
                .then(Commands.literal("info").executes(ComandosGeologia::info))
                .then(Commands.literal("features").executes(ComandosGeologia::features))
                .then(Commands.literal("spawn").executes(ComandosGeologia::spawn))
                .then(Commands.literal("ubicar")
                        .then(Commands.argument("cx", IntegerArgumentType.integer(-1875000, 1875000))
                                .then(Commands.argument("cz", IntegerArgumentType.integer(-1875000, 1875000))
                                        .executes(ComandosGeologia::ubicar))))
                .then(Commands.literal("contar")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("desde", BlockPosArgument.blockPos())
                                .then(Commands.argument("hasta", BlockPosArgument.blockPos())
                                        .executes(ComandosGeologia::contar))))
                .then(Commands.literal("medir")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("cx", IntegerArgumentType.integer(-1875000, 1875000))
                                .then(Commands.argument("cz", IntegerArgumentType.integer(-1875000, 1875000))
                                        .then(Commands.argument("lado", IntegerArgumentType.integer(1, 32))
                                                .executes(ComandosGeologia::medir)))))
                .then(Commands.literal("auditar")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("cx", IntegerArgumentType.integer(-1875000, 1875000))
                                .then(Commands.argument("cz", IntegerArgumentType.integer(-1875000, 1875000))
                                        .then(Commands.argument("lado", IntegerArgumentType.integer(1, 32))
                                                .executes(ComandosGeologia::auditar)))))
                .then(Commands.literal("cargar")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("cx", IntegerArgumentType.integer(-1875000, 1875000))
                                .then(Commands.argument("cz", IntegerArgumentType.integer(-1875000, 1875000))
                                        .then(Commands.argument("lado", IntegerArgumentType.integer(1, 32))
                                                .executes(ComandosGeologia::cargar)))))
                .then(Commands.literal("liberar")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("cx", IntegerArgumentType.integer(-1875000, 1875000))
                                .then(Commands.argument("cz", IntegerArgumentType.integer(-1875000, 1875000))
                                        .then(Commands.argument("lado", IntegerArgumentType.integer(1, 32))
                                                .executes(ComandosGeologia::liberar))))));
    }

    private static void envia(CommandSourceStack src, String texto) {
        src.sendSuccess(() -> Component.literal(texto), false);
    }

    private static int info(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        envia(src, String.format(Locale.ROOT,
                "Geología H1-F6: generarVetas=%s · eliminarMenasVanilla=%s · indicadoresSuperficie=%s",
                EFConfig.vetasActivas(), EFConfig.eliminarMenasVanilla(), EFConfig.indicadoresSuperficie()));
        envia(src, "Proveedores de vetas: " + ApiVetas.mineralesRegistrados()
                + " (total " + ApiVetas.totalProveedores() + ")");
        envia(src, String.format(Locale.ROOT,
                "Menas registradas: %d · cobre/chunk=%d+%.2f extra · hierro/chunk=%d+%.2f extra · distrito=%dx%d (prob %.2f) · máx vetas/chunk=%d · indicadores en vetas a <=%d bloques de superficie",
                Rocas.Mineral.values().length,
                GeneracionVetas.VETAS_COBRE_BASE, GeneracionVetas.PROBABILIDAD_COBRE_EXTRA,
                GeneracionVetas.VETAS_HIERRO_BASE, GeneracionVetas.PROBABILIDAD_HIERRO_EXTRA,
                GeneracionVetas.DISTRITO_CHUNKS, GeneracionVetas.DISTRITO_CHUNKS,
                GeneracionVetas.PROBABILIDAD_OTRAS, GeneracionVetas.MAX_VETAS_POR_CHUNK,
                GeneracionVetas.PROFUNDIDAD_MAX_INDICADORES));
        BlockPos spawn = src.getLevel().getSharedSpawnPos();
        envia(src, "Spawn del mundo: (" + spawn.getX() + "," + spawn.getY() + "," + spawn.getZ() + ")");
        informarFeatures(src);
        return 1;
    }

    private static int features(CommandContext<CommandSourceStack> ctx) {
        informarFeatures(ctx.getSource());
        return 1;
    }

    private static void informarFeatures(CommandSourceStack src) {
        try {
            ServerLevel sl = src.getLevel();
            BlockPos pos = src.getPlayer() != null
                    ? src.getPlayer().blockPosition() : BlockPos.containing(src.getPosition());
            Holder<Biome> biome = sl.getBiome(pos);
            int total = 0;
            List<String> menas = new ArrayList<>();
            List<String> otros = new ArrayList<>();
            for (GenerationStep.Decoration step : GenerationStep.Decoration.values()) {
                for (Holder<PlacedFeature> h : biome.value().getGenerationSettings().features().get(step.ordinal())) {
                    String id = h.unwrapKey().map(k -> k.location().toString()).orElse("?");
                    total++;
                    if (ModificadorMenasVanilla.esMenaDispersa(ResourceLocation.tryParse(id))) {
                        menas.add(id);
                    } else if (otros.size() < 8) {
                        otros.add(id);
                    }
                }
            }
            envia(src, "Bioma " + biome.unwrapKey().map(k -> k.location().toString()).orElse("?")
                    + ": features totales=" + total + " · features de mena dispersa=" + menas.size()
                    + (menas.isEmpty() ? " (OK)" : " " + menas));
        } catch (Exception e) {
            envia(src, "No se pudo inspeccionar el bioma: " + e);
        }
    }

    private static int spawn(CommandContext<CommandSourceStack> ctx) {
        ServerLevel sl = ctx.getSource().getLevel();
        BlockPos spawn = sl.getSharedSpawnPos();
        int r = 16;
        double best = Double.MAX_VALUE;
        BlockPos mejor = null;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = -r; dy <= r; dy++) {
                    BlockPos p = spawn.offset(dx, dy, dz);
                    if (p.getY() < sl.getMinBuildHeight() || p.getY() >= sl.getMaxBuildHeight()) continue;
                    if (!sl.isLoaded(p)) continue;
                    BlockState st = sl.getBlockState(p);
                    if (st.getBlock() instanceof OreMineralBlock ore) {
                        Rocas.Mineral m = ore.mineral();
                        if (m == Rocas.Mineral.MALAQUITA || m == Rocas.Mineral.COBRE_NATIVO) {
                            double d = Math.sqrt(spawn.distSqr(p));
                            if (d < best) {
                                best = d;
                                mejor = p;
                            }
                        }
                    }
                }
            }
        }
        if (mejor == null) {
            envia(ctx.getSource(), String.format(Locale.ROOT,
                    "Spawn (%d,%d,%d): sin mena de cobre en radio %d",
                    spawn.getX(), spawn.getY(), spawn.getZ(), r));
            return 0;
        }
        envia(ctx.getSource(), String.format(Locale.ROOT,
                "Spawn (%d,%d,%d): cobre real más cercano en (%d,%d,%d) · distancia 3D=%.3f bloques (%s)",
                spawn.getX(), spawn.getY(), spawn.getZ(), mejor.getX(), mejor.getY(), mejor.getZ(),
                best, best <= 8.0 ? "<=8 OK" : ">8 FALLA"));
        return best <= 8.0 ? 1 : 0;
    }

    private static int ubicar(CommandContext<CommandSourceStack> ctx) {
        ServerLevel sl = ctx.getSource().getLevel();
        int cx = IntegerArgumentType.getInteger(ctx, "cx");
        int cz = IntegerArgumentType.getInteger(ctx, "cz");
        int centroX = cx * 16 + 8, centroZ = cz * 16 + 8;
        int sup = VetasMundo.alturaSuelo(sl, centroX, centroZ);
        BlockPos spawn = sl.getSharedSpawnPos();
        boolean garant = (spawn.getX() >> 4) == cx && (spawn.getZ() >> 4) == cz;
        GeneracionVetas.Contexto c = new GeneracionVetas.Contexto(cx, cz, sl.getSeed(), sup, garant,
                sl.getMinBuildHeight(), garant ? spawn.getX() : centroX,
                garant ? spawn.getZ() : centroZ, garant ? spawn.getY() : sup + 1);
        List<GeneracionVetas.Veta> vetas = ApiVetas.generar(c);
        envia(ctx.getSource(), "Chunk (" + cx + "," + cz + ") seed=" + sl.getSeed()
                + " sup=" + sup + " garantizada=" + garant + " → " + vetas.size() + " veta(s)");
        for (GeneracionVetas.Veta v : vetas) {
            int r = 0, n = 0, p = 0;
            for (GeneracionVetas.Celda cel : v.menas()) {
                if (cel.grado() == Grado.RICO) r++;
                else if (cel.grado() == Grado.NORMAL) n++;
                else p++;
            }
            envia(ctx.getSource(), String.format(Locale.ROOT,
                    "  %s en %s · centro (%d,%d,%d) · menas=%d (p%d/n%d/r%d) · anfitrion=%d · manchas=%d · fragmentos=%d · prof=%d",
                    v.mineral().id(), v.bloqueAnfitrion(), v.centroX(), v.centroY(), v.centroZ(),
                    v.menas().size(), p, n, r, v.anfitrion().size(), v.manchas().size(),
                    v.fragmentos().size(), v.profundidad()));
            if (!v.manchas().isEmpty() || !v.fragmentos().isEmpty()) {
                StringBuilder ms = new StringBuilder();
                for (GeneracionVetas.Mancha m : v.manchas()) {
                    ms.append(" (").append(m.x()).append(',').append(m.y()).append(',').append(m.z()).append(')');
                }
                StringBuilder fs = new StringBuilder();
                for (GeneracionVetas.Celda f : v.fragmentos()) {
                    fs.append(" (").append(f.x()).append(',').append(f.y()).append(',').append(f.z()).append(')');
                }
                envia(ctx.getSource(), "    manchas:" + ms + " · fragmentos:" + fs);
            }
        }
        return 1;
    }

    private static boolean esMenaVanilla(String id) {
        if (!ModificadorMenasVanilla.esBloqueMenaVanilla(id)) return false;
        String path = id.substring("minecraft:".length());
        return path.endsWith("_ore") || path.equals("ancient_debris");
    }

    private static int contar(CommandContext<CommandSourceStack> ctx) {
        try {
            ServerLevel sl = ctx.getSource().getLevel();
            BlockPos a = BlockPosArgument.getLoadedBlockPos(ctx, "desde");
            BlockPos b = BlockPosArgument.getLoadedBlockPos(ctx, "hasta");
            int minX = Math.min(a.getX(), b.getX()), maxX = Math.max(a.getX(), b.getX());
            int minY = Math.max(sl.getMinBuildHeight(), Math.min(a.getY(), b.getY()));
            int maxY = Math.min(sl.getMaxBuildHeight() - 1, Math.max(a.getY(), b.getY()));
            int minZ = Math.min(a.getZ(), b.getZ()), maxZ = Math.max(a.getZ(), b.getZ());
            long volumen = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
            if (volumen > 8_000_000L) {
                envia(ctx.getSource(), "Volumen demasiado grande: " + volumen + " (máx 8,000,000)");
                return 0;
            }
            Map<String, Integer> menas = new LinkedHashMap<>();
            Map<String, Integer> indicadores = new LinkedHashMap<>();
            Map<String, Integer> grados = new LinkedHashMap<>();
            Map<String, Integer> vanilla = new LinkedHashMap<>();
            Map<String, Integer> crudos = new LinkedHashMap<>();
            int otros = 0;
            BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    for (int y = minY; y <= maxY; y++) {
                        mp.set(x, y, z);
                        BlockState st = sl.getBlockState(mp);
                        if (st.isAir()) continue;
                        Block blk = st.getBlock();
                        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(blk);
                        if (key == null) continue;
                        String id = key.toString();
                        if (blk instanceof OreMineralBlock ore) {
                            String m = ore.mineral().id();
                            menas.merge(m, 1, Integer::sum);
                            Grado g = st.getValue(OreMineralBlock.GRADO);
                            grados.merge(m + ":" + g.id(), 1, Integer::sum);
                        } else if (id.endsWith("_stain") || id.endsWith("_fragment")) {
                            indicadores.merge(id, 1, Integer::sum);
                        } else if (esMenaVanilla(id)) {
                            vanilla.merge(id, 1, Integer::sum);
                        } else if (key.getNamespace().equals("minecraft")
                                && key.getPath().startsWith("raw_") && key.getPath().endsWith("_block")) {
                            crudos.merge(id, 1, Integer::sum);
                        } else if (key.getNamespace().equals("erosionflow") && key.getPath().endsWith("_ore")) {
                            otros++;
                        }
                    }
                }
            }
            envia(ctx.getSource(), String.format(Locale.ROOT,
                    "Conteo [%d,%d,%d]..[%d,%d,%d] volumen=%d: menas=%s · grados=%s",
                    minX, minY, minZ, maxX, maxY, maxZ, volumen, menas, grados));
            int totalVanilla = 0;
            for (int v : vanilla.values()) totalVanilla += v;
            for (int v : crudos.values()) totalVanilla += v;
            envia(ctx.getSource(), "Indicadores=" + indicadores
                    + " · menas vanilla=" + vanilla + " crudos=" + crudos
                    + (totalVanilla == 0 ? " (0 OK)" : " (HAY VANILLA)")
                    + " · otras menas erosionflow=" + otros);
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("Error en conteo: " + e));
            return 0;
        }
    }

    private static int medir(CommandContext<CommandSourceStack> ctx) {
        ServerLevel sl = ctx.getSource().getLevel();
        int cx0 = IntegerArgumentType.getInteger(ctx, "cx");
        int cz0 = IntegerArgumentType.getInteger(ctx, "cz");
        int lado = IntegerArgumentType.getInteger(ctx, "lado");
        return MedidorGeologia.iniciar(sl, ctx.getSource(), cx0, cz0, lado);
    }

    private static int cargar(CommandContext<CommandSourceStack> ctx) {
        return MedidorGeologia.iniciarCarga(ctx.getSource().getLevel(), ctx.getSource(),
                IntegerArgumentType.getInteger(ctx, "cx"),
                IntegerArgumentType.getInteger(ctx, "cz"),
                IntegerArgumentType.getInteger(ctx, "lado"));
    }

    private static int liberar(CommandContext<CommandSourceStack> ctx) {
        int n = MedidorGeologia.liberarArea(ctx.getSource().getLevel(),
                IntegerArgumentType.getInteger(ctx, "cx"),
                IntegerArgumentType.getInteger(ctx, "cz"),
                IntegerArgumentType.getInteger(ctx, "lado"));
        envia(ctx.getSource(), "Tickets de carga liberados para " + n + " chunks.");
        return 1;
    }

    private record Pos3(int x, int y, int z) {}

    private static boolean bloqueInteresante(BlockState st) {
        if (st.isAir()) return false;
        if (st.getBlock() instanceof OreMineralBlock) return true;
        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(st.getBlock());
        if (key == null) return false;
        String id = key.toString();
        if (ModificadorMenasVanilla.esBloqueMenaVanilla(id)) return true;
        return mineralDeIndicador(id) != null;
    }

    private static Rocas.Mineral mineralDeIndicador(String id) {
        for (Rocas.Mineral m : Rocas.Mineral.values()) {
            if (id.equals(m.bloqueMancha()) || id.equals(m.bloqueFragmento())) return m;
        }
        return null;
    }

    private static int auditar(CommandContext<CommandSourceStack> ctx) {
        try {
            ServerLevel sl = ctx.getSource().getLevel();
            int cx0 = IntegerArgumentType.getInteger(ctx, "cx");
            int cz0 = IntegerArgumentType.getInteger(ctx, "cz");
            int lado = IntegerArgumentType.getInteger(ctx, "lado");
            int totalChunks = lado * lado;
            Map<Rocas.Mineral, Set<Pos3>> menasPos = new EnumMap<>(Rocas.Mineral.class);
            Map<Rocas.Mineral, Integer> counts = new EnumMap<>(Rocas.Mineral.class);
            Map<Rocas.Mineral, List<Pos3>> indic = new EnumMap<>(Rocas.Mineral.class);
            Map<String, Integer> vanilla = new LinkedHashMap<>();
            for (int dx = 0; dx < lado; dx++) {
                for (int dz = 0; dz < lado; dz++) {
                    int cx = cx0 + dx, cz = cz0 + dz;
                    LevelChunk lc = sl.getChunkSource().getChunkNow(cx, cz);
                    if (lc == null || !lc.getStatus().isOrAfter(ChunkStatus.FULL)) {
                        envia(ctx.getSource(), "Auditar: chunk no cargado/FULL (" + cx + "," + cz
                                + "); usa forceload y espera a que generen todos.");
                        return 0;
                    }
                    int baseCX = cx << 4, baseCZ = cz << 4;
                    LevelChunkSection[] secs = lc.getSections();
                    for (int i = 0; i < secs.length; i++) {
                        LevelChunkSection sec = secs[i];
                        if (sec == null || sec.hasOnlyAir()) continue;
                        if (!sec.maybeHas(ComandosGeologia::bloqueInteresante)) continue;
                        int baseY = sl.getSectionYFromSectionIndex(i) << 4;
                        for (int ly = 0; ly < 16; ly++) {
                            for (int lx = 0; lx < 16; lx++) {
                                for (int lz = 0; lz < 16; lz++) {
                                    BlockState st = sec.getBlockState(lx, ly, lz);
                                    if (st.isAir()) continue;
                                    int wx = baseCX + lx, wy = baseY + ly, wz = baseCZ + lz;
                                    if (st.getBlock() instanceof OreMineralBlock ore) {
                                        Rocas.Mineral m = ore.mineral();
                                        menasPos.computeIfAbsent(m, k -> new HashSet<>()).add(new Pos3(wx, wy, wz));
                                        counts.merge(m, 1, Integer::sum);
                                    } else {
                                        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(st.getBlock());
                                        if (key == null) continue;
                                        String id = key.toString();
                                        if (ModificadorMenasVanilla.esBloqueMenaVanilla(id)) {
                                            vanilla.merge(id, 1, Integer::sum);
                                        } else {
                                            Rocas.Mineral mi = mineralDeIndicador(id);
                                            if (mi != null) {
                                                indic.computeIfAbsent(mi, k -> new ArrayList<>())
                                                        .add(new Pos3(wx, wy, wz));
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            // Grupos conectados por mineral (conexión por caras).
            int totalGrupos = 0, violaciones = 0, minTam = Integer.MAX_VALUE, maxTam = 0;
            StringBuilder detalleViol = new StringBuilder();
            for (Rocas.Mineral m : Rocas.Mineral.values()) {
                Set<Pos3> set = menasPos.getOrDefault(m, Set.of());
                Set<Pos3> vistos = new HashSet<>();
                int gruposM = 0, minM = Integer.MAX_VALUE, maxM = 0, violM = 0;
                int[][] dirs = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
                for (Pos3 p : set) {
                    if (!vistos.add(p)) continue;
                    gruposM++;
                    int n = 0;
                    ArrayDeque<Pos3> q = new ArrayDeque<>();
                    q.add(p);
                    while (!q.isEmpty()) {
                        Pos3 c = q.poll();
                        n++;
                        for (int[] d : dirs) {
                            Pos3 np = new Pos3(c.x() + d[0], c.y() + d[1], c.z() + d[2]);
                            if (set.contains(np) && vistos.add(np)) q.add(np);
                        }
                    }
                    minM = Math.min(minM, n);
                    maxM = Math.max(maxM, n);
                    if (n < 8 || n > 15) {
                        violM++;
                        if (detalleViol.length() < 600) {
                            detalleViol.append(' ').append(m.id()).append(':').append(n);
                        }
                    }
                }
                if (gruposM > 0) {
                    totalGrupos += gruposM;
                    violaciones += violM;
                    minTam = Math.min(minTam, minM);
                    maxTam = Math.max(maxTam, maxM);
                }
            }
            if (totalGrupos == 0) { minTam = 0; maxTam = 0; }
            // Indicadores huérfanos: >12 bloques 3D de cualquier mena del mismo mineral.
            int totalInd = 0, huerfanos = 0;
            double maxDist = 0;
            List<Double> dists = new ArrayList<>();
            for (Rocas.Mineral m : Rocas.Mineral.values()) {
                List<Pos3> lista = indic.get(m);
                if (lista == null) continue;
                Set<Pos3> ores = menasPos.getOrDefault(m, Set.of());
                for (Pos3 ind : lista) {
                    totalInd++;
                    if (ores.isEmpty()) {
                        huerfanos++;
                        maxDist = Double.POSITIVE_INFINITY;
                        continue;
                    }
                    double best = Double.MAX_VALUE;
                    for (Pos3 o : ores) {
                        double ddx = ind.x() - o.x(), ddy = ind.y() - o.y(), ddz = ind.z() - o.z();
                        double d = Math.sqrt(ddx * ddx + ddy * ddy + ddz * ddz);
                        if (d < best) best = d;
                    }
                    dists.add(best);
                    if (best > 12.0) huerfanos++;
                    if (best > maxDist) maxDist = best;
                }
            }
            Collections.sort(dists);
            double medianaDist = dists.isEmpty() ? 0 : dists.get(dists.size() / 2);
            // Cobre real más cercano al spawn (3D, bloques colocados).
            BlockPos spawn = sl.getSharedSpawnPos();
            double mejorCobre = Double.MAX_VALUE;
            Pos3 posCobre = null;
            for (Rocas.Mineral m : new Rocas.Mineral[]{Rocas.Mineral.MALAQUITA, Rocas.Mineral.COBRE_NATIVO}) {
                for (Pos3 o : menasPos.getOrDefault(m, Set.of())) {
                    double dx = o.x() - spawn.getX(), dy = o.y() - spawn.getY(), dz = o.z() - spawn.getZ();
                    double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (d < mejorCobre) {
                        mejorCobre = d;
                        posCobre = o;
                    }
                }
            }
            int cobreBloques = counts.getOrDefault(Rocas.Mineral.MALAQUITA, 0)
                    + counts.getOrDefault(Rocas.Mineral.COBRE_NATIVO, 0);
            int hierroBloques = counts.getOrDefault(Rocas.Mineral.HEMATITA, 0);
            int totalVanilla = 0;
            for (int v : vanilla.values()) totalVanilla += v;
            envia(ctx.getSource(), String.format(Locale.ROOT,
                    "Auditoría geología chunk (%d,%d) lado=%d = %d chunks FULL · spawn=(%d,%d,%d)",
                    cx0, cz0, lado, totalChunks, spawn.getX(), spawn.getY(), spawn.getZ()));
            envia(ctx.getSource(), "Vanilla: menas=" + vanilla + " total=" + totalVanilla
                    + (totalVanilla == 0 ? " (0 OK)" : " (HAY VANILLA)"));
            envia(ctx.getSource(), String.format(Locale.ROOT,
                    "Vetas ErosionFlow: bloques por mineral=%s · grupos=%d · tamaño grupos min=%d max=%d · violaciones(<8 o >15)=%d%s",
                    counts, totalGrupos, minTam, maxTam, violaciones,
                    detalleViol.length() == 0 ? "" : " [" + detalleViol.toString().trim() + "]"));
            envia(ctx.getSource(), String.format(Locale.ROOT,
                    "Indicadores: total=%d · huérfanos(>12 bloques de mena propia)=%d · dist media/mediana/max=%.2f/%.2f/%.2f",
                    totalInd, huerfanos,
                    dists.isEmpty() ? 0.0 : dists.stream().mapToDouble(Double::doubleValue).average().orElse(0),
                    medianaDist, maxDist));
            if (posCobre == null) {
                envia(ctx.getSource(), "Cobre al spawn: ninguna mena de cobre en el área auditada");
            } else {
                envia(ctx.getSource(), String.format(Locale.ROOT,
                        "Cobre al spawn: más cercano (%d,%d,%d) · distancia 3D=%.3f bloques (%s)",
                        posCobre.x(), posCobre.y(), posCobre.z(), mejorCobre,
                        mejorCobre <= 8.0 ? "<=8 OK" : ">8 FALLA"));
            }
            envia(ctx.getSource(), String.format(Locale.ROOT,
                    "Densidad real: hierro=%.1f bloques/100 chunks (%d) · cobre=%.1f bloques/100 chunks (%d)",
                    hierroBloques * 100.0 / totalChunks, hierroBloques,
                    cobreBloques * 100.0 / totalChunks, cobreBloques));
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("Error en auditoría: " + e));
            return 0;
        }
    }
}
