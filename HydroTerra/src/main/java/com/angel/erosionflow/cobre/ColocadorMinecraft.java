package com.angel.erosionflow.cobre;

import com.angel.erosionflow.blocks.OreMineralBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Colocación real (Minecraft) de una veta ya calculada. Solo escribe bloques
 * normales: roca anfitriona, mena con su estado de grado, y los indicadores
 * superficiales (mancha y fragmento). Puede sustituirse por otro colocador
 * (p. ej. con un generador de terreno futuro) sin tocar {@link GeneracionVetas}.
 */
public final class ColocadorMinecraft implements ColocadorVetas {
    public static final ColocadorMinecraft INSTANCIA = new ColocadorMinecraft();

    private ColocadorMinecraft() {}

    @Override
    public boolean colocar(ServerLevel sl, GeneracionVetas.Veta veta, boolean colocarIndicadores) {
        if (sl == null || veta == null) return false;
        Block anfitrion = bloque(veta.bloqueAnfitrion());
        Block mena = bloque(veta.bloqueMena());
        if (anfitrion == null || mena == null) return false;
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
            if (actual.isAir() || Rocas.reemplazableEnSubsuelo(id(actual)) || actual.is(anfitrion)) {
                BlockState ore = mena.defaultBlockState();
                if (ore.hasProperty(OreMineralBlock.GRADO)) {
                    ore = ore.setValue(OreMineralBlock.GRADO, c.grado());
                }
                sl.setBlock(pos, ore, 3);
            }
        }
        if (!colocarIndicadores) return true;
        Block mancha = bloque(veta.bloqueMancha());
        Block fragmento = bloque(veta.bloqueFragmento());
        if (mancha != null) {
            for (GeneracionVetas.Mancha m : veta.manchas()) {
                colocarIndicador(sl, m.x(), m.y(), m.z(), mancha);
            }
        }
        if (fragmento != null) {
            for (GeneracionVetas.Celda f : veta.fragmentos()) {
                colocarIndicador(sl, f.x(), f.y(), f.z(), fragmento);
            }
        }
        return true;
    }

    /** Coloca el indicador en la superficie real de esa columna, sin dejar huecos. */
    private static void colocarIndicador(ServerLevel sl, int x, int ySugerido, int z, Block bloque) {
        BlockPos base = new BlockPos(x, ySugerido, z);
        if (!sl.isLoaded(base)) return;
        int sup = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        // Si el heightmap apunta a un bloque no sustituible (agua, hielo, etc.),
        // se prueba la Y generada y un pequeño margen.
        for (int dy : new int[]{0, 1, -1, 2, -2, 3, -3}) {
            int yy = (dy == 0 ? sup : sup + dy);
            if (dy != 0 && Math.abs(yy - ySugerido) > 4) continue;
            BlockPos pos = new BlockPos(x, yy, z);
            if (!sl.isLoaded(pos)) continue;
            BlockState actual = sl.getBlockState(pos);
            if (Rocas.reemplazableEnSuperficie(id(actual))) {
                sl.setBlock(pos, bloque.defaultBlockState(), 3);
                return;
            }
        }
    }

    private static Block bloque(String id) {
        if (id == null || id.isBlank()) return null;
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? null : ForgeRegistries.BLOCKS.getValue(rl);
    }

    private static String id(BlockState state) {
        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        return key == null ? "" : key.toString();
    }
}
