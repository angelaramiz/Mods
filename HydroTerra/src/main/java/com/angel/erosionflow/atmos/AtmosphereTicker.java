package com.angel.erosionflow.atmos;

import com.angel.erosionflow.blocks.EFBlocks;
import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.lith.TickGate;
import com.angel.erosionflow.util.ChunkTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.tags.FluidTags;

import java.util.Set;

/**
 * Simulación de gases por chunk: emisión → difusión → decaimiento →
 * partículas con tope. Corre con el mismo stagger que la litificación.
 *
 * <p>Rendimiento: sin escaneos de bloques (los emisores se detectan por
 * block entities del chunk, pocas por chunk), sin trabajo en aire limpio
 * ({@code hasAny}), difusión solo entre chunks cargados, partículas con
 * tope por tier (1/2/4/6). La "textura más oscura" la pone la niebla del
 * cliente, no más partículas.</p>
 */
public class AtmosphereTicker {
    /** Muestras de superficie para partículas (reusa heightmap). */
    static final int[] PARTICLES_BY_TIER = {0, 1, 2, 4, 6};
    static final double PARTICLE_RADIUS = 48.0;
    /** Operaciones de columnas de emisión sobre hornos por chunk y tick. */
    static final int EMIT_LAYER_OPS_PER_TICK = 4;
    /** Altura máxima de la columna densa sobre el emisor (la pluma sube sola). */
    static final int COLUMN_MAX_HEIGHT = 8;

    // H6: métricas ligeras del motor de contaminación (para /erosionflow rendimiento).
    private static long nsAcumulados;
    private static long pasos;
    private static long nsUltimoPaso;
    private static long chunksProcesados;
    private static long chunksOmitidos;
    public static double msAcumulados() { return nsAcumulados / 1_000_000.0; }
    public static long pasosEjecutados() { return pasos; }
    public static double msUltimoPaso() { return nsUltimoPaso / 1_000_000.0; }
    public static long chunksProcesados() { return chunksProcesados; }
    public static long chunksOmitidos() { return chunksOmitidos; }
    public static double msPromedio() { return pasos == 0 ? 0.0 : (nsAcumulados / 1_000_000.0) / pasos; }
    public static void reiniciarMetricas() {
        nsAcumulados = 0; pasos = 0; nsUltimoPaso = 0;
        chunksProcesados = 0; chunksOmitidos = 0;
    }

    public static void tickChunk(ServerLevel level, ChunkPos pos, int tickCount) {
        tickChunk(level, pos, tickCount, EFConfig.LITH_TICK_INTERVAL.get(),
                EFConfig.ENABLE_ATMOSPHERE.get());
    }

    /** ¿Debe procesarse este chunk? Solo contaminados, con emisores activos o con fuentes estáticas conocidas (H6-F2). */
    public static boolean debeProcesar(boolean conEmisores, boolean contaminado, boolean estaticoConocido) {
        return conEmisores || contaminado || estaticoConocido;
    }

    static void tickChunk(ServerLevel level, ChunkPos pos, int tickCount, int interval, boolean enabled) {
        if (!TickGate.shouldTickForChunk(tickCount, pos.x, pos.z, interval)) return;
        if (level == null || !enabled) return;
        if (level.getChunkSource().getChunkNow(pos.x, pos.z) == null) return;

        boolean conEmisores = RegistroEmisores.tieneActivos(level, pos);
        AtmosphereStorage existing = AtmosphereStorage.existing(level);
        boolean contaminado = existing != null && existing.hasAny(pos);
        boolean estatico = RegistroEmisores.esChunkEstatico(level, pos);
        if (!debeProcesar(conEmisores, contaminado, estatico)) {
            chunksOmitidos++;
            if (existing != null) existing.marcarTick(pos, level.getGameTime());
            return;
        }
        long t0 = System.nanoTime();
        chunksProcesados++;
        int[] emitted = new int[AtmosGas.values().length];
        AtmosphereStorage storage = AtmosphereStorage.get(level);
        storage.marcarTick(pos, level.getGameTime());
        boolean hayEmision = false;
        // H6-F1: solo emisores activos registrados (nada de recorrer BEs inactivos).
        // H6-F3: cada emisor pasa por su chimenea/filtros y se reparte a favor del viento.
        for (RegistroEmisores.EmisorActivo activo : RegistroEmisores.emisoresActivosEnChunk(level, pos)) {
            ConexionHumos.Conexion conexion = ConexionHumos.buscar(level, activo.pos());
            Emisiones.Tasa trasFiltro = ConexionHumos.aplicarFiltros(level, conexion, activo.tasa());
            if (trasFiltro.vacia()) continue;
            for (Humos.Reparto reparto : ConexionHumos.repartir(level, conexion, trasFiltro)) {
                ChunkPos destino = new ChunkPos(pos.x + reparto.dx(), pos.z + reparto.dz());
                boolean local = reparto.dx() == 0 && reparto.dz() == 0;
                if (local || level.getChunkSource().getChunkNow(destino.x, destino.z) == null) {
                    // Si el chunk de dispersión no está cargado, su parte se queda
                    // en el local (no se crean entradas en chunks descargados).
                    int[] a = reparto.tasa().aArreglo();
                    for (int i = 0; i < a.length; i++) emitted[i] += a[i];
                    hayEmision |= !reparto.tasa().vacia();
                } else if (ApiEmisiones.activo()) {
                    for (AtmosGas gas : AtmosGas.values()) {
                        int v = reparto.tasa().get(gas);
                        if (v > 0) storage.add(destino, gas, v);
                    }
                    hayEmision = true;
                }
            }
        }
        if (contaminado || estatico) {
            int[] wild = sampleStaticSources(level, pos);
            for (AtmosGas gas : AtmosGas.values()) emitted[gas.index] += wild[gas.index];
        }
        boolean active = hayEmision;
        for (int i = 0; i < AtmosGas.values().length; i++) active |= emitted[i] > 0;
        active |= contaminado;
        growEmissionLayers(level, pos);
        if (!active) {
            registrarMs(t0);
            return;
        }
        if (ApiEmisiones.activo()) {
            for (AtmosGas gas : AtmosGas.values()) {
                if (emitted[gas.index] > 0) storage.add(pos, gas, emitted[gas.index]);
            }
        }
        diffuse(level, storage, pos);
        decay(level, storage, pos);

        int[] levels = storage.copyOf(pos);
        int tier = AtmosphereSim.chunkTier(levels);
        if (tier > 0) {
            spawnCappedParticles(level, pos, levels, tier);
        }
        boostCrops(level, pos, cropBoostAttempts(levels[AtmosGas.CO2.index], level.isRaining()));
        // H6-F4: efectos unificados y configurables (una sola aplicación por paso).
        Efectos.Config cfgEfectos = Efectos.actual();
        int intentosLluvia = Efectos.intentosLluvia(levels, level.isRaining(), cfgEfectos);
        if (intentosLluvia > 0) {
            acidRainConConfig(level, pos, intentosLluvia, cfgEfectos);
        }
        registrarMs(t0);
    }

    private static void registrarMs(long t0) {
        long dt = Math.max(0L, System.nanoTime() - t0);
        nsUltimoPaso = dt;
        nsAcumulados += dt;
        pasos++;
    }

    /** H6-F2: recuperación de un chunk descargado al volver a cargarlo. */
    public static void alCargarChunk(ServerLevel level, ChunkPos pos) {
        if (level == null || pos == null) return;
        AtmosphereStorage st = AtmosphereStorage.existing(level);
        if (st == null) return;
        long ahora = level.getGameTime();
        long antes = st.ultimoTick(pos);
        if (antes > 0 && ahora > antes && ApiEmisiones.activo()) {
            st.recuperarOffline(pos, Math.min((ahora - antes) / 20.0, 60.0 * 60 * 24 * 30));
        }
        st.marcarTick(pos, ahora);
    }

    /** H6-F2: ¿el chunk tiene algún árbol? Muestreo de 4 columnas, sin recorrer bloques. */
    static boolean chunkTieneArboles(ServerLevel level, ChunkPos pos) {
        for (int i = 0; i < 4; i++) {
            int x = pos.getMinBlockX() + level.random.nextInt(16);
            int z = pos.getMinBlockZ() + level.random.nextInt(16);
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING,
                    new BlockPos(x, level.getMinBuildHeight(), z));
            BlockPos bajo = top.below();
            BlockState st = level.getBlockState(bajo);
            if (st.is(net.minecraft.tags.BlockTags.LEAVES) || st.is(net.minecraft.tags.BlockTags.LOGS)) {
                return true;
            }
            BlockState st2 = level.getBlockState(bajo.below());
            if (st2.is(net.minecraft.tags.BlockTags.LEAVES) || st2.is(net.minecraft.tags.BlockTags.LOGS)) {
                return true;
            }
        }
        return false;
    }
    private static final java.util.Map<ServerLevel, java.util.ArrayDeque<ChunkPos>> PENDIENTES_ESTATICAS =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** Encola la detección de fuentes estáticas para el siguiente tick (no dentro de ChunkEvent.Load). */
    public static void encolarDeteccionEstaticas(ServerLevel level, ChunkPos pos) {
        synchronized (PENDIENTES_ESTATICAS) {
            PENDIENTES_ESTATICAS.computeIfAbsent(level, k -> new java.util.ArrayDeque<>()).add(pos);
        }
    }

    /** Procesa hasta 2 detecciones pendientes por tick (fuera del evento de carga). */
    public static void procesarDetecciones(ServerLevel level) {
        java.util.ArrayDeque<ChunkPos> cola;
        synchronized (PENDIENTES_ESTATICAS) {
            cola = PENDIENTES_ESTATICAS.get(level);
        }
        if (cola == null) return;
        for (int i = 0; i < 2; i++) {
            ChunkPos pos;
            synchronized (PENDIENTES_ESTATICAS) {
                pos = cola.poll();
            }
            if (pos == null) return;
            if (level.getChunkSource().getChunkNow(pos.x, pos.z) != null) {
                detectarFuentesEstaticas(level, pos);
            }
        }
    }

    /** Detección inicial barata de fuentes estáticas (H6-F1). */
    public static void detectarFuentesEstaticas(ServerLevel level, ChunkPos pos) {
        var random = level.random;
        for (int i = 0; i < 24; i++) {
            int x = pos.getMinBlockX() + random.nextInt(16);
            int z = pos.getMinBlockZ() + random.nextInt(16);
            BlockPos p;
            if ((i & 1) == 0) {
                p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING,
                        new BlockPos(x, level.getMinBuildHeight(), z));
            } else {
                p = new BlockPos(x, random.nextInt(level.getMinBuildHeight(), level.getMaxBuildHeight()), z);
            }
            BlockState st = level.getBlockState(p);
            int[] e = StaticSources.emissionFor(st);
            boolean hay = false;
            for (int v : e) if (v > 0) hay = true;
            if (hay || st.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)
                    || level.getBlockState(p.below()).is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)) {
                RegistroEmisores.marcarEstatico(level, pos);
                return;
            }
        }
    }

    /**
     * Intentos de tick extra de cultivo por segundo según CO2 (efecto
     * invernadero). En seco: a partir de tier 1 un empujón, en tier 2+
     * el cuádruple. Lloviendo, el CO2 disuelto cae como lluvia carbónica
     * y rinde más (tier 1+3 intentos, tier 2+5). Puro (decisión).
     */
    static int cropBoostAttempts(int co2, boolean raining) {
        if (co2 >= AtmosphereSim.POLLUTED) return raining ? 5 : 4;
        if (co2 >= AtmosphereSim.HAZE) return raining ? 3 : 1;
        return 0;
    }

    /** Ticks extra de crecimiento sobre cultivos al azar del chunk. */
    static void boostCrops(ServerLevel level, ChunkPos pos, int attempts) {
        for (int i = 0; i < attempts; i++) {
            int x = pos.getMinBlockX() + level.random.nextInt(16);
            int z = pos.getMinBlockZ() + level.random.nextInt(16);
            // El heightmap devuelve el aire: el cultivo (que no bloquea)
            // vive en esa misma celda; en suelo pelado es aire y se ignora.
            BlockPos crop = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING,
                    new BlockPos(x, level.getMinBuildHeight(), z));
            BlockState st = level.getBlockState(crop);
            if (st.getBlock() instanceof net.minecraft.world.level.block.CropBlock
                    || st.getBlock() instanceof net.minecraft.world.level.block.StemBlock) {
                st.randomTick(level, crop, level.random);
            }
        }
    }

    /**
     * Intentos de corrosión por lluvia ácida: lloviendo y con SO2 de
     * erosión (tier 1+) la lluvia pica la piedra expuesta. Puro (decisión).
     */
    static int acidRainAttempts(int so2, boolean raining) {
        if (!raining) return 0;
        // H6-F4: con la configuración predeterminada la lluvia ácida solo
        // ocurre con contaminación alta (>= 1,800), no desde 400.
        if (so2 >= AtmosphereSim.POLLUTED) return 5;
        return 0;
    }

    /**
     * Lluvia ácida (H6-F4): corroe bloques expuestos, daña cultivos y siembra
     * charcos ácidos, con presupuesto máximo por paso y respetando techos
     * (canSeeSky). No toca bloques con BlockEntity (contenedores/máquinas) ni
     * bloques del propio mod. La variante legacy la usa el selftest directo.
     */
    public static void acidRain(ServerLevel level, ChunkPos pos, int attempts) {
        acidRainConConfig(level, pos, attempts, Efectos.actual());
    }

    static void acidRainConConfig(ServerLevel level, ChunkPos pos, int attempts, Efectos.Config cfg) {
        if (cfg == null) cfg = Efectos.Config.POR_DEFECTO;
        boolean activo = cfg.maestro() && cfg.lluviaAcida();
        boolean daCultivos = activo && cfg.cultivos() && cfg.probCultivo() > 0;
        boolean daBloques = activo && cfg.bloques() && cfg.presupuestoBloques() > 0;
        if (!daCultivos && !daBloques) return;
        int max = Math.max(0, attempts);
        for (int i = 0; i < max; i++) {
            int x = pos.getMinBlockX() + level.random.nextInt(16);
            int z = pos.getMinBlockZ() + level.random.nextInt(16);
            int topY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            BlockPos groundPos = new BlockPos(x, topY - 1, z);
            BlockPos abovePos = groundPos.above();
            if (groundPos.getY() <= level.getMinBuildHeight()) continue;
            // Refugio con techo: la lluvia ácida solo afecta lo expuesto al cielo.
            if (!level.canSeeSky(abovePos)) continue;
            BlockState above = level.getBlockState(abovePos);
            if (daCultivos && level.random.nextDouble() < cfg.probCultivo()) {
                if (above.getBlock() instanceof net.minecraft.world.level.block.CropBlock) {
                    int age = above.getValue(net.minecraft.world.level.block.CropBlock.AGE);
                    if (age > 0 && level.random.nextInt(3) != 0) {
                        level.setBlock(abovePos, above.setValue(net.minecraft.world.level.block.CropBlock.AGE, age - 1), 3);
                    } else {
                        level.destroyBlock(abovePos, true);
                    }
                    continue;
                }
                if (above.getBlock() instanceof net.minecraft.world.level.block.StemBlock) {
                    int age = above.getValue(net.minecraft.world.level.block.StemBlock.AGE);
                    if (age > 0 && level.random.nextInt(3) != 0) {
                        level.setBlock(abovePos, above.setValue(net.minecraft.world.level.block.StemBlock.AGE, age - 1), 3);
                    } else {
                        level.destroyBlock(abovePos, true);
                    }
                    continue;
                }
            }
            if (!daBloques) continue;
            BlockState groundState = level.getBlockState(groundPos);
            net.minecraft.world.level.block.Block ground = groundState.getBlock();
            if (level.getBlockEntity(groundPos) != null) continue; // contenedores/máquinas intactos
            net.minecraft.resources.ResourceLocation gid = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(ground);
            if (gid != null && gid.getNamespace().equals(com.angel.erosionflow.ErosionFlow.MODID)) continue;
            // Convertir bloques expuestos (suelos y roca) con probabilidad limitada.
            if (level.random.nextInt(2) == 0) {
                net.minecraft.world.level.block.Block next =
                        com.angel.erosionflow.corrode.CorrosionRule.next(ground);
                if (next == null) next = com.angel.erosionflow.corrode.AcidChain.next(ground);
                if (next != null) {
                    com.angel.erosionflow.corrode.AcidChain.maybeDropDebris(level, groundPos, ground, level.random);
                    level.setBlock(groundPos, next.defaultBlockState(), 3);
                }
            }
            // Charco/film ácido sobre suelo deslavable expuesto (con baja probabilidad).
            if ((above.isAir() || above.canBeReplaced())
                    && level.getFluidState(abovePos).isEmpty()
                    && level.random.nextInt(12) == 0) {
                boolean leachable = com.angel.erosionflow.corrode.AcidChain.next(ground) != null
                        || com.angel.erosionflow.corrode.AcidChain.liquefies(ground);
                if (leachable) seedAcid(level, abovePos);
            }
        }
    }

    /** Tope de núcleos (fuentes) por chunk y tormenta: lo demás es film.
     * Sin tope, cada tormenta pavimenta el chunk con cubos enteros. */
    static final int ACID_SOURCES_PER_CHUNK = 4;

    /** Siembra ácido de lluvia: casi siempre película fina (nivel 7, que
     * aguanta mientras llueve y la lluvia apila encima) y de vez en
     * cuando un núcleo (fuente: lodo y daño; con tope por chunk). */
    static void seedAcid(ServerLevel level, BlockPos pos) {
        if (isAcidAt(level, pos)) return;
        BlockState there = level.getBlockState(pos);
        if (!there.isAir() && !there.canBeReplaced()) return;
        if (!level.getFluidState(pos).isEmpty()) return;
        var acidBlock = com.angel.erosionflow.blocks.EFBlocks.ACID_WATER.get();
        // Núcleo de vez en cuando (lodo y daño necesitan concentración).
        if (level.random.nextInt(6) == 0) {
            Block ground = level.getBlockState(pos.below()).getBlock();
            if ((com.angel.erosionflow.corrode.AcidChain.next(ground) != null
                    || com.angel.erosionflow.corrode.AcidChain.liquefies(ground))
                    && surfaceSourceCount(level, new ChunkPos(pos)) < ACID_SOURCES_PER_CHUNK) {
                level.setBlock(pos, acidBlock.defaultBlockState(), 3);
                return;
            }
        }
        // Película fina (vive por la lluvia, no por los vecinos).
        level.setBlock(pos, acidBlock.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 7), 3);
    }

    /** true si la celda lleva agua ácida (fuente o fluyendo). */
    static boolean isAcidAt(net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        var type = level.getFluidState(pos).getType();
        return type == com.angel.erosionflow.registry.EFFluids.ACID_WATER.get()
                || type == com.angel.erosionflow.registry.EFFluids.ACID_WATER_FLOWING.get();
    }

    /** Fuentes cerca de la superficie del chunk (para el tope de núcleos). */
    static int surfaceSourceCount(ServerLevel level, ChunkPos chunk) {
        int n = 0;
        var acid = com.angel.erosionflow.blocks.EFBlocks.ACID_WATER.get();
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = chunk.getMinBlockX() + dx;
                int z = chunk.getMinBlockZ() + dz;
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                for (int y = top - 1; y <= top + 1; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    BlockState st = level.getBlockState(p);
                    if (st.is(acid)
                            && st.getValue(net.minecraft.world.level.block.LiquidBlock.LEVEL) == 0
                            && ++n >= ACID_SOURCES_PER_CHUNK) return n;
                }
            }
        }
        return n;
    }

    /**
     * Emisores del chunk por block entity (barato y fiable, incluye hornos
     * bajo techo que el heightmap no ve). Tasas por paso ≈ por segundo con
     * el intervalo por defecto.
     *
     * <p>Mapa físico: todo lo que arde suelta CO2; el carbón mineral
     * (horno/alto horno) añade SO2 por su azufre; las hogueras de almas
     * (azufre dimensional) y el magma también.</p>
     */
    static int[] scanEmitters(ServerLevel level, ChunkPos pos) {
        return RegistroEmisores.tasaDeChunk(level, pos).aArreglo();
    }

    /**
     * Tasas de emisión por block entity encendido (vacío si apagado o no
     * emisor). H6-F1: delega en {@link RegistroEmisores}/{@link Emisiones}.
     */
    static java.util.EnumMap<AtmosGas, Integer> emitterRates(BlockEntity be) {
        java.util.EnumMap<AtmosGas, Integer> out = new java.util.EnumMap<>(AtmosGas.class);
        if (be == null || !(be.getLevel() instanceof ServerLevel sl)) return out;
        Emisiones.Tasa tasa = RegistroEmisores.tasaDe(sl, be, sl.getGameTime());
        for (AtmosGas gas : AtmosGas.values()) {
            int v = tasa.get(gas);
            if (v > 0) out.put(gas, v);
        }
        return out;
    }

    /**
     * Fuentes sin block entity: 8 muestras por chunk y procesado (~1/s).
     * Mitad en superficie (fuego, quema de árboles, suelos de magma) y
     * mitad a altura aleatoria (cuevas con magma). Además, contacto
     * lava-agua: vapor (humo) + sulfuro.
     */
    static int[] sampleStaticSources(ServerLevel level, ChunkPos pos) {
        int[] out = new int[AtmosGas.values().length];
        var random = level.random;
        for (int i = 0; i < 8; i++) {
            int x = pos.getMinBlockX() + random.nextInt(16);
            int z = pos.getMinBlockZ() + random.nextInt(16);
            BlockPos p;
            if ((i & 1) == 0) {
                p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING,
                        new BlockPos(x, level.getMinBuildHeight(), z));
            } else {
                p = new BlockPos(x,
                        random.nextInt(level.getMinBuildHeight(), level.getMaxBuildHeight()), z);
            }
            int[] e = StaticSources.emissionFor(level.getBlockState(p));
            for (AtmosGas gas : AtmosGas.values()) {
                out[gas.index] += e[gas.index];
            }
            // El magma es sólido y el heightmap lo salta: se mira debajo.
            if (level.getBlockState(p.below())
                    .is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)) {
                out[AtmosGas.SO2.index] += 2;
            }
            if (lavaWaterContact(level, p)) {
                out[AtmosGas.STEAM.index] += 2;
                out[AtmosGas.CO2.index] += 1;
            }
        }
        return out;
    }

    /** true si en esta posición hay lava junto a agua (o al revés). */
    static boolean lavaWaterContact(ServerLevel level, BlockPos p) {
        FluidState f = level.getFluidState(p);
        boolean lava = f.is(FluidTags.LAVA);
        boolean water = f.is(FluidTags.WATER);
        if (!lava && !water) return false;
        for (Direction dir : Direction.values()) {
            FluidState n = level.getFluidState(p.relative(dir));
            if (lava && n.is(FluidTags.WATER)) return true;
            if (water && n.is(FluidTags.LAVA)) return true;
        }
        return false;
    }
    /**
     * H6-F2: difusión con viento. La mayor parte del flujo va en la dirección
     * del viento y una parte menor a los lados; sin viento queda la difusión
     * isotrópica pequeña. Solo entre chunks cargados, conservando masa y
     * respetando el tope; nunca crea entradas en chunks descargados ni carga
     * chunks nuevos.
     */
    static void diffuse(ServerLevel level, AtmosphereStorage storage, ChunkPos pos) {
        Set<ChunkPos> loaded = ChunkTracker.getLoaded(level.dimension());
        ChunkPos[] neighbors = {
                new ChunkPos(pos.x + 1, pos.z), new ChunkPos(pos.x - 1, pos.z),
                new ChunkPos(pos.x, pos.z + 1), new ChunkPos(pos.x, pos.z - 1)};
        boolean[] cargados = new boolean[4];
        int[][] neighborLevels = new int[4][];
        for (int i = 0; i < 4; i++) {
            cargados[i] = loaded.contains(neighbors[i])
                    && level.getChunkSource().getChunkNow(neighbors[i].x, neighbors[i].z) != null;
            neighborLevels[i] = storage.copyOf(neighbors[i]);
        }
        Viento.Datos viento = Viento.de(level);
        float[] pesos = AtmosphereSim.windWeights(viento.anguloRad(), viento.fuerza());
        int[] self = storage.copyOf(pos);
        for (AtmosGas gas : AtmosGas.values()) {
            int[] vecinos = new int[4];
            for (int i = 0; i < 4; i++) vecinos[i] = neighborLevels[i][gas.index];
            int[] flujos = AtmosphereSim.transferenciasConViento(
                    self[gas.index], vecinos, cargados, pesos, viento.fuerza());
            for (int i = 0; i < 4; i++) {
                int flow = flujos[i];
                if (flow <= 0) continue;
                storage.shift(pos, gas, -flow);
                storage.shift(neighbors[i], gas, flow);
                self[gas.index] -= flow;
            }
        }
    }

    static int tierOf(ServerLevel level, ChunkPos pos) {
        AtmosphereStorage existing = AtmosphereStorage.existing(level);
        if (existing == null) return 0;
        int[] v = existing.copyOf(pos);
        return AtmosphereSim.chunkTier(v);
    }

    /**
     * Lluvia ácida que desgasta: lloviendo + SO2 de erosión + cielo visto
     * en la sonda (techado = a salvo). Misma condición que corroe y siembra.
     */
    public static boolean acidRainWears(ServerLevel level, BlockPos skyProbe) {
        if (!level.isRaining() || !level.canSeeSky(skyProbe)) return false;
        AtmosphereStorage st = AtmosphereStorage.existing(level);
        if (st == null) return false;
        return Efectos.hayLluviaAcida(st.copyOf(new ChunkPos(skyProbe)), true, Efectos.actual());
    }

    /**
     * Tier dañino del chunk (sin vapor: la niebla de la caldera no pica).
     * Puro: testeable sin mundo.
     */
    static int harmTier(int[] levels) {
        int top = 0;
        for (AtmosGas gas : AtmosGas.values()) {
            if (gas == AtmosGas.STEAM) continue;
            int t = AtmosphereSim.tierOf(levels[gas.index]);
            if (t > top) top = t;
        }
        return top;
    }

    /** Efectos por tier dañino (puros los umbrales, el resto es aplicar). */
    static java.util.List<net.minecraft.world.effect.MobEffectInstance> effectsForTier(int tier) {
        var out = new java.util.ArrayList<net.minecraft.world.effect.MobEffectInstance>();
        if (tier >= 3) {
            out.add(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.HUNGER, 60, 0));
        }
        if (tier >= 4) {
            out.add(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.CONFUSION, 60, 0));
        }
        return out;
    }

    /**
     * Lo mismo para bichos (sin hambre que quitarles: lentitud visible en
     * tier 3 y veneno en tier 4). Puro.
     */
    static java.util.List<net.minecraft.world.effect.MobEffectInstance> mobEffectsForTier(int tier) {
        var out = new java.util.ArrayList<net.minecraft.world.effect.MobEffectInstance>();
        if (tier >= 3) {
            out.add(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 60, 0));
        }
        if (tier >= 4) {
            out.add(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.POISON, 60, 0));
        }
        return out;
    }

    /**
     * Efectos sobre jugadores y bichos (H6-F4): daño moderado al respirar
     * aire muy contaminado (>= umbral alto) sin máscara, solo supervivencia y
     * aventura; los efectos antiguos de hambre/náusea/lentitud/veneno quedan
     * como capa adicional configurable en tiers muy altos (4500/8000). Todo
     * se desactiva con el interruptor general.
     */
    public static void applyAirEffects(ServerLevel level) {
        Efectos.Config cfg = Efectos.actual();
        if (!cfg.maestro()) return;
        AtmosphereStorage existing = AtmosphereStorage.existing(level);
        if (existing == null) return;
        long ahora = level.getGameTime();
        boolean tocaDanio = ahora % cfg.intervaloJugador() == 0;
        for (ServerPlayer player : level.players()) {
            if (player.isCreative() || player.isSpectator()) continue;
            int[] levels = existing.copyOf(new ChunkPos(player.blockPosition()));
            if (tocaDanio && Efectos.debeDanarJugador(levels, false,
                    tieneMascara(player), cfg)) {
                player.hurt(level.damageSources().magic(), (float) cfg.danioJugador());
            }
            if (!cfg.aireAdicional()) continue;
            int tier = harmTier(levels);
            for (var effect : effectsForTier(tier)) {
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(effect));
            }
            var box = player.getBoundingBox().inflate(32.0);
            for (var mob : level.getEntitiesOfClass(
                    net.minecraft.world.entity.LivingEntity.class, box,
                    e -> !(e instanceof ServerPlayer))) {
                int mobTier = harmTier(existing.copyOf(new ChunkPos(mob.blockPosition())));
                for (var effect : mobEffectsForTier(mobTier)) {
                    mob.addEffect(new net.minecraft.world.effect.MobEffectInstance(effect));
                }
            }
        }
    }

    /** True si el jugador lleva puesta la máscara de contaminación en la cabeza. */
    public static boolean tieneMascara(ServerPlayer player) {
        if (player == null) return false;
        try {
            return player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD)
                    .is(com.angel.erosionflow.registry.EFItems.MASK.get());
        } catch (RuntimeException | LinkageError sinRegistro) {
            return false;
        }
    }

    static Block blockFor(AtmosGas gas) {
        return switch (gas) {
            case CO2 -> EFBlocks.CO2_LAYER.get();
            case CH4 -> EFBlocks.CH4_LAYER.get();
            case N2O -> EFBlocks.N2O_LAYER.get();
            case SO2 -> EFBlocks.SO2_LAYER.get();
            case HFC -> EFBlocks.HFC_LAYER.get();
            case SF6 -> EFBlocks.SF6_LAYER.get();
            case STEAM -> EFBlocks.STEAM_LAYER.get();
            case CO, DUST -> null;
        };
    }

    static Block concFor(AtmosGas gas) {
        return switch (gas) {
            case CO2 -> EFBlocks.CO2_CONC.get();
            case CH4 -> EFBlocks.CH4_CONC.get();
            case N2O -> EFBlocks.N2O_CONC.get();
            case SO2 -> EFBlocks.SO2_CONC.get();
            case HFC -> EFBlocks.HFC_CONC.get();
            case SF6 -> EFBlocks.SF6_CONC.get();
            case STEAM -> EFBlocks.STEAM_CONC.get();
            case CO, DUST -> null;
        };
    }

    static boolean isAnyLayer(BlockState state) {
        return state.getBlock() instanceof com.angel.erosionflow.blocks.SmogLayerBlock;
    }

    /**
     * Gas de la COLUMNA visible por emisor (null si apagado o no emisor):
     * uno solo por emisor (el dominante) para no multiplicar columnas.
     * horno/alto horno→SO2? no: horno normal→CO2, alto horno→SO2,
     * hoguera→CO2, hoguera de almas→SO2.
     */
    public static AtmosGas emitterLayerGas(BlockEntity be) {
        if (be == null || !(be.getLevel() instanceof ServerLevel sl)) return null;
        Emisiones.Tasa tasa = RegistroEmisores.tasaDe(sl, be, sl.getGameTime());
        if (tasa.vacia()) return null;
        AtmosGas best = null;
        int bestV = 0;
        for (AtmosGas gas : AtmosGas.values()) {
            if (blockFor(gas) == null) continue;
            int v = tasa.get(gas);
            if (v > bestV) { bestV = v; best = gas; }
        }
        return best;
    }

    /**
     * Réplica AdPother: cada emisor encendido apila UNA columna de su gas
     * dominante sobre sí mismo. Un techo sólido la atrapa. Tope de ops/tick.
     */
    static void growEmissionLayers(ServerLevel level, ChunkPos pos) {
        int ops = 0;
        for (RegistroEmisores.EmisorActivo activo : RegistroEmisores.emisoresActivosEnChunk(level, pos)) {
            if (ops >= EMIT_LAYER_OPS_PER_TICK) return;
            BlockEntity be = level.getBlockEntity(activo.pos());
            AtmosGas gas = emitterLayerGas(be);
            if (gas == null) continue;
            ConexionHumos.Conexion conexion = ConexionHumos.buscar(level, activo.pos());
            BlockPos inicio = conexion.tienePaso() && !conexion.obstruida()
                    ? conexion.boca() : activo.pos().above();
            if (growColumn(level, inicio, gas)) ops++;
        }
    }

    static boolean growColumn(ServerLevel level, BlockPos start, AtmosGas gas) {
        BlockPos cursor = start;
        Block wanted = blockFor(gas);
        if (wanted == null) return false;
        for (int h = 0; h < COLUMN_MAX_HEIGHT; h++) {
            if (cursor.getY() >= level.getMaxBuildHeight()) return false;
            BlockState st = level.getBlockState(cursor);
            if (st.is(wanted)) {
                int layers = st.getValue(SnowLayerBlock.LAYERS);
                if (layers < SnowLayerBlock.MAX_HEIGHT) {
                    level.setBlock(cursor, st.setValue(SnowLayerBlock.LAYERS, layers + 1), 3);
                    return true;
                }
                // 8 capas con presión (tier≥2): colapsan a concentración 1.
                Block conc = concFor(gas);
                if (conc != null && com.angel.erosionflow.blocks.ConcentrationRule.shouldCompact(layers,
                        tierOf(level, new ChunkPos(cursor)))) {
                    level.setBlock(cursor, conc.defaultBlockState(), 3);
                    return true;
                }
                cursor = cursor.above();
                continue;
            }
            // Capas o concentración de OTRO gas: se trepa por encima (la pluma
            // sale mezclada, no se pisan entre gases).
            if (isAnyLayer(st) || st.getBlock() instanceof com.angel.erosionflow.blocks.GasConcentrationBlock) {
                cursor = cursor.above();
                continue;
            }
            if ((st.isAir() || st.canBeReplaced()) && level.getFluidState(cursor).isEmpty()
                    && wanted.defaultBlockState().canSurvive(level, cursor)) {
                level.setBlock(cursor, wanted.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1), 3);
                return true;
            }
            return false;
        }
        return false;
    }

    /**
     * Recuperación natural (H6-F2): lenta, sin negativos, hasta que el
     * almacenamiento elimina la entrada del chunk limpio. La lluvia lava un
     * poco más y los árboles cercanos (muestreo de 4 columnas) ayudan apenas.
     */
    static void decay(ServerLevel level, AtmosphereStorage storage, ChunkPos pos) {
        double mult = Efectos.multiplicadorRecuperacion(Efectos.actual());
        if (mult <= 0) return;
        boolean raining = level.isRaining();
        boolean arboles = chunkTieneArboles(level, pos);
        int[] self = storage.copyOf(pos);
        for (AtmosGas gas : AtmosGas.values()) {
            int antes = self[gas.index];
            if (antes <= 0) continue;
            int next = AtmosphereSim.recuperar(antes,
                    (float) (AtmosphereSim.recoveryRateFor(gas) * mult),
                    raining, arboles, level.random.nextDouble());
            if (next != antes) storage.shift(pos, gas, next - antes);
        }
    }

    /** Partículas con tope por tier alrededor de jugadores cercanos (server las envía, sin paquetes). */
    static void spawnCappedParticles(ServerLevel level, ChunkPos pos, int[] levels, int tier) {
        int count = PARTICLES_BY_TIER[Math.min(tier, PARTICLES_BY_TIER.length - 1)];
        AtmosGas dom = AtmosphereSim.dominant(levels);
        var particle = dom == AtmosGas.SO2 ? ParticleTypes.ASH
                : dom == AtmosGas.DUST ? ParticleTypes.WHITE_ASH
                : dom == AtmosGas.CO ? ParticleTypes.SMOKE : ParticleTypes.LARGE_SMOKE;
        double cx = pos.getMinBlockX() + 8.0;
        double cz = pos.getMinBlockZ() + 8.0;
        for (ServerPlayer player : level.players()) {
            double dx = player.getX() - cx;
            double dz = player.getZ() - cz;
            if (dx * dx + dz * dz > PARTICLE_RADIUS * PARTICLE_RADIUS) continue;
            BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, player.blockPosition());
            for (int i = 0; i < count; i++) {
                double x = player.getX() + (level.random.nextDouble() - 0.5) * 16.0;
                double z = player.getZ() + (level.random.nextDouble() - 0.5) * 16.0;
                level.sendParticles(particle, x, surface.getY() + 1.0, z, 1, 2.0, 1.0, 2.0, 0.02);
            }
        }
    }
}
