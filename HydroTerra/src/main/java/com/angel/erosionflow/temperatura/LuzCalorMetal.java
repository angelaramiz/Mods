package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.materiales.AsociacionMaterial;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * H3-F12: luz real opcional en el mundo (desactivada por defecto). Cuando
 * {@code brillo_termico.luzMetalCaliente} está activo, coloca bloques de luz
 * técnica en un hueco de aire adyacente al metal caliente, con nivel
 * proporcional a su brillo (0..nivel máximo configurable), actualizando solo
 * cuando cambia el nivel entero y retirándolos al enfriarse, descargar el
 * chunk o apagar el servidor. No toca NBT ni añade tickers a los bloques de
 * metal.
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LuzCalorMetal {

    private static final Map<ServerLevel, Map<Long, BlockPos>> LUCES = new WeakHashMap<>();
    private static final Map<ServerLevel, Map<Long, Integer>> NIVELES = new WeakHashMap<>();
    /**
     * H3-F14 fix ronda 4: luces de transición de sólidos recién solidificados.
     * Se encienden con el mismo nivel 11 del bloque fundido en el tick de la
     * solidificación y bajan de nivel conforme se enfría el sólido, para que
     * la luz del piso no desaparezca de golpe.
     */
    private static final Map<ServerLevel, Map<Long, BlockPos>> LUCES_TRANSICION = new WeakHashMap<>();
    private static final Map<ServerLevel, Map<Long, Integer>> NIVELES_TRANSICION = new WeakHashMap<>();
    public static final int NIVEL_MAX_TRANSICION = 11;
    private static final Direction[] CANDIDATOS = {
            Direction.UP, Direction.DOWN, Direction.NORTH,
            Direction.SOUTH, Direction.EAST, Direction.WEST
    };

    private LuzCalorMetal() {}

    private static Material materialDeBloque(String id) {
        AsociacionMaterial a = Materiales.asociacionDe(id).orElse(null);
        if (a == null) return null;
        Material m = Materiales.tablaActiva().porId(a.materialId()).orElse(null);
        return m != null && m.esMetalElaborado() ? m : null;
    }

    public static void actualizar(ServerLevel sl) {
        if (!EFConfig.luzMetalActiva()) {
            if (LUCES.containsKey(sl)) apagar(sl);
            return;
        }
        int max = EFConfig.luzMetalMax();
        if (max <= 0) {
            if (LUCES.containsKey(sl)) apagar(sl);
            return;
        }
        MapaCalor mapa = MapaCalor.get(sl);
        if (mapa.tamano() == 0) {
            if (LUCES.containsKey(sl)) apagar(sl);
            return;
        }
        long ahora = sl.getGameTime();
        double vel = EFConfig.velocidadTermica();
        Map<Long, Integer> deseados = new HashMap<>();
        for (Map.Entry<Long, MapaCalor.Entrada> e : mapa.entradas().entrySet()) {
            BlockPos pos = BlockPos.of(e.getKey());
            if (!sl.isLoaded(pos)) continue;
            BlockState st = sl.getBlockState(pos);
            String id = TemperaturaMundo.idBloque(st);
            if (!CalorMetal.esBloqueMetal(id)) continue;
            Material m = materialDeBloque(id);
            if (m == null) continue;
            double t = MapaCalor.temperaturaActual(e.getValue(), ahora, vel);
            int nivel = EscalaBrilloTermico.nivelLuz(t, m, max);
            if (nivel > 0) deseados.put(e.getKey(), nivel);
        }
        Map<Long, BlockPos> puestas = LUCES.computeIfAbsent(sl, k -> new HashMap<>());
        Map<Long, Integer> niveles = NIVELES.computeIfAbsent(sl, k -> new HashMap<>());
        if (deseados.isEmpty()) {
            apagar(sl);
            return;
        }
        // Retirar luces cuyo metal ya no brilla o desapareció.
        Iterator<Map.Entry<Long, BlockPos>> it = puestas.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Long, BlockPos> l = it.next();
            if (!deseados.containsKey(l.getKey())) {
                retirarLuz(sl, l.getValue());
                it.remove();
                niveles.remove(l.getKey());
            }
        }
        for (Map.Entry<Long, Integer> d : deseados.entrySet()) {
            long clave = d.getKey();
            int nivel = d.getValue();
            BlockPos luz = puestas.get(clave);
            if (luz != null) {
                BlockState ls = sl.getBlockState(luz);
                if (!(ls.getBlock() instanceof LightBlock)) {
                    puestas.remove(clave);
                    niveles.remove(clave);
                    luz = null;
                }
            }
            if (luz == null) {
                luz = buscarHueco(sl, BlockPos.of(clave), puestas);
                if (luz == null) continue;
                puestas.put(clave, luz);
            }
            Integer anterior = niveles.get(clave);
            if (anterior != null && anterior == nivel) continue;
            BlockState estado = Blocks.LIGHT.defaultBlockState()
                    .setValue(LightBlock.LEVEL, Math.max(1, Math.min(15, nivel)));
            sl.setBlock(luz, estado, 2);
            niveles.put(clave, nivel);
        }
    }

    /** Nivel de luz (0..11) del sólido caliente; 11 en el solidus, baja con el brillo. */
    public static int nivelTransicion(double tempC, Material material) {
        return EscalaBrilloTermico.nivelLuz(tempC, material, NIVEL_MAX_TRANSICION);
    }

    /** Registra una celda recién solidificada para su luz gradual. */
    public static void registrarTransicion(ServerLevel sl, BlockPos pos) {
        if (sl == null || pos == null) return;
        LUCES_TRANSICION.computeIfAbsent(sl, k -> new HashMap<>());
        NIVELES_TRANSICION.computeIfAbsent(sl, k -> new HashMap<>());
        encenderTransicion(sl, pos);
    }

    /**
     * Actualiza las luces de sólidos recién solidificados: mismo nivel que el
     * bloque fundido (11) al solidificar y descenso gradual según
     * {@link EscalaBrilloTermico#nivelLuz}. Se llama cada tick; solo toca las
     * entradas registradas.
     */
    public static void actualizarTransicion(ServerLevel sl, long ahora) {
        Map<Long, BlockPos> puestas = LUCES_TRANSICION.get(sl);
        if (puestas == null || puestas.isEmpty()) return;
        MapaCalor mapa = MapaCalor.get(sl);
        double vel = EFConfig.velocidadTermica();
        Map<Long, Integer> niveles = NIVELES_TRANSICION.computeIfAbsent(sl, k -> new HashMap<>());
        java.util.Iterator<Map.Entry<Long, BlockPos>> itL = puestas.entrySet().iterator();
        while (itL.hasNext()) {
            Map.Entry<Long, BlockPos> e = itL.next();
            long clave = e.getKey();
            BlockPos metal = BlockPos.of(clave);
            MapaCalor.Entrada dato = mapa.entradas().get(clave);
            if (dato == null || !sl.isLoaded(metal)) {
                retirarLuz(sl, e.getValue());
                itL.remove();
                niveles.remove(clave);
                continue;
            }
            BlockState st = sl.getBlockState(metal);
            String id = TemperaturaMundo.idBloque(st);
            if (!CalorMetal.esBloqueMetal(id)) {
                retirarLuz(sl, e.getValue());
                itL.remove();
                niveles.remove(clave);
                continue;
            }
            Material m = materialDeBloque(id);
            if (m == null) {
                retirarLuz(sl, e.getValue());
                itL.remove();
                niveles.remove(clave);
                continue;
            }
            double t = MapaCalor.temperaturaActual(dato, ahora, vel);
            int nivel = nivelTransicion(t, m);
            BlockPos luz = e.getValue();
            // La fuente colocada sobre el bloque está un paso más lejos del
            // piso que el bloque fundido original: +1 de nivel compensa esa
            // distancia para que el piso no dé un salto al solidificar.
            if (nivel > 0 && luz.getY() > metal.getY()) nivel = Math.min(15, nivel + 2);
            if (nivel <= 0) {
                retirarLuz(sl, e.getValue());
                itL.remove();
                niveles.remove(clave);
                continue;
            }
            BlockState ls = sl.getBlockState(luz);
            if (!(ls.getBlock() instanceof LightBlock)) {
                itL.remove();
                niveles.remove(clave);
                continue;
            }
            Integer anterior = niveles.get(clave);
            if (anterior != null && anterior == nivel) continue;
            sl.setBlock(luz, Blocks.LIGHT.defaultBlockState()
                    .setValue(LightBlock.LEVEL, Math.max(1, Math.min(15, nivel))), 2);
            niveles.put(clave, nivel);
        }
    }

    /** Coloca la luz inicial de una posición recién solidificada (mismo tick). */
    public static void encenderTransicion(ServerLevel sl, BlockPos metal) {
        if (sl == null || metal == null) return;
        long clave = metal.asLong();
        Map<Long, BlockPos> puestas = LUCES_TRANSICION.computeIfAbsent(sl, k -> new HashMap<>());
        Map<Long, Integer> niveles = NIVELES_TRANSICION.computeIfAbsent(sl, k -> new HashMap<>());
        if (puestas.containsKey(clave)) return;
        MapaCalor.Entrada dato = MapaCalor.get(sl).entradas().get(clave);
        if (dato == null) return;
        String id = TemperaturaMundo.idBloque(sl.getBlockState(metal));
        Material m = materialDeBloque(id);
        if (m == null) return;
        double t = MapaCalor.temperaturaActual(dato, sl.getGameTime(), EFConfig.velocidadTermica());
        int nivel = nivelTransicion(t, m);
        if (nivel <= 0) return;
        BlockPos luz = buscarHueco(sl, metal, puestas);
        if (luz == null) return;
        if (luz.getY() > metal.getY()) nivel = Math.min(15, nivel + 2);
        sl.setBlock(luz, Blocks.LIGHT.defaultBlockState()
                .setValue(LightBlock.LEVEL, Math.max(1, Math.min(15, nivel))), 2);
        puestas.put(clave, luz);
        niveles.put(clave, nivel);
    }

    private static void apagarTransicion(ServerLevel sl) {
        Map<Long, BlockPos> puestas = LUCES_TRANSICION.remove(sl);
        NIVELES_TRANSICION.remove(sl);
        if (puestas == null) return;
        for (BlockPos p : puestas.values()) retirarLuz(sl, p);
    }

    private static BlockPos buscarHueco(ServerLevel sl, BlockPos metal, Map<Long, BlockPos> puestas) {
        for (Direction dir : CANDIDATOS) {
            BlockPos cand = metal.relative(dir);
            if (!sl.isLoaded(cand)) continue;
            if (puestas.containsValue(cand)) continue;
            BlockState st = sl.getBlockState(cand);
            if (st.isAir() || st.canBeReplaced()) return cand;
        }
        return null;
    }

    private static void retirarLuz(ServerLevel sl, BlockPos pos) {
        if (pos == null || !sl.isLoaded(pos)) return;
        if (sl.getBlockState(pos).getBlock() instanceof LightBlock) {
            sl.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    public static void apagar(ServerLevel sl) {
        Map<Long, BlockPos> puestas = LUCES.remove(sl);
        NIVELES.remove(sl);
        if (puestas != null) {
            for (BlockPos p : puestas.values()) retirarLuz(sl, p);
        }
        apagarTransicion(sl);
    }

    public static void quitarChunk(ServerLevel sl, ChunkPos cp) {
        Map<Long, BlockPos> puestas = LUCES.get(sl);
        // H3-F14 fix ronda 4: quitar también luces de transición del chunk.
        Map<Long, BlockPos> trans = LUCES_TRANSICION.get(sl);
        if (trans != null && !trans.isEmpty()) {
            Map<Long, Integer> nivT = NIVELES_TRANSICION.get(sl);
            java.util.Iterator<Map.Entry<Long, BlockPos>> itT = trans.entrySet().iterator();
            while (itT.hasNext()) {
                Map.Entry<Long, BlockPos> e = itT.next();
                BlockPos metal = BlockPos.of(e.getKey());
                BlockPos luz = e.getValue();
                boolean mismoChunk = (metal.getX() >> 4) == cp.x && (metal.getZ() >> 4) == cp.z
                        || (luz.getX() >> 4) == cp.x && (luz.getZ() >> 4) == cp.z;
                if (mismoChunk) {
                    retirarLuz(sl, luz);
                    itT.remove();
                    if (nivT != null) nivT.remove(e.getKey());
                }
            }
        }
        if (puestas == null || puestas.isEmpty()) return;
        Map<Long, Integer> niveles = NIVELES.get(sl);
        Iterator<Map.Entry<Long, BlockPos>> it = puestas.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Long, BlockPos> e = it.next();
            BlockPos metal = BlockPos.of(e.getKey());
            BlockPos luz = e.getValue();
            boolean mismoChunk = (metal.getX() >> 4) == cp.x && (metal.getZ() >> 4) == cp.z
                    || (luz.getX() >> 4) == cp.x && (luz.getZ() >> 4) == cp.z;
            if (mismoChunk) {
                retirarLuz(sl, luz);
                it.remove();
                if (niveles != null) niveles.remove(e.getKey());
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        for (ServerLevel sl : event.getServer().getAllLevels()) apagar(sl);
    }
}
