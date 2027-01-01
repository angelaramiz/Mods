package com.angel.erosionflow.cobre;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.EFBlocks;
import com.angel.erosionflow.blocks.OreCobreBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Puente entre {@link ApiVetas} y el mundo real (H18-F4): genera las vetas
 * una sola vez al cargar un chunk NUEVO ({@code ChunkEvent.Load.isNewChunk}),
 * nunca en chunks ya generados ni al extraer mineral. El chunk del punto de
 * aparición recibe una veta garantizada. La colocación se difiere al tick
 * siguiente (cola ligera) para no mutar ni consultar chunks durante su carga.
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VetasMundo {
    private VetasMundo() {}

    private static final Map<ServerLevel, Deque<long[]>> PENDIENTES =
            Collections.synchronizedMap(new WeakHashMap<>());

    @SubscribeEvent
    public static void alCargarChunk(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!(event.getChunk() instanceof LevelChunk lc)) return;
        if (!GeneracionVetas.debeGenerar(event.isNewChunk())) return;
        PENDIENTES.computeIfAbsent(sl, k -> new ArrayDeque<>())
                .add(new long[]{lc.getPos().x, lc.getPos().z});
    }

    @SubscribeEvent
    public static void alTickNivel(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel sl)) return;
        Deque<long[]> cola = PENDIENTES.get(sl);
        if (cola == null) return;
        int hechos = 0;
        while (hechos < 2) {
            long[] par;
            synchronized (cola) {
                par = cola.poll();
            }
            if (par == null) break;
            generarEnChunk(sl, (int) par[0], (int) par[1]);
            hechos++;
        }
        if (cola.isEmpty()) PENDIENTES.remove(sl);
    }

    public static boolean generarEnChunk(ServerLevel sl, int cx, int cz) {
        LevelChunk lc = sl.getChunkSource().getChunkNow(cx, cz);
        if (lc == null) return false;
        BlockPos spawn = sl.getSharedSpawnPos();
        boolean garantizada = (spawn.getX() >> 4) == cx && (spawn.getZ() >> 4) == cz;
        int sup = sl.getHeight(Heightmap.Types.WORLD_SURFACE_WG, cx * 16 + 8, cz * 16 + 8) - 1;
        GeneracionVetas.Contexto ctx = new GeneracionVetas.Contexto(
                cx, cz, sl.getSeed(), sup, garantizada, sl.getMinBuildHeight());
        var vetas = ApiVetas.generar(ctx);
        boolean colocado = false;
        for (GeneracionVetas.Veta veta : vetas) {
            Block anfitrion = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(veta.bloqueAnfitrion()));
            Block mena = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(veta.bloqueMena()));
            if (anfitrion == null || mena == null) continue;
            for (GeneracionVetas.Celda c : veta.anfitrion()) {
                BlockPos pos = new BlockPos(c.x(), c.y(), c.z());
                if (!sl.isLoaded(pos)) continue;
                BlockState actual = sl.getBlockState(pos);
                if (Rocas.reemplazableEnSubsuelo(id(actual))) {
                    sl.setBlock(pos, anfitrion.defaultBlockState(), 3);
                }
            }
            for (GeneracionVetas.Celda c : veta.menas()) {
                BlockPos pos = new BlockPos(c.x(), c.y(), c.z());
                if (!sl.isLoaded(pos)) continue;
                BlockState actual = sl.getBlockState(pos);
                if (actual.isAir() || Rocas.reemplazableEnSubsuelo(id(actual))
                        || actual.is(anfitrion)) {
                    BlockState ore = mena.defaultBlockState();
                    if (ore.hasProperty(OreCobreBlock.GRADO)) {
                        ore = ore.setValue(OreCobreBlock.GRADO, c.grado());
                    }
                    sl.setBlock(pos, ore, 3);
                }
            }
            for (GeneracionVetas.Mancha m : veta.manchas()) {
                BlockPos pos = new BlockPos(m.x(), m.y(), m.z());
                if (!sl.isLoaded(pos)) continue;
                BlockState actual = sl.getBlockState(pos);
                if (Rocas.reemplazableEnSuperficie(id(actual))) {
                    sl.setBlock(pos, EFBlocks.MALACHITE_STAIN.get().defaultBlockState(), 3);
                }
            }
            colocado = true;
        }
        return colocado;
    }

    private static String id(BlockState state) {
        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        return key == null ? "" : key.toString();
    }
}
