package com.angel.erosionflow.cobre;

import com.angel.erosionflow.blocks.OreMineralBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Colocación real (Minecraft) de una veta ya calculada. Escribe bloques
 * normales: corona de roca anfitriona, mena con su estado de grado y los
 * indicadores superficiales (mancha y fragmento). La veta se coloca completa:
 * si alguna celda cae sobre un bloque no sustituible (bedrock, bloque técnico
 * u otra veta) se elige un desplazamiento válido dentro del chunk; nunca se
 * dejan cuerpos a medias. Los indicadores solo se escriben si la veta quedó
 * completa.
 */
public final class ColocadorMinecraft implements ColocadorVetas {
    public static final ColocadorMinecraft INSTANCIA = new ColocadorMinecraft();
    private static final int MAX_SHIFT_VERTICAL = 12;
    private static final int MAX_SHIFT_HORIZONTAL = 2;

    private ColocadorMinecraft() {}

    /** Consulta de bloque para la reubicación pura (testeable sin mundo real). */
    @FunctionalInterface
    public interface ConsultaBloque {
        String idEn(int x, int y, int z);
    }

    /**
     * Elige el desplazamiento (dx,dy,dz) válido más cercano al original para
     * que todas las celdas de la veta (mena y corona) caigan en bloques
     * sustituibles y dentro del mismo chunk. Devuelve null si ninguno vale.
     */
    public static int[] elegirDesplazamiento(GeneracionVetas.Veta veta, int baseX, int baseZ,
                                             int minY, int maxY, ConsultaBloque consulta) {
        if (veta == null || veta.menas().isEmpty() || consulta == null) return null;
        List<int[]> candidatos = new ArrayList<>();
        candidatos.add(new int[]{0, 0, 0});
        for (int k = 1; k <= MAX_SHIFT_VERTICAL; k++) {
            candidatos.add(new int[]{0, -k, 0});
            candidatos.add(new int[]{0, k, 0});
        }
        for (int dx = -MAX_SHIFT_HORIZONTAL; dx <= MAX_SHIFT_HORIZONTAL; dx++) {
            for (int dz = -MAX_SHIFT_HORIZONTAL; dz <= MAX_SHIFT_HORIZONTAL; dz++) {
                if (dx == 0 && dz == 0) continue;
                for (int k = 0; k <= 4; k++) {
                    if (k == 0) {
                        candidatos.add(new int[]{dx, 0, dz});
                    } else {
                        candidatos.add(new int[]{dx, -k, dz});
                        candidatos.add(new int[]{dx, k, dz});
                    }
                }
            }
        }
        for (int[] sh : candidatos) {
            if (desplazamientoValido(veta, sh[0], sh[1], sh[2], baseX, baseZ, minY, maxY, consulta)) {
                return sh;
            }
        }
        return null;
    }

    private static boolean desplazamientoValido(GeneracionVetas.Veta veta, int dx, int dy, int dz,
                                                int baseX, int baseZ, int minY, int maxY,
                                                ConsultaBloque consulta) {
        // Celdas de mena: dentro del chunk (con margen 1) y en bloque sustituible.
        for (GeneracionVetas.Celda c : veta.menas()) {
            int x = c.x() + dx, y = c.y() + dy, z = c.z() + dz;
            if (x < baseX + 1 || x > baseX + 14 || z < baseZ + 1 || z > baseZ + 14) return false;
            if (y < minY + 1 || y > maxY - 1) return false;
            String id = consulta.idEn(x, y, z);
            if (!Rocas.reemplazableParaVeta(id)) return false;
            if (dy > 0 && (id.endsWith("_air"))) return false;
        }
        List<GeneracionVetas.Celda> host = envolturaTrasladada(veta, dx, dy, dz, baseX, baseZ, minY);
        for (GeneracionVetas.Celda c : host) {
            int x = c.x(), y = c.y(), z = c.z();
            if (x < baseX || x > baseX + 15 || z < baseZ || z > baseZ + 15) continue;
            if (y < minY + 1 || y > maxY - 1) return false;
            String id = consulta.idEn(x, y, z);
            if (!Rocas.reemplazableParaVeta(id)) return false;
            if (dy > 0 && id.endsWith("_air")) return false;
        }
        return true;
    }

    private static List<GeneracionVetas.Celda> envolturaTrasladada(GeneracionVetas.Veta veta,
                                                                  int dx, int dy, int dz,
                                                                  int baseX, int baseZ, int minY) {
        int maxHostY = Integer.MIN_VALUE;
        for (GeneracionVetas.Celda c : veta.anfitrion()) {
            maxHostY = Math.max(maxHostY, c.y());
        }
        if (maxHostY == Integer.MIN_VALUE) {
            for (GeneracionVetas.Celda c : veta.menas()) maxHostY = Math.max(maxHostY, c.y() + 1);
        }
        maxHostY += dy;
        int superficie = maxHostY + 1;
        List<GeneracionVetas.Celda> menasDesplazadas = new ArrayList<>();
        for (GeneracionVetas.Celda c : veta.menas()) {
            menasDesplazadas.add(new GeneracionVetas.Celda(c.x() + dx, c.y() + dy, c.z() + dz, c.grado()));
        }
        Set<String> ocupado = new HashSet<>();
        for (GeneracionVetas.Celda c : menasDesplazadas) ocupado.add(c.x() + "," + c.y() + "," + c.z());
        Set<String> vistos = new HashSet<>();
        List<GeneracionVetas.Celda> out = new ArrayList<>();
        // Corona original trasladada (recortada al chunk).
        for (GeneracionVetas.Celda c : veta.anfitrion()) {
            int x = c.x() + dx, y = c.y() + dy, z = c.z() + dz;
            if (x < baseX || x > baseX + 15 || z < baseZ || z > baseZ + 15) continue;
            if (y < minY + 1 || y > maxHostY) continue;
            if (ocupado.contains(x + "," + y + "," + z)) continue;
            if (vistos.add(x + "," + y + "," + z)) out.add(new GeneracionVetas.Celda(x, y, z, null));
        }
        // Vecinos 26 que falten tras el desplazamiento (bordes del chunk).
        List<GeneracionVetas.Celda> extra = GeneracionVetas.envoltura(
                menasDesplazadas, baseX, baseZ, minY, superficie);
        for (GeneracionVetas.Celda c : extra) {
            if (ocupado.contains(c.x() + "," + c.y() + "," + c.z())) continue;
            if (vistos.add(c.x() + "," + c.y() + "," + c.z())) out.add(c);
        }
        return out;
    }

    @Override
    public ResultadoColocacion colocar(ServerLevel sl, GeneracionVetas.Veta veta) {
        if (sl == null || veta == null) return ResultadoColocacion.FALLO;
        Block anfitrion = bloque(veta.bloqueAnfitrion());
        Block mena = bloque(veta.bloqueMena());
        if (anfitrion == null || mena == null) return ResultadoColocacion.FALLO;
        int baseX = Math.floorDiv(veta.centroX(), 16) * 16;
        int baseZ = Math.floorDiv(veta.centroZ(), 16) * 16;
        int minY = sl.getMinBuildHeight();
        int maxY = sl.getMaxBuildHeight();
        int[] shift = elegirDesplazamiento(veta, baseX, baseZ, minY, maxY, (x, y, z) -> {
            if (y < minY || y >= maxY) return "minecraft:bedrock";
            BlockPos pos = new BlockPos(x, y, z);
            if (!sl.isLoaded(pos)) return "minecraft:bedrock";
            return id(sl.getBlockState(pos));
        });
        if (shift == null) return ResultadoColocacion.FALLO;
        int dx = shift[0], dy = shift[1], dz = shift[2];

        BlockState hostState = anfitrion.defaultBlockState();
        List<GeneracionVetas.Celda> host = envolturaTrasladada(veta, dx, dy, dz, baseX, baseZ, minY);
        for (GeneracionVetas.Celda c : host) {
            BlockPos pos = new BlockPos(c.x(), c.y(), c.z());
            if (!sl.isLoaded(pos)) continue;
            sl.setBlock(pos, hostState, 2);
        }

        int colocadas = 0;
        for (GeneracionVetas.Celda c : veta.menas()) {
            BlockPos pos = new BlockPos(c.x() + dx, c.y() + dy, c.z() + dz);
            BlockState ore = mena.defaultBlockState();
            if (ore.hasProperty(OreMineralBlock.GRADO)) {
                ore = ore.setValue(OreMineralBlock.GRADO, c.grado());
            }
            sl.setBlock(pos, ore, 2);
            BlockState ahora = sl.getBlockState(pos);
            if (ahora.is(mena)
                    && (!ahora.hasProperty(OreMineralBlock.GRADO)
                    || ahora.getValue(OreMineralBlock.GRADO) == c.grado())) {
                colocadas++;
            }
        }
        int total = veta.menas().size();
        boolean completo = colocadas == total && total >= 8 && total <= 15;
        return new ResultadoColocacion(completo, colocadas, total, dx, dy, dz);
    }

    @Override
    public int colocarIndicadores(ServerLevel sl, GeneracionVetas.Veta veta,
                                  ResultadoColocacion resultado) {
        if (sl == null || veta == null || resultado == null || !resultado.completo()) return 0;
        Block mancha = bloque(veta.bloqueMancha());
        Block fragmento = bloque(veta.bloqueFragmento());
        List<int[]> menas = new ArrayList<>();
        for (GeneracionVetas.Celda c : veta.menas()) {
            menas.add(new int[]{c.x() + resultado.dx(), c.y() + resultado.dy(), c.z() + resultado.dz()});
        }
        int puestos = 0;
        if (mancha != null) {
            for (GeneracionVetas.Mancha m : veta.manchas()) {
                if (colocarIndicador(sl, m.x() + resultado.dx(), m.z() + resultado.dz(), mancha, menas)) {
                    puestos++;
                }
            }
        }
        if (fragmento != null) {
            for (GeneracionVetas.Celda f : veta.fragmentos()) {
                if (colocarIndicador(sl, f.x() + resultado.dx(), f.z() + resultado.dz(), fragmento, menas)) {
                    puestos++;
                }
            }
        }
        return puestos;
    }

    /**
     * Coloca el indicador en la superficie real de esa columna, sin dejar
     * huecos y solo si el bloque indicador queda a <=12 bloques 3D de alguna
     * mena realmente colocada de su veta (nunca indicadores huérfanos).
     */
    private static boolean colocarIndicador(ServerLevel sl, int x, int z, Block bloque,
                                            List<int[]> menas) {
        int sup = sl.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
        for (int dy : new int[]{0, 1, -1, 2, -2, 3, -3}) {
            int yy = sup + dy;
            BlockPos pos = new BlockPos(x, yy, z);
            if (!sl.isLoaded(pos)) continue;
            BlockState actual = sl.getBlockState(pos);
            if (!Rocas.reemplazableEnSuperficie(id(actual))) continue;
            double best = Double.MAX_VALUE;
            for (int[] m : menas) {
                double dx = pos.getX() - m[0], ddy = pos.getY() - m[1], dz = pos.getZ() - m[2];
                double d = Math.sqrt(dx * dx + ddy * ddy + dz * dz);
                if (d < best) best = d;
            }
            if (best > 12.0) continue;
            return sl.setBlock(pos, bloque.defaultBlockState(), 2);
        }
        return false;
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
