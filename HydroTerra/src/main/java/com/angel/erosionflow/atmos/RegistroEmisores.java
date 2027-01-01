package com.angel.erosionflow.atmos;

import com.angel.erosionflow.blocks.EFBlocks;
import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.multiblock.CrucibleBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldBoilerBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldCokeOvenBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldSmelterBlockEntity;
import com.angel.erosionflow.temperatura.AireForzado;
import com.angel.erosionflow.temperatura.FuentesCalor;
import com.angel.erosionflow.temperatura.TemperaturaMundo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Registro de emisores activos (H6-F1). Solo los emisores encendidos o
 * procesando se guardan en el registro activo; los apagados no se procesan
 * cada paso. Se registran al encenderse (evento de cambio de bloque o
 * aviso de la máquina), se retiran al apagarse, romperse o descargarse el
 * chunk y se restauran al cargar el chunk (un único escaneo de block
 * entities al cargar).
 */
public final class RegistroEmisores {
    private RegistroEmisores() {}

    /** Registro puro de posiciones activas por chunk (testeable sin mundo). */
    public static final class RegistroActivos {
        private final Map<Long, Set<Long>> porChunk = new HashMap<>();

        public boolean registrar(ChunkPos chunk, BlockPos pos) {
            return porChunk.computeIfAbsent(chunk.toLong(), k -> new HashSet<>()).add(pos.asLong());
        }

        public boolean retirar(ChunkPos chunk, BlockPos pos) {
            Set<Long> set = porChunk.get(chunk.toLong());
            if (set == null) return false;
            boolean quitado = set.remove(pos.asLong());
            if (set.isEmpty()) porChunk.remove(chunk.toLong());
            return quitado;
        }

        public int limpiarChunk(ChunkPos chunk) {
            Set<Long> set = porChunk.remove(chunk.toLong());
            return set == null ? 0 : set.size();
        }

        public boolean contiene(ChunkPos chunk, BlockPos pos) {
            Set<Long> set = porChunk.get(chunk.toLong());
            return set != null && set.contains(pos.asLong());
        }

        public List<BlockPos> activosEnChunk(ChunkPos chunk) {
            Set<Long> set = porChunk.get(chunk.toLong());
            if (set == null || set.isEmpty()) return Collections.emptyList();
            List<BlockPos> out = new ArrayList<>(set.size());
            for (long l : set) out.add(BlockPos.of(l));
            return out;
        }

        public boolean tieneActivos(ChunkPos chunk) {
            Set<Long> set = porChunk.get(chunk.toLong());
            return set != null && !set.isEmpty();
        }

        public int total() {
            int n = 0;
            for (Set<Long> s : porChunk.values()) n += s.size();
            return n;
        }

        public int chunksConActivos() {
            return porChunk.size();
        }

        public void limpiar() {
            porChunk.clear();
        }
    }

    /** Un emisor activo con su tasa por segundo ya calculada. */
    public record EmisorActivo(BlockPos pos, Emisiones.Tasa tasa) {}

    private static final class Estado {
        final RegistroActivos activos = new RegistroActivos();
        final Set<Long> chunksEstaticos = new HashSet<>();
    }

    private static final Map<ServerLevel, Estado> ESTADOS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private static Estado estado(ServerLevel level) {
        synchronized (ESTADOS) {
            return ESTADOS.computeIfAbsent(level, k -> new Estado());
        }
    }

    private static double escala() {
        return ApiEmisiones.escala();
    }

    // ------------------------------------------------------------------
    // Registro / retiro
    // ------------------------------------------------------------------

    public static boolean esPotencialEmisor(BlockEntity be) {
        if (be == null) return false;
        if (be instanceof AbstractFurnaceBlockEntity) return true;
        if (be instanceof ScaffoldBoilerBlockEntity || be instanceof ScaffoldSmelterBlockEntity
                || be instanceof ScaffoldCokeOvenBlockEntity || be instanceof CrucibleBlockEntity) {
            return true;
        }
        return be.getBlockState().getBlock() instanceof CampfireBlock;
    }

    public static boolean estaActivo(BlockEntity be) {
        if (be == null) return false;
        BlockState st = be.getBlockState();
        if (be instanceof AbstractFurnaceBlockEntity) {
            return st.hasProperty(BlockStateProperties.LIT) && st.getValue(BlockStateProperties.LIT);
        }
        if (be instanceof ScaffoldBoilerBlockEntity b) return b.isBurning();
        if (be instanceof ScaffoldSmelterBlockEntity s) return s.isRunning();
        if (be instanceof ScaffoldCokeOvenBlockEntity c) return c.isRunning();
        if (be instanceof CrucibleBlockEntity c) {
            return c.combustibleRestante() > 0 && !c.combustibleId().isEmpty();
        }
        if (st.getBlock() instanceof CampfireBlock) {
            return st.hasProperty(CampfireBlock.LIT) && st.getValue(CampfireBlock.LIT);
        }
        return false;
    }

    /** Registra un emisor si está encendido; si no, lo retira. */
    public static void actualizar(ServerLevel level, BlockPos pos) {
        if (level == null || pos == null) return;
        BlockEntity be = level.getBlockEntity(pos);
        ChunkPos cp = new ChunkPos(pos);
        if (esPotencialEmisor(be) && estaActivo(be)) {
            estado(level).activos.registrar(cp, pos);
        } else {
            estado(level).activos.retirar(cp, pos);
        }
        marcarSiEstatica(level, pos, level.getBlockState(pos));
    }

    public static void retirar(ServerLevel level, BlockPos pos) {
        if (level == null || pos == null) return;
        estado(level).activos.retirar(new ChunkPos(pos), pos);
    }

    public static void limpiarChunk(ServerLevel level, ChunkPos pos) {
        if (level == null || pos == null) return;
        Estado e = estado(level);
        e.activos.limpiarChunk(pos);
        e.chunksEstaticos.remove(pos.toLong());
    }

    /** Restaura los emisores activos de un chunk recién cargado (un escaneo). */
    public static void alCargarChunk(ServerLevel level, LevelChunk chunk) {
        if (level == null || chunk == null) return;
        for (BlockEntity be : chunk.getBlockEntities().values()) {
            if (esPotencialEmisor(be) && estaActivo(be)) {
                estado(level).activos.registrar(chunk.getPos(), be.getBlockPos());
            }
        }
    }

    public static void limpiarNivel(ServerLevel level) {
        Estado e = ESTADOS.get(level);
        if (e != null) {
            e.activos.limpiar();
            e.chunksEstaticos.clear();
        }
    }

    public static int totalActivos(ServerLevel level) {
        Estado e = ESTADOS.get(level);
        return e == null ? 0 : e.activos.total();
    }

    public static int emisoresEnChunk(ServerLevel level, ChunkPos pos) {
        Estado e = ESTADOS.get(level);
        return e == null ? 0 : e.activos.activosEnChunk(pos).size();
    }

    public static boolean tieneActivos(ServerLevel level, ChunkPos pos) {
        Estado e = ESTADOS.get(level);
        return e != null && e.activos.tieneActivos(pos);
    }

    // ------------------------------------------------------------------
    // Fuentes estáticas (fuego, magma, composteras)
    // ------------------------------------------------------------------

    public static void marcarEstatico(ServerLevel level, ChunkPos pos) {
        estado(level).chunksEstaticos.add(pos.toLong());
    }

    public static boolean esChunkEstatico(ServerLevel level, ChunkPos pos) {
        Estado e = ESTADOS.get(level);
        return e != null && e.chunksEstaticos.contains(pos.toLong());
    }

    public static void marcarSiEstatica(ServerLevel level, BlockPos pos, BlockState state) {
        if (level == null || state == null) return;
        if (state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE) || state.is(Blocks.MAGMA_BLOCK)
                || state.getBlock() instanceof net.minecraft.world.level.block.ComposterBlock
                || state.getBlock() instanceof net.minecraft.world.level.block.BaseFireBlock) {
            estado(level).chunksEstaticos.add(new ChunkPos(pos).toLong());
        }
    }

    // ------------------------------------------------------------------
    // Cálculo de tasas
    // ------------------------------------------------------------------

    /** Tasas activas de un chunk (solo emisores registrados y encendidos). */
    public static List<EmisorActivo> emisoresActivosEnChunk(ServerLevel level, ChunkPos chunk) {
        Estado e = ESTADOS.get(level);
        if (e == null) return Collections.emptyList();
        List<BlockPos> posiciones = e.activos.activosEnChunk(chunk);
        if (posiciones.isEmpty()) return Collections.emptyList();
        long ahora = level.getGameTime();
        List<EmisorActivo> out = new ArrayList<>(posiciones.size());
        for (BlockPos pos : posiciones) {
            BlockEntity be = level.getBlockEntity(pos);
            if (!esPotencialEmisor(be) || !estaActivo(be)) {
                e.activos.retirar(chunk, pos);
                continue;
            }
            Emisiones.Tasa tasa = tasaDe(level, be, ahora);
            if (!tasa.vacia()) out.add(new EmisorActivo(pos, tasa));
        }
        return out;
    }

    /** Suma de emisiones activas del chunk (sin chimeneas; H6-F3 añade el reparto). */
    public static Emisiones.Tasa tasaDeChunk(ServerLevel level, ChunkPos chunk) {
        Emisiones.Tasa total = Emisiones.Tasa.VACIA;
        for (EmisorActivo a : emisoresActivosEnChunk(level, chunk)) total = total.mas(a.tasa());
        return total;
    }

    /** Tasa instantánea de un emisor en una posición (para Jade y comandos). */
    public static Emisiones.Tasa tasaActual(ServerLevel level, BlockPos pos) {
        if (level == null || pos == null) return Emisiones.Tasa.VACIA;
        BlockEntity be = level.getBlockEntity(pos);
        if (!esPotencialEmisor(be) || !estaActivo(be)) return Emisiones.Tasa.VACIA;
        return tasaDe(level, be, level.getGameTime());
    }

    /** Cálculo puro-ish (solo lee mundo) de la tasa de un emisor activo. */
    public static Emisiones.Tasa tasaDe(ServerLevel sl, BlockEntity be, long ahora) {
        if (be == null || !estaActivo(be)) return Emisiones.Tasa.VACIA;
        double escala = escala();
        if (escala <= 0.0) return Emisiones.Tasa.VACIA;
        BlockPos pos = be.getBlockPos();
        BlockState st = be.getBlockState();
        Emisiones.Tasa tasa = Emisiones.Tasa.VACIA;

        if (be instanceof AbstractFurnaceBlockEntity furnace) {
            boolean blast = st.is(Blocks.BLAST_FURNACE);
            boolean smoker = st.is(Blocks.SMOKER);
            boolean forzado = blast || AireForzado.enVecindad(sl, pos, ahora);
            ItemStack stack = furnace.getItem(1);
            String path = stack.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
            Emisiones.Perfil perfil = Emisiones.perfilDeFuel(path);
            if (perfil == null) {
                perfil = blast ? Emisiones.Perfil.CARBON_MINERAL : Emisiones.Perfil.CARBON_MINERAL;
                path = "coal";
            }
            double nominal = FuentesCalor.maxParaCombustible(path, forzado);
            if (nominal <= 21.0) nominal = blast ? 1350.0 : (smoker ? 700.0 : 1000.0);
            double temp = Math.max(TemperaturaMundo.getTemperatura(sl, pos, ahora), nominal);
            Emisiones.TipoEmisor tipo = blast ? Emisiones.TipoEmisor.ALTO_HORNO
                    : (smoker ? Emisiones.TipoEmisor.AHUMADOR : Emisiones.TipoEmisor.HORNO);
            tasa = Emisiones.paraTipo(tipo, perfil, temp, forzado);
        } else if (be instanceof ScaffoldBoilerBlockEntity boiler) {
            String id = boiler.combustibleId();
            if (id.isEmpty()) id = "coal";
            Emisiones.Perfil perfil = Emisiones.perfilDeFuel(id);
            if (perfil == null) perfil = Emisiones.Perfil.CARBON_MINERAL;
            boolean forzado = AireForzado.enVecindad(sl, pos, ahora);
            double nominal = FuentesCalor.maxParaCombustible(id, forzado);
            if (nominal <= 21.0) nominal = 1200.0;
            double temp = Math.max(TemperaturaMundo.getTemperatura(sl, pos, ahora), nominal);
            tasa = Emisiones.paraTipo(Emisiones.TipoEmisor.CALDERA, perfil, temp, forzado);
        } else if (be instanceof ScaffoldSmelterBlockEntity smelter) {
            String id = smelter.ultimoCombustibleId();
            Emisiones.Perfil perfil = Emisiones.perfilDeFuel(id);
            if (perfil == null) perfil = Emisiones.perfilPorTier(smelter.ultimoCombustibleTier());
            if (perfil != null && perfil != Emisiones.Perfil.NINGUNO) {
                boolean forzado = AireForzado.enVecindad(sl, pos, ahora);
                double nominal = FuentesCalor.maxParaCombustible(
                        id == null || id.isEmpty() ? "coal" : id, forzado);
                if (nominal <= 21.0) nominal = 1000.0;
                double temp = Math.max(TemperaturaMundo.getTemperatura(sl, pos, ahora), nominal);
                tasa = Emisiones.paraTipo(Emisiones.TipoEmisor.FUNDIDORA, perfil, temp, forzado);
            }
        } else if (be instanceof ScaffoldCokeOvenBlockEntity) {
            double temp = Math.max(TemperaturaMundo.getTemperatura(sl, pos, ahora), 900.0);
            tasa = Emisiones.paraCoqueria(temp);
        } else if (be instanceof CrucibleBlockEntity crucible) {
            String id = crucible.combustibleId();
            Emisiones.Perfil perfil = Emisiones.perfilDeFuel(id);
            if (perfil != null && perfil != Emisiones.Perfil.NINGUNO) {
                boolean forzado = AireForzado.enVecindad(sl, pos, ahora);
                double nominal = FuentesCalor.maxParaCombustible(id, forzado);
                if (nominal <= 21.0) nominal = 1000.0;
                double temp = Math.max(TemperaturaMundo.getTemperatura(sl, pos, ahora), nominal);
                tasa = Emisiones.paraTipo(Emisiones.TipoEmisor.CRISOL, perfil, temp, forzado);
            }
        } else if (st.getBlock() instanceof CampfireBlock) {
            boolean almas = st.is(Blocks.SOUL_CAMPFIRE);
            tasa = Emisiones.paraFogata(almas);
        }
        if (tasa.vacia() || escala == 1.0) return tasa;
        return tasa.escalar(escala);
    }

    /** Tasa agregada de todos los emisores activos de todos los chunks (métricas). */
    public static int totalEmisoresRegistrados(ServerLevel level) {
        return totalActivos(level);
    }
}
