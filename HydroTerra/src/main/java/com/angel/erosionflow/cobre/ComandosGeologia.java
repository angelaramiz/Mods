package com.angel.erosionflow.cobre;

import com.angel.erosionflow.blocks.EFBlocks;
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
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Diagnóstico de geología H1-F6: info, features del bioma, ubicar, contar y medir. */
public final class ComandosGeologia {
    private ComandosGeologia() {}

    public static void agregar(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("geologia")
                .requires(src -> src.hasPermission(0))
                .then(Commands.literal("info").executes(ComandosGeologia::info))
                .then(Commands.literal("features").executes(ComandosGeologia::features))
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
                                                .executes(ComandosGeologia::medir))))));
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
        envia(src, "Menas registradas: " + Rocas.Mineral.values().length
                + " · probabilidad cobre/chunk=" + GeneracionVetas.PROBABILIDAD_COBRE
                + " · otras/chunk=" + GeneracionVetas.PROBABILIDAD_OTRAS
                + " · distrito=" + GeneracionVetas.DISTRITO_CHUNKS + "x" + GeneracionVetas.DISTRITO_CHUNKS);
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

    private static int ubicar(CommandContext<CommandSourceStack> ctx) {
        ServerLevel sl = ctx.getSource().getLevel();
        int cx = IntegerArgumentType.getInteger(ctx, "cx");
        int cz = IntegerArgumentType.getInteger(ctx, "cz");
        int centroX = cx * 16 + 8, centroZ = cz * 16 + 8;
        int sup = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                centroX, centroZ) - 1;
        if (sup < sl.getMinBuildHeight() + 3) sup = sl.getMinBuildHeight() + 4;
        BlockPos spawn = sl.getSharedSpawnPos();
        boolean garant = (spawn.getX() >> 4) == cx && (spawn.getZ() >> 4) == cz;
        GeneracionVetas.Contexto c = new GeneracionVetas.Contexto(cx, cz, sl.getSeed(), sup, garant,
                sl.getMinBuildHeight(), garant ? spawn.getX() : centroX, garant ? spawn.getZ() : centroZ);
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
                    "  %s en %s · centro (%d,%d,%d) · menas=%d (p%d/n%d/r%d) · anfitrion=%d · manchas=%d · fragmentos=%d",
                    v.mineral().id(), v.bloqueAnfitrion(), v.centroX(), v.centroY(), v.centroZ(),
                    v.menas().size(), p, n, r, v.anfitrion().size(), v.manchas().size(), v.fragmentos().size()));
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
        return 1;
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
                        } else if (key.getNamespace().equals("minecraft")
                                && (key.getPath().endsWith("_ore") || key.getPath().equals("ancient_debris"))) {
                            vanilla.merge(id, 1, Integer::sum);
                        } else if (key.getNamespace().equals("erosionflow") && key.getPath().endsWith("_ore")) {
                            otros++;
                        }
                    }
                }
            }
            envia(ctx.getSource(), String.format(Locale.ROOT,
                    "Conteo [%d,%d,%d]..[%d,%d,%d] volumen=%d: menas=%s · grados=%s",
                    minX, minY, minZ, maxX, maxY, maxZ, volumen, menas, grados));
            envia(ctx.getSource(), "Indicadores=" + indicadores
                    + " · menas vanilla dispersas=" + vanilla + (vanilla.isEmpty() ? " (0 OK)" : " (HAY VANILLA)")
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
        // Drena la cola previa (p. ej. chunks del spawn) para que la medición
        // solo cuente lo generado por esta llamada.
        VetasMundo.procesarTodosPendientes(sl);
        VetasMundo.reiniciarMetricas();
        List<Long> tiempos = new ArrayList<>();
        int generados = 0, yaExistian = 0;
        for (int dx = 0; dx < lado; dx++) {
            for (int dz = 0; dz < lado; dz++) {
                int cx = cx0 + dx, cz = cz0 + dz;
                if (sl.getChunkSource().getChunkNow(cx, cz) != null) {
                    yaExistian++;
                    continue;
                }
                long t0 = System.nanoTime();
                sl.getChunk(cx * 16 + 8, cz * 16 + 8);
                long dt = System.nanoTime() - t0;
                tiempos.add(dt);
                generados++;
            }
        }
        long tCola0 = System.nanoTime();
        int procesadosCola = VetasMundo.procesarTodosPendientes(sl);
        long tCola = System.nanoTime() - tCola0;
        if (tiempos.isEmpty()) {
            envia(ctx.getSource(), "No se generaron chunks nuevos (todos existían: " + yaExistian + ")");
            return 0;
        }
        List<Long> orden = new ArrayList<>(tiempos);
        java.util.Collections.sort(orden);
        double suma = 0;
        for (long t : orden) suma += t;
        double media = suma / orden.size() / 1e6;
        double mediana = orden.get(orden.size() / 2) / 1e6;
        double p95 = orden.get(Math.min(orden.size() - 1, (int) Math.ceil(orden.size() * 0.95) - 1)) / 1e6;
        double min = orden.get(0) / 1e6;
        double max = orden.get(orden.size() - 1) / 1e6;
        double colocacion = VetasMundo.nanosGeneracion() / 1e6;
        envia(ctx.getSource(), String.format(Locale.ROOT,
                "Medición geología: chunks nuevos=%d (existían=%d) · creación chunk ms [media %.3f · mediana %.3f · p95 %.3f · min %.3f · max %.3f] · total creación %.1f ms",
                generados, yaExistian, media, mediana, p95, min, max, suma / 1e6));
        envia(ctx.getSource(), String.format(Locale.ROOT,
                "Vetas: chunks con veta=%d/%d (procesados cola=%d) · colocación total %.1f ms · %.3f ms/chunk procesado · coste total (creación+colocación) %.3f ms/chunk",
                VetasMundo.chunksConVeta(), VetasMundo.chunksProcesados(), procesadosCola,
                colocacion, VetasMundo.chunksProcesados() == 0 ? 0.0
                        : colocacion / VetasMundo.chunksProcesados(),
                (suma + tCola) / 1e6 / generados));
        return 1;
    }
}
