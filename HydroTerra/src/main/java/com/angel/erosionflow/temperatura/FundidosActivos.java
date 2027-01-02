package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.MoltenMetalBlock;
import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.multiblock.MoltenMetalBlockEntity;
import com.angel.erosionflow.oxidacion.Oxidacion;
import com.angel.erosionflow.oxidacion.OxidacionMundo;
import com.angel.erosionflow.oxidacion.OxidacionTermica;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * H3-F15/F16/F19: registro disperso y motor de celdas activas de metal
 * fundido. Cada celda es un {@link MoltenMetalBlockEntity} con un entero de
 * 0..81 pepitas, material y temperatura. Solo se procesan las celdas de este
 * registro; una celda vacía o solidificada sale del registro y no conserva
 * datos activos.
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class FundidosActivos {
    private FundidosActivos() {}

    /** Celdas activas y despiertas por nivel (solo bloques con metal líquido). */
    private static final class Registro {
        final Set<BlockPos> activas = new LinkedHashSet<>();
        final Set<BlockPos> despiertas = new HashSet<>();
        final Deque<BlockPos> cola = new ArrayDeque<>();
        final Set<BlockPos> enCola = new HashSet<>();
        final Map<Long, Integer> porChunk = new HashMap<>();
        long procesadasUltimoTick = 0;
        int inicioRotacion = 0;
    }

    private static long chunkKey(BlockPos pos) {
        return ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
    }

    private static void agregarActiva(Registro r, BlockPos clave) {
        if (r.activas.add(clave)) {
            r.porChunk.merge(chunkKey(clave), 1, Integer::sum);
        }
    }

    private static void quitarActiva(Registro r, BlockPos clave) {
        if (r.activas.remove(clave)) {
            long k = chunkKey(clave);
            Integer v = r.porChunk.get(k);
            if (v == null || v <= 1) r.porChunk.remove(k);
            else r.porChunk.put(k, v - 1);
        }
        r.despiertas.remove(clave);
        r.enCola.remove(clave);
    }

    /** H3-F19: ayuda pura de planificación por presupuesto (índices del lote). */
    public static int[] lotePresupuestado(int total, int inicio, int presupuesto) {
        if (total <= 0) return new int[0];
        int n = Math.min(Math.max(1, presupuesto), total);
        int[] out = new int[n];
        int ini = Math.floorMod(inicio, total);
        for (int k = 0; k < n; k++) out[k] = (ini + k) % total;
        return out;
    }

    /** H3-F19: ¿cabe una celda nueva en el chunk con el tope dado? */
    public static boolean cabeEnChunk(int celdasActualesChunk, int maximoPorChunk) {
        return celdasActualesChunk < Math.max(1, maximoPorChunk);
    }

    public static int celdasPorChunk(ServerLevel sl, BlockPos pos) {
        Registro r = REGISTROS.get(sl);
        if (r == null) return 0;
        synchronized (r) {
            return r.porChunk.getOrDefault(chunkKey(pos), 0);
        }
    }

    public static int maxCeldasPorChunk() {
        try {
            return Math.max(1, EFConfig.METAL_MAX_CELDAS_POR_CHUNK.get());
        } catch (RuntimeException | LinkageError sinConfig) {
            return 128;
        }
    }

    public static int maxCeldasPorTick() {
        try {
            return Math.max(1, EFConfig.METAL_CELDAS_POR_TICK.get());
        } catch (RuntimeException | LinkageError sinConfig) {
            return 128;
        }
    }

    private static final Map<ServerLevel, Registro> REGISTROS =
            Collections.synchronizedMap(new WeakHashMap<>());
    /** Niveles donde hubo al menos una solidificación en el tick actual. */
    private static final Set<ServerLevel> SOLIDIFICADOS =
            Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    /**
     * v0.2.2: niveles cuyo snapshot de celdas líquidas (pepitas) cambió y debe
     * reenviarse al final del tick, ya con los datos definitivos. Antes cada
     * celda nueva disparaba un MetalSync inmediato desde onPlace con la
     * inicialización por defecto (81 pepitas) antes de fijar su cuenta real:
     * el cliente dibujaba una torre/cubo fantasma de 81 durante un ciclo.
     */
    private static final Set<ServerLevel> CAMBIO_PENDIENTE =
            Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    /** Semilla de inicialización para la celda que onPlace registra al colocar. */
    private record SemillaCelda(String materialId, int pepitas, double tempC) {}
    private static final ThreadLocal<SemillaCelda> SEMILLA = new ThreadLocal<>();

    private static void marcarCambio(ServerLevel sl) {
        if (sl != null) CAMBIO_PENDIENTE.add(sl);
    }

    /** true si hubo cambios de masa/forma desde la última consulta (para MetalSync). */
    public static boolean consumirCambio(ServerLevel sl) {
        return sl != null && CAMBIO_PENDIENTE.remove(sl);
    }

    private static volatile long msUltimoTick = 0;
    private static volatile long celdasProcesadas = 0;
    private static volatile long ticksProcesados = 0;
    private static volatile int maxPresupuestoUsado = 0;

    private static Registro reg(ServerLevel sl) {
        return REGISTROS.computeIfAbsent(sl, k -> new Registro());
    }

    // ---------------------------------------------------------------
    // Registro / consulta
    // ---------------------------------------------------------------

    private static MoltenMetalBlockEntity be(ServerLevel sl, BlockPos pos) {
        BlockEntity b = sl.getBlockEntity(pos);
        if (b instanceof MoltenMetalBlockEntity m) return m;
        return null;
    }

    private static MoltenMetalBlockEntity crearSiFalta(ServerLevel sl, BlockPos pos, BlockState st) {
        MoltenMetalBlockEntity m = be(sl, pos);
        if (m != null) return m;
        if (!(st.getBlock() instanceof MoltenMetalBlock)) return null;
        m = new MoltenMetalBlockEntity(pos, st);
        sl.setBlockEntity(m);
        return m;
    }

    /**
     * Registra una celda recién colocada. Si no tiene datos (colocación nueva
     * o mundo viejo con blockstate level), los inicializa a partir del nivel
     * legado: level 0 = 81 pepitas, level 1..15 = 1..8 pepitas.
     */
    public static void registrar(ServerLevel sl, BlockPos pos, String materialId) {
        if (sl == null || pos == null) return;
        BlockState st = sl.getBlockState(pos);
        if (!(st.getBlock() instanceof MoltenMetalBlock)) return;
        MoltenMetalBlockEntity m = crearSiFalta(sl, pos, st);
        if (m == null) return;
        Material mat = Materiales.tablaActiva().porId(materialId).orElse(null);
        if (mat == null || !mat.esMetalElaborado()) return;
        if (!m.tieneDatosActivos()) {
            // v0.2.2: si venimos de colocarCelda, la semilla trae la cuenta y
            // temperatura reales; nunca se inicializa con 81/1688 por defecto
            // una celda que va a nacer con 1 pepita.
            SemillaCelda semilla = SEMILLA.get();
            int pepitas;
            double t0;
            if (semilla != null && semilla.materialId() != null && semilla.materialId().equals(materialId)) {
                pepitas = Math.max(1, Math.min(MetalPepitas.PEPITAS_BLOQUE, semilla.pepitas()));
                t0 = Double.isFinite(semilla.tempC()) ? semilla.tempC() : ModeloTemperatura.AMBIENTE_C;
            } else {
                pepitas = st.hasProperty(LiquidBlock.LEVEL)
                        ? MetalPepitas.pepitasDesdeNivelLegado(st.getValue(LiquidBlock.LEVEL))
                        : MetalPepitas.PEPITAS_BLOQUE;
                t0 = MetalFundido.temperaturaInicial(mat);
            }
            m.fijar(pepitas, t0, sl.getGameTime());
        }
        Registro r = reg(sl);
        BlockPos clave = pos.immutable();
        synchronized (r) {
            agregarActiva(r, clave);
            r.despiertas.add(clave);
            if (r.enCola.add(clave)) r.cola.add(clave);
        }
        // v0.2.2: sin envío inmediato aquí; el snapshot coherente sale al final
        // del tick desde TemperaturaEventos (ver marcarCambio/consumirCambio).
        marcarCambio(sl);
        FuegoMetal.ignitar(sl, pos);
    }

    /**
     * H3-F15/F20 fix ronda 1: datos mínimos para considerar cargable una
     * celda, sin tocar el nivel ni consultar BlockState. Se usa al cargar
     * desde NBT (durante la deserialización del chunk, cuando el chunk aún no
     * está en el mapa y cualquier {@code level.getBlockState} recursaría en
     * la carga del chunk y colgaría el servidor por watchdog).
     */
    public static boolean celdaCargable(String materialId, int pepitas) {
        return pepitas > 0 && materialId != null && !materialId.isEmpty();
    }

    /**
     * Registra una celda ya cargada de NBT (sin reiniciar temperatura ni
     * cuenta). No consulta el nivel: la celda ya trae sus datos del
     * constructor/NBT ({@link MoltenMetalBlockEntity#materialId()} y pepitas).
     * Es idempotente: llamarla desde {@code setLevel} y otra vez desde
     * {@link #onChunkLoad} no duplica el registro ni la cola. La validación
     * del bloque en el mundo se hace luego en {@link #tick}, ya con el chunk
     * cargado.
     */
    public static void registrarCargada(ServerLevel sl, BlockPos pos, MoltenMetalBlockEntity m) {
        if (sl == null || pos == null || m == null) return;
        if (!celdaCargable(m.materialId(), m.pepitas())) return;
        Registro r = reg(sl);
        BlockPos clave = pos.immutable();
        synchronized (r) {
            agregarActiva(r, clave);
            r.despiertas.add(clave);
            if (r.enCola.add(clave)) r.cola.add(clave);
        }
    }

    /**
     * Coloca una celda con una cuenta y temperatura explícitas (motor finito).
     * v0.2.2: la semilla viaja a {@link #registrar} durante onPlace para que
     * la BlockEntity nazca ya con la masa/temperatura reales (nunca 81/1688
     * transitorios) y el snapshot al cliente se difiere al final del tick.
     */
    public static MoltenMetalBlockEntity colocarCelda(ServerLevel sl, BlockPos pos, String materialId,
                                                       int pepitas, double tempC) {
        if (sl == null || pos == null || pepitas <= 0) return null;
        Block bloque = EFFluidsBloque(materialId);
        if (bloque == null) return null;
        int p = Math.min(MetalPepitas.PEPITAS_BLOQUE, pepitas);
        double t = Double.isFinite(tempC) ? tempC : ModeloTemperatura.AMBIENTE_C;
        BlockState estado = bloque.defaultBlockState();
        SEMILLA.set(new SemillaCelda(materialId, p, t));
        try {
            sl.setBlock(pos, estado, Block.UPDATE_CLIENTS);
        } finally {
            SEMILLA.remove();
        }
        MoltenMetalBlockEntity m = crearSiFalta(sl, pos, estado);
        if (m == null) return null;
        // Reafirma los datos reales por si onPlace no corrió (mismo bloque ya
        // presente): el valor definitivo queda fijado antes de cualquier sync.
        m.fijar(p, t, sl.getGameTime());
        Registro r = reg(sl);
        BlockPos clave = pos.immutable();
        synchronized (r) {
            agregarActiva(r, clave);
            despertar(r, clave);
            r.despiertas.add(clave);
            if (r.enCola.add(clave)) r.cola.add(clave);
        }
        marcarCambio(sl);
        FuegoMetal.ignitar(sl, pos);
        return m;
    }

    private static Block EFFluidsBloque(String materialId) {
        var b = com.angel.erosionflow.registry.EFFluids.bloqueFundido(materialId);
        return b;
    }

    public static void despertar(ServerLevel sl, BlockPos pos) {
        if (sl == null || pos == null) return;
        Registro r = REGISTROS.get(sl);
        if (r == null) return;
        BlockPos clave = pos.immutable();
        despertar(r, clave);
    }

    private static void despertar(Registro r, BlockPos clave) {
        if (!r.activas.contains(clave)) return;
        r.despiertas.add(clave);
        if (r.enCola.add(clave)) r.cola.add(clave);
    }

    public static void despertarVecinos(ServerLevel sl, BlockPos pos) {
        if (sl == null || pos == null) return;
        Registro r = REGISTROS.get(sl);
        if (r == null || r.activas.isEmpty()) return;
        despertar(sl, pos);
        for (Direction d : Direction.values()) despertar(sl, pos.relative(d));
    }

    public static void dormir(ServerLevel sl, BlockPos pos) {
        Registro r = REGISTROS.get(sl);
        if (r == null) return;
        r.despiertas.remove(pos);
    }

    public static boolean estaDespierta(ServerLevel sl, BlockPos pos) {
        Registro r = REGISTROS.get(sl);
        return r != null && r.despiertas.contains(pos);
    }

    public static int dormidas(ServerLevel sl) {
        Registro r = REGISTROS.get(sl);
        if (r == null) return 0;
        synchronized (r) {
            return Math.max(0, r.activas.size() - r.despiertas.size());
        }
    }

    public static int despiertas(ServerLevel sl) {
        Registro r = REGISTROS.get(sl);
        if (r == null) return 0;
        synchronized (r) {
            return r.despiertas.size();
        }
    }

    public static int activos(ServerLevel sl) {
        Registro r = REGISTROS.get(sl);
        if (r == null) return 0;
        synchronized (r) {
            return r.activas.size();
        }
    }

    public static int totalActivos() {
        int n = 0;
        for (Registro r : new ArrayList<>(REGISTROS.values())) {
            synchronized (r) {
                n += r.activas.size();
            }
        }
        return n;
    }

    /** Temperaturas actuales de las celdas activas (copia para sincronizar/Jade). */
    public static Map<BlockPos, Double> temperaturas(ServerLevel sl) {
        Registro r = REGISTROS.get(sl);
        if (r == null || r.activas.isEmpty()) return Map.of();
        Map<BlockPos, Double> out = new HashMap<>();
        List<BlockPos> copia;
        synchronized (r) {
            copia = new ArrayList<>(r.activas);
        }
        for (BlockPos p : copia) {
            if (!sl.isLoaded(p)) continue;
            MoltenMetalBlockEntity m = be(sl, p);
            if (m != null && m.tieneDatosActivos()) out.put(p, m.tempC());
        }
        return out;
    }

    public static double temperatura(ServerLevel sl, BlockPos pos) {
        MoltenMetalBlockEntity m = be(sl, pos);
        return m == null || !m.tieneDatosActivos() ? ModeloTemperatura.AMBIENTE_C : m.tempC();
    }

    public static int pepitas(ServerLevel sl, BlockPos pos) {
        MoltenMetalBlockEntity m = be(sl, pos);
        return m == null || !m.tieneDatosActivos() ? 0 : m.pepitas();
    }

    /** Copia de las celdas activas para sincronización cliente (render 3×3×9). */
    public record CeldaVista(BlockPos pos, String materialId, int pepitas, double tempC) {}

    public static List<CeldaVista> vista(ServerLevel sl) {
        Registro r = REGISTROS.get(sl);
        if (r == null || r.activas.isEmpty()) return List.of();
        List<BlockPos> copia;
        synchronized (r) {
            copia = new ArrayList<>(r.activas);
        }
        List<CeldaVista> out = new ArrayList<>(copia.size());
        for (BlockPos p : copia) {
            if (!sl.isLoaded(p)) continue;
            MoltenMetalBlockEntity m = be(sl, p);
            if (m == null || !m.tieneDatosActivos()) continue;
            out.add(new CeldaVista(p, m.materialId(), m.pepitas(), m.tempC()));
        }
        return out;
    }

    /** Fija la temperatura de una celda activa (comando/mezcla); la registra si falta. */
    public static double fijarTemperatura(ServerLevel sl, BlockPos pos, double tempC) {
        double t = Double.isFinite(tempC) ? Math.max(ModeloTemperatura.AMBIENTE_C, tempC)
                : ModeloTemperatura.AMBIENTE_C;
        BlockState st = sl.getBlockState(pos);
        if (st.getBlock() instanceof MoltenMetalBlock molido) {
            if (be(sl, pos) == null) registrar(sl, pos, molido.materialId());
            MoltenMetalBlockEntity m = be(sl, pos);
            if (m != null) {
                m.fijarTemperatura(t, sl.getGameTime());
                marcarCambio(sl);
            }
        }
        return t;
    }

    /**
     * Quita la celda del registro, limpia sus datos y devuelve las pepitas
     * que contenía (0 si no estaba activa). La usa onRemove para conservar masa.
     */
    public static int retirar(ServerLevel sl, BlockPos pos) {
        Registro r = REGISTROS.get(sl);
        int pepitas = 0;
        MoltenMetalBlockEntity m = be(sl, pos);
        if (m != null) {
            pepitas = m.tieneDatosActivos() ? m.pepitas() : 0;
            m.limpiar();
        }
        if (r != null) {
            synchronized (r) {
                quitarActiva(r, pos);
            }
            if (r.activas.isEmpty()) REGISTROS.remove(sl);
        }
        if (pepitas > 0) marcarCambio(sl);
        return pepitas;
    }

    /** Compatibilidad: retirar ya conserva la masa; el bloque decide cómo soltarla. */
    public static void quitar(ServerLevel sl, BlockPos pos) {
        retirar(sl, pos);
    }

    // ---------------------------------------------------------------
    // Tick: enfriamiento y solidificación (F15); el flujo llega en F16
    // ---------------------------------------------------------------

    public static void tick(ServerLevel sl, long ahora) {
        Registro r = REGISTROS.get(sl);
        if (r == null) return;
        List<BlockPos> copia;
        synchronized (r) {
            if (r.activas.isEmpty()) {
                REGISTROS.remove(sl);
                return;
            }
            copia = new ArrayList<>(r.activas);
        }
        long t0 = System.nanoTime();
        double vel = EFConfig.velocidadTermica();
        MetalFundido.Parametros params = MetalFundido.activos();
        int total = copia.size();
        int presupuesto = maxCeldasPorTick();
        int[] lote = lotePresupuestado(total, r.inicioRotacion, presupuesto);
        synchronized (r) {
            r.inicioRotacion = total == 0 ? 0 : (Math.floorMod(r.inicioRotacion, total) + lote.length) % total;
        }
        long hechas = 0;
        for (int idx : lote) {
            BlockPos pos = copia.get(idx);
            if (!sl.isLoaded(pos)) continue;
            BlockState st = sl.getBlockState(pos);
            if (!(st.getBlock() instanceof MoltenMetalBlock molido)) {
                synchronized (r) {
                    quitarActiva(r, pos);
                }
                marcarCambio(sl);
                continue;
            }
            MoltenMetalBlockEntity m = be(sl, pos);
            if (m == null) {
                // Mundo viejo sin BlockEntity: migrar desde el nivel legado.
                registrar(sl, pos, molido.materialId());
                m = be(sl, pos);
                if (m == null) continue;
            }
            Material mat = Materiales.tablaActiva().porId(m.materialId()).orElse(null);
            if (mat == null) continue;
            hechas++;
            long dt = Math.max(0L, ahora - m.ultimoTick());
            if (dt > 0) {
                double tAntes = m.tempC();
                boolean agua = OxidacionMundo.bajoAgua(sl, pos);
                double t;
                if (agua) {
                    double tauAgua = params.tauTicks() / ModeloTemperatura.velocidadSegura(vel)
                            * ModeloTemperatura.FACTOR_TAU_AGUA;
                    t = ModeloTemperatura.enfriar(tAntes, ModeloTemperatura.AMBIENTE_C,
                            (int) Math.min(Integer.MAX_VALUE, dt), tauAgua);
                } else {
                    t = MetalFundido.enfriar(tAntes, mat,
                            (int) Math.min(Integer.MAX_VALUE, dt), vel, params);
                }
                // H3-F20: oxidación de la celda activa en el mismo paso térmico.
                if (tAntes > ModeloTemperatura.AMBIENTE_C + 0.5 && mat.oxidacion() != null
                        && mat.oxidacion().configurada()) {
                    double oxAntes = m.oxidacion();
                    double oxNueva = Oxidacion.avanzar(oxAntes, mat, (tAntes + t) * 0.5,
                            dt / 20.0, OxidacionMundo.expuestoAire(sl, pos), agua);
                    if (oxNueva > oxAntes + 1e-9) {
                        double masa = MetalPepitas.mb(m.pepitas());
                        int objetivo = Oxidacion.perdidaTotalMb(masa, m.perdidaBaseMb(),
                                oxNueva, OxidacionTermica.perdidaMaxima());
                        m.fijarOxidacion(oxNueva, Math.max(m.perdidaMb(), objetivo),
                                m.perdidaBaseMb());
                    }
                }
                m.fijarTemperatura(t, ahora);
            }
            if (MetalFundido.solidificado(m.tempC(), mat)) {
                solidificar(sl, pos, m, mat, ahora);
                continue;
            }
            pasoFlujo(sl, pos, m, mat, ahora, r);
        }
        synchronized (r) {
            if (r.activas.isEmpty()) REGISTROS.remove(sl);
            r.procesadasUltimoTick = hechas;
        }
        celdasProcesadas += hechas;
        ticksProcesados++;
        msUltimoTick = Math.max(0, (System.nanoTime() - t0) / 1_000_000L);
        maxPresupuestoUsado = lote.length;
    }

    /**
     * H3-F16: un paso de flujo finito de la celda (gravedad + igualación
     * lateral en pepitas enteras). Se ejecuta solo para celdas despiertas.
     */
    private static void pasoFlujo(ServerLevel sl, BlockPos pos, MoltenMetalBlockEntity m,
                                  Material mat, long ahora, Registro r) {
        if (!r.despiertas.contains(pos)) return;
        if (intentarMezclaAleacion(sl, pos, m, mat, ahora, r)) return;
        int caudal = caudalGravitatorio(mat, m.tempC());
        if (caudal <= 0) {
            synchronized (r) { r.despiertas.remove(pos); }
            return;
        }
        FlujoMetal.Red red = new RedMundo(sl, r, ahora);
        FlujoMetal.Paso paso = FlujoMetal.paso(red, pos, caudal);
        if (paso.movido()) {
            despertarVecinos(sl, pos);
            despertarVecinos(sl, paso.destino());
        } else {
            // Sin movimiento posible: duerme hasta que un vecino cambie.
            synchronized (r) {
                r.despiertas.remove(pos);
            }
        }
    }

    /** H3-F17: la viscosidad dependiente de la temperatura limita la gravedad por paso. */
    static int caudalGravitatorio(Material mat, double tempC) {
        return MetalFundido.caudalGravitatorio(tempC, mat);
    }

    /**
     * H3-F17: dos metales distintos solo se mezclan si existe receta de
     * aleación y ambos siguen líquidos; si no, se separan (no se toca nada).
     */
    private static boolean intentarMezclaAleacion(ServerLevel sl, BlockPos pos, MoltenMetalBlockEntity m,
                                                   Material mat, long ahora, Registro r) {
        if (m.tempC() < mat.fusionC()) return false;
        for (Direction d : Direction.values()) {
            BlockPos q = pos.relative(d);
            if (!sl.isLoaded(q)) continue;
            if (!(sl.getBlockState(q).getBlock() instanceof MoltenMetalBlock otra)) continue;
            MoltenMetalBlockEntity mq = be(sl, q);
            if (mq == null || !mq.tieneDatosActivos()) continue;
            String matB = otra.materialId();
            if (matB.equals(m.materialId())) continue;
            MezclaMetal.Resultado res = MezclaMetal.evaluar(
                    m.materialId(), m.pepitas(), m.tempC(), matB, mq.pepitas(), mq.tempC());
            if (!res.mezcla()) continue;
            // Mezcla válida: se combinan en pos y se libera q sin soltar masa.
            int pepA = m.pepitas(), pepB = mq.pepitas();
            mq.limpiar();
            m.limpiar();
            synchronized (r) {
                quitarActiva(r, q);
                quitarActiva(r, pos);
            }
            if (sl.getBlockState(q).getBlock() instanceof MoltenMetalBlock) {
                sl.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            MoltenMetalBlockEntity nueva = colocarCelda(sl, pos, res.material(), res.pepitas(), res.tempC());
            if (nueva != null) {
                synchronized (r) {
                    agregarActiva(r, pos.immutable()); despertar(r, pos.immutable());
                }
                despertarVecinos(sl, pos);
            } else {
                // No hay bloque de fluido para la aleación: se devuelve la masa en piezas.
                FundicionMetal.soltarPiezas(sl, pos, res.material(), res.pepitas());
            }
            FuegoMetal.ignitar(sl, pos);
            return true;
        }
        return false;
    }

    /** Adaptador del motor puro de flujo sobre el mundo real. */
    private static final class RedMundo implements FlujoMetal.Red {
        private final ServerLevel sl;
        private final Registro reg;
        private final long ahora;

        RedMundo(ServerLevel sl, Registro reg, long ahora) {
            this.sl = sl;
            this.reg = reg;
            this.ahora = ahora;
        }

        @Override
        public int pepitas(BlockPos pos) {
            pos = pos.immutable();
            if (!sl.isLoaded(pos)) return 0;
            MoltenMetalBlockEntity m = be(sl, pos);
            return m != null && m.tieneDatosActivos() ? m.pepitas() : 0;
        }

        @Override
        public String material(BlockPos pos) {
            pos = pos.immutable();
            if (!sl.isLoaded(pos)) return "";
            BlockState st = sl.getBlockState(pos);
            if (!(st.getBlock() instanceof MoltenMetalBlock mo)) return "";
            MoltenMetalBlockEntity m = be(sl, pos);
            return m != null && m.tieneDatosActivos() ? mo.materialId() : "";
        }

        @Override
        public double temperatura(BlockPos pos) {
            pos = pos.immutable();
            if (!sl.isLoaded(pos)) return ModeloTemperatura.AMBIENTE_C;
            MoltenMetalBlockEntity m = be(sl, pos);
            return m == null ? ModeloTemperatura.AMBIENTE_C : m.tempC();
        }

        @Override
        public boolean esReemplazable(BlockPos pos) {
            pos = pos.immutable();
            if (!sl.isLoaded(pos)) return false;
            BlockState st = sl.getBlockState(pos);
            if (st.getBlock() instanceof MoltenMetalBlock) return false;
            if (st.getFluidState() != null && !st.getFluidState().isEmpty()) return false;
            return st.isAir() || st.canBeReplaced();
        }

        @Override
        public boolean permiteCrear(BlockPos pos) {
            synchronized (reg) {
                return cabeEnChunk(reg.porChunk.getOrDefault(chunkKey(pos), 0), maxCeldasPorChunk());
            }
        }

        @Override
        public void fijar(BlockPos pos, String material, int pepitas, double tempC) {
            pos = pos.immutable();
            if (!sl.isLoaded(pos)) return;
            MoltenMetalBlockEntity m = be(sl, pos);
            if (pepitas <= 0) {
                if (m != null) m.limpiar();
                synchronized (reg) {
                    quitarActiva(reg, pos);
                }
                if (sl.getBlockState(pos).getBlock() instanceof MoltenMetalBlock) {
                    sl.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
                marcarCambio(sl);
                return;
            }
            int p = Math.min(MetalPepitas.PEPITAS_BLOQUE, pepitas);
            if (m != null && material.equals(m.materialId())) {
                m.fijar(p, tempC, ahora);
            } else {
                if (sl.getBlockState(pos).getBlock() instanceof MoltenMetalBlock
                        && m != null && m.tieneDatosActivos() && !material.equals(m.materialId())) {
                    // No se pisa otro metal existente.
                    return;
                }
                m = colocarCelda(sl, pos, material, p, tempC);
            }
            synchronized (reg) {
                agregarActiva(reg, pos);
                reg.despiertas.add(pos);
                if (reg.enCola.add(pos)) reg.cola.add(pos);
            }
            marcarCambio(sl);
            if (m != null) m.setChanged();
        }

        @Override
        public int depositarEnMaquina(BlockPos pos, String material, int pepitas, double tempC) {
            pos = pos.immutable();
            if (!sl.isLoaded(pos)) return 0;
            BlockEntity b = sl.getBlockEntity(pos);
            double mb = MetalPepitas.mb(pepitas);
            if (b instanceof com.angel.erosionflow.multiblock.CanalColadaBlockEntity canal) {
                double aceptado = canal.recibirFundido(material, mb, tempC, "", ahora);
                return Math.min(pepitas, MetalPepitas.pepitasDesdeMb(aceptado, "flujo->canal"));
            }
            if (b instanceof com.angel.erosionflow.multiblock.MoldBlockEntity molde) {
                double aceptado = molde.recibirFundido(material, mb, tempC, "", ahora);
                return Math.min(pepitas, MetalPepitas.pepitasDesdeMb(aceptado, "flujo->molde"));
            }
            return 0;
        }
    }

    /**
     * Solidifica una celda. F15 conserva la regla preexistente: 81 pepitas dan
     * bloque sólido y 1–80 sueltan pepitas (H3-F13 adenda); H3-F17 amplía a
     * planchas/salpicaduras parciales.
     */
    private static void solidificar(ServerLevel sl, BlockPos pos, MoltenMetalBlockEntity m,
                                    Material mat, long ahora) {
        solidificarCon(sl, pos, m, mat, ahora);
    }

    static void solidificarCon(ServerLevel sl, BlockPos pos, MoltenMetalBlockEntity m,
                               Material mat, long ahora) {
        int pepitas = m.pepitas();
        double tempSolido = m.tempC();
        String materialId = m.materialId();
        double oxidacion = m.oxidacion();
        int perdida = m.perdidaMb();
        int perdidaBase = m.perdidaBaseMb();
        // Limpia antes de retirar el bloque: onRemove verá 0 y no soltará nada.
        m.limpiar();
        Registro r = REGISTROS.get(sl);
        if (r != null) {
            synchronized (r) {
                quitarActiva(r, pos);
            }
        }
        SOLIDIFICADOS.add(sl);
        marcarCambio(sl);
        if (pepitas >= MasaFundido.PEPITAS_POR_BLOQUE) {
            ResourceLocation key = new ResourceLocation(MetalFundido.idBloqueAlSolidificar(materialId));
            Block solido = ForgeRegistries.BLOCKS.getValue(key);
            if (solido != null) {
                sl.setBlockAndUpdate(pos, solido.defaultBlockState());
                // H3-F14: el sólido arranca con la temperatura del fundido.
                if (tempSolido > ModeloTemperatura.AMBIENTE_C + 0.5) {
                    MapaCalor.get(sl).setTemperatura(pos, tempSolido, ahora,
                            materialId, TemperaturaMundo.masaDe(sl.getBlockState(pos)));
                }
                guardarOxidacionSolido(sl, pos, materialId, 1296.0, oxidacion,
                        perdida, perdidaBase);
                // H3-F14 fix ronda 4: luz gradual del sólido recién formado.
                LuzCalorMetal.registrarTransicion(sl, pos);
            } else {
                sl.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                FundicionMetal.soltarPiezas(sl, pos, materialId, pepitas);
            }
        } else {
            Block parcial = com.angel.erosionflow.blocks.EFBlocks.parcial(materialId);
            if (parcial instanceof com.angel.erosionflow.blocks.MetalParcialBlock mp) {
                int p = Math.max(1, Math.min(MetalPepitas.PEPITAS_BLOQUE - 1, pepitas));
                BlockState estado = mp.defaultBlockState()
                        .setValue(com.angel.erosionflow.blocks.MetalParcialBlock.PEPITAS, p);
                sl.setBlockAndUpdate(pos, estado);
                // Hereda la temperatura: la plancha/salpicadura sale caliente.
                if (tempSolido > ModeloTemperatura.AMBIENTE_C + 0.5) {
                    MapaCalor.get(sl).setTemperatura(pos, tempSolido, ahora, materialId,
                            MetalPepitas.mb(p));
                }
                guardarOxidacionSolido(sl, pos, materialId, MetalPepitas.mb(p),
                        oxidacion, perdida, perdidaBase);
                LuzCalorMetal.registrarTransicion(sl, pos);
            } else {
                sl.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                FundicionMetal.soltarPiezas(sl, pos, materialId, pepitas);
            }
        }
    }

    /** H3-F20: el sólido recién formado hereda exactamente el % de la celda. */
    private static void guardarOxidacionSolido(ServerLevel sl, BlockPos pos, String materialId,
                                               double masaTotalMb, double oxidacion,
                                               int perdidaCelda, int perdidaBase) {
        OxidacionMundo mundo = OxidacionMundo.get(sl);
        if (oxidacion <= 0.0 && perdidaCelda <= 0) {
            mundo.eliminar(pos);
            return;
        }
        int objetivo = elementoPerdida(masaTotalMb, perdidaBase, oxidacion);
        int perdida = Math.max(perdidaCelda, objetivo);
        mundo.fijar(pos, oxidacion, perdida, perdidaBase);
    }

    private static int elementoPerdida(double masaTotalMb, int perdidaBase, double oxidacion) {
        return Oxidacion.perdidaTotalMb(masaTotalMb, perdidaBase, oxidacion,
                OxidacionTermica.perdidaMaxima());
    }

    // ---------------------------------------------------------------
    // Métricas
    // ---------------------------------------------------------------
    /** true si en el nivel hubo una solidificación desde la última consulta. */
    public static boolean consumirSolidificacion(ServerLevel sl) {
        return SOLIDIFICADOS.remove(sl);
    }

    public static long msUltimoTick() { return msUltimoTick; }
    public static long celdasProcesadas() { return celdasProcesadas; }
    public static long ticksProcesados() { return ticksProcesados; }
    public static int maxPresupuestoUsado() { return maxPresupuestoUsado; }
    public static long procesadasUltimoTick(ServerLevel sl) {
        Registro r = REGISTROS.get(sl);
        return r == null ? 0 : r.procesadasUltimoTick;
    }

    /** Crea BlockEntities para celdas de mundos anteriores al cargar su chunk. */
    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!(event.getChunk() instanceof LevelChunk chunk)) return;
        LevelChunkSection[] secciones = chunk.getSections();
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        int baseX = chunk.getPos().getMinBlockX();
        int baseZ = chunk.getPos().getMinBlockZ();
        for (int s = 0; s < secciones.length; s++) {
            LevelChunkSection sec = secciones[s];
            if (sec == null || sec.hasOnlyAir()) continue;
            if (!sec.maybeHas(st -> st.getBlock() instanceof MoltenMetalBlock)) continue;
            int baseY = chunk.getMinBuildHeight() + (s << 4);
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockPos p = mp.set(baseX + x, baseY + y, baseZ + z);
                        BlockState st = sec.getBlockState(x, y, z);
                        if (!(st.getBlock() instanceof MoltenMetalBlock molido)) continue;
                        // H3-F20 fix ronda 1: usar el BlockEntity del propio
                        // chunk (ya cargado) sin volver a consultar el nivel
                        // por blockstate; el estado viene de la sección.
                        MoltenMetalBlockEntity m = chunk.getBlockEntity(p) instanceof MoltenMetalBlockEntity mm
                                ? mm : null;
                        if (m == null) {
                            m = new MoltenMetalBlockEntity(p, st);
                            sl.setBlockEntity(m);
                        }
                        if (!m.tieneDatosActivos()) {
                            int pepitas = st.hasProperty(LiquidBlock.LEVEL)
                                    ? MetalPepitas.pepitasDesdeNivelLegado(st.getValue(LiquidBlock.LEVEL))
                                    : MetalPepitas.PEPITAS_BLOQUE;
                            Material mat = Materiales.tablaActiva().porId(molido.materialId()).orElse(null);
                            double t0 = mat == null ? ModeloTemperatura.AMBIENTE_C
                                    : MetalFundido.temperaturaInicial(mat);
                            m.fijar(pepitas, t0, sl.getGameTime());
                        }
                        registrarCargada(sl, p.immutable(), m);
                    }
                }
            }
        }
    }
}
