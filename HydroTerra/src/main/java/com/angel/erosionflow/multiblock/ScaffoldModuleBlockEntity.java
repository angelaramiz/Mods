package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.chem.Stoichiometry;
import com.angel.erosionflow.recipe.ErosionFlowRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.List;
import java.util.Optional;

/**
 * Base de los módulos centrales del multibloque (trituradora, fundidora…).
 * Cada módulo define su id ({@link #moduleId()}) y solo procesa recetas
 * {@code erosionflow:scaffold} de SU módulo.
 *
 * <p>Entrada física, sin GUI: aspira las Entidades de ítem lanzadas a la
 * boca del embudo (área 3x2x3 sobre él), busca receta de su módulo y la
 * procesa a velocidad por tier según el controlador (caras horizontales
 * adyacentes). Al terminar deja el resultado en la tolva vanilla de
 * debajo y, si la tirada de {@link Stoichiometry#roll} sale, el
 * subproducto humea por encima de la chimenea como capa de gas real.</p>
 */
public abstract class ScaffoldModuleBlockEntity extends BlockEntity {
    private static final String TAG_JOB = "Job";
    private static final String TAG_PROGRESS = "Progress";
    private static final String TAG_COOLDOWN = "Cooldown";
    private static final String TAG_WEAR = "Wear";
    private static final String TAG_INPUT = "Input";

    /** Tras expulsar el resultado, no coge ítems otro rato (evita bucles). */
    static final int EJECT_COOLDOWN_TICKS = 100;

    /** Cocciones/ciclos entre mantenimientos (sumidero de lingotes). */
    static final int WEAR_MAX = 64;

    /** Lanes de proceso en paralelo (el mid usa los 2, el basic solo el 0). */
    static final int LANES = 2;

    private boolean formed;
    private int tier;
    /** Tamaño formado (3 basic, 5 mid): 2 lanes y subproductos solo en mid. */
    private int size;
    private int cooldown;
    /** Cocciones acumuladas desde el último mantenimiento (NBT). */
    private int wear;
    /** Aviso de desgaste ya registrado (transitorio: reavisa al recargar). */
    private boolean wornNotified;
    private final ResourceLocation[] jobs = new ResourceLocation[LANES];
    private final int[] progresses = new int[LANES];
    /** Copia del input consumido por lane: al terminar se tiran TODAS sus recetas. */
    private final ItemStack[] jobInputs = {ItemStack.EMPTY, ItemStack.EMPTY};
    /** Tier de calor del combustible usado por lane (0 sin, 1-3; FuelTiers). */
    protected final int[] jobHeat = new int[LANES];
    /** Posición del controlador que formó la estructura (para la cara trasera). */
    private BlockPos controllerPos;

    protected ScaffoldModuleBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** Id del módulo (bloque central): filtra sus recetas. */
    public abstract String moduleId();

    public boolean isRunning() {
        if (!formed) return false;
        for (ResourceLocation job : jobs) {
            if (job != null) return true;
        }
        return false;
    }

    public boolean isFormed() {
        return formed;
    }

    public int getTier() {
        return tier;
    }

    public int getSize() {
        return size;
    }

    /**
     * Desgaste: +1 por cocción terminada (la caldera por ciclo, la bomba
     * por tiempo). A tope, la máquina para hasta reparar con 1 lingote
     * de hierro/cobre en el embudo: lo que produce la mantiene (sumidero
     * de recursos, no castigo). Transitorio el aviso, persistente el contador.
     */
    public boolean isWornOut() {
        return wear >= WEAR_MAX;
    }

    /** Puro para tests: el contador alcanzó el tope. */
    static boolean needsMaintenance(int wear) {
        return wear >= WEAR_MAX;
    }

    /** Suma 1 de desgaste (para ciclos propios como la caldera). */
    protected void addWear() {
        wear++;
    }

    /**
     * Puerta de desgaste: a tope para hasta reparar con 1 lingote de
     * hierro/cobre del embudo (lo que la máquina produce la mantiene).
     * Sin lingote espera en silencio tras un aviso. OJO compactadora:
     * si está gastada y el embudo trae justo 2 lingotes, la reparación
     * come 1 y la lámina espera al siguiente.
     */
    protected boolean wearGate(Level level, BlockPos pos) {
        if (!isWornOut()) return true;
        if (level.getBlockEntity(pos.above()) instanceof ScaffoldFunnelBlockEntity funnel
                && funnel.consumeRepairIngot()) {
            wear = 0;
            wornNotified = false;
            setChanged();
            com.angel.erosionflow.ErosionFlow.LOGGER.info(
                    "[erosionflow] {} en {} reparado (desgaste a 0)", moduleId(), pos);
            return true;
        }
        if (!wornNotified) {
            wornNotified = true;
            com.angel.erosionflow.ErosionFlow.LOGGER.warn(
                    "[erosionflow] {} en {} necesita mantenimiento: 1 lingote de hierro/cobre en el embudo",
                    moduleId(), pos);
        }
        return false;
    }

    /**
     * Uso de fluido de entrada FUERA de recetas (caldera: agua; fundidora:
     * creosota opcional). El panel lo combina con lo que declaren las
     * recetas para decidir qué secciones de puertos mostrar.
     */
    public boolean usesFluidInput() {
        return false;
    }

    /**
     * Si el fluido de entrada es obligatorio para arrancar (caldera sí;
     * fundidora no: funde lento sin combustible). El panel solo pinta el
     * aviso rojo "sin puertos" cuando es obligatorio.
     */
    public boolean requiresFluidInput() {
        return false;
    }

    /** Uso de fluido de salida fuera de recetas (caldera: vapor). */
    public boolean usesFluidOutput() {
        return false;
    }

    /** Si deposita ítems debajo al terminar (la caldera quema sin dejar nada). */
    public boolean hasItemOutput() {
        return true;
    }

    /** Lanes activos en este tamaño (mid=2, basic=1). */
    public int parallelism() {
        return size == 5 ? LANES : 1;
    }

    /** Solo el mid da subproductos (el basic es 1 ítem limpio). */
    public boolean byproductsEnabled() {
        return size == 5;
    }

    /**
     * Puertos de fluido LIGADOS a esta máquina (los de sus caras,
     * embebidos o adosados fuera). Sin escaneos por radio: cada puerto
     * pertenece a la máquina cuya cara toca.
     */
    public java.util.List<net.minecraftforge.fluids.capability.IFluidHandler> boundFluidPorts(boolean input) {
        java.util.List<net.minecraftforge.fluids.capability.IFluidHandler> out = new java.util.ArrayList<>();
        Level level = getLevel();
        if (level == null) return out;
        int half = size == 5 ? 2 : 1;
        for (BlockPos p : ScaffoldFluidPortBlockEntity.boundPortPositions(level, getBlockPos(), half, input)) {
            if (level.getBlockEntity(p) instanceof ScaffoldFluidPortBlockEntity port) {
                out.add(port.tankHandler());
            }
        }
        return out;
    }

    /** Progreso de la primera lane activa (para Jade); 0 si ninguna. */
    public int getProgress() {
        int lane = activeLane();
        return lane < 0 ? 0 : progresses[lane];
    }

    /** Receta en curso de la primera lane activa (para Jade); null si ninguna. */
    public ResourceLocation getJob() {
        int lane = activeLane();
        return lane < 0 ? null : jobs[lane];
    }

    /** Input en curso de la primera lane activa (para Jade); vacío si ninguna. */
    public ItemStack getJobInput() {
        int lane = activeLane();
        return lane < 0 ? ItemStack.EMPTY : jobInputs[lane].copy();
    }

    private int activeLane() {
        for (int i = 0; i < LANES; i++) {
            if (jobs[i] != null) return i;
        }
        return -1;
    }

    /** Primera lane libre bajo el paralelismo actual, o -1. Puro: testeable. */
    static int firstFreeLane(ResourceLocation[] jobs, int parallelism) {
        for (int i = 0; i < Math.min(parallelism, jobs.length); i++) {
            if (jobs[i] == null) return i;
        }
        return -1;
    }

    /** Log de diagnóstico una sola vez por clave y sesión (evita spam del ticker). */
    private static final java.util.Set<String> DIAG_LOGGED =
            java.util.Collections.synchronizedSet(new java.util.HashSet<>());

    static void diagOnce(String key, java.util.function.Supplier<String> message) {
        if (DIAG_LOGGED.add(key)) {
            com.angel.erosionflow.ErosionFlow.LOGGER.warn(message.get());
        }
    }

    /**
     * Inserción directa (clic con el ítem en el embudo): no depende de la
     * entidad lanzada. Solo acepta si hay receta de SU módulo y está formada.
     */
    public boolean tryInsertFromHand(ItemStack held) {
        Level level = getLevel();
        if (level == null || level.isClientSide || !formed || held.isEmpty()) return false;
        if (!wearGate(level, getBlockPos())) return false;
        int lane = firstFreeLane(jobs, parallelism());
        if (lane < 0) return false;
        SingleStackContainer probe = new SingleStackContainer();
        probe.setInput(held);
        java.util.List<ErosionFlowRecipe> options = ErosionFlowRecipe.findAllFor(level, probe, moduleId());
        if (options.isEmpty()) return false;
        ErosionFlowRecipe match = options.get(level.random.nextInt(options.size()));
        if (!checkStartFluids(level, getBlockPos(), match, lane)) return false;
        jobs[lane] = match.getId();
        progresses[lane] = 0;
        jobInputs[lane] = held.copyWithCount(1);
        held.shrink(match.getConsume());
        setChanged();
        return true;
    }

    /** Latido de 20 ticks: sondea el controlador (formed/tier/size) y procesa. */
    public void revalidate(Level level, BlockPos pos) {
        cooldown = Math.max(0, cooldown - 20);
        boolean changed = false;
        boolean wasFormed = formed;
        formed = false;
        tier = 0;
        size = 0;
        // El controlador queda a distancia 1 (basic) o 2 (mid): anillos.
        outer:
        for (int ring = 1; ring <= 2; ring++) {
            for (int dz = -ring; dz <= ring; dz++)
                for (int dx = -ring; dx <= ring; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                    if (level.getBlockEntity(pos.offset(dx, 0, dz)) instanceof ScaffoldControllerBlockEntity c
                            && c.isFormed()) {
                        formed = true;
                        tier = c.getTier();
                        size = c.getSize();
                        controllerPos = pos.offset(dx, 0, dz);
                        break outer;
                    }
                }
        }
        if (formed) {
            if (!wasFormed) {
                com.angel.erosionflow.ErosionFlow.LOGGER.info(
                        "[erosionflow] módulo {} en {} formado (tier {}, size {})",
                        moduleId(), pos, tier, size);
            }
            // Intemperie + lluvia ácida: la estructura sin techo se desgasta.
            if (level instanceof net.minecraft.server.level.ServerLevel sl
                    && sl.getGameTime() % 400 == 0
                    && com.angel.erosionflow.atmos.AtmosphereTicker
                            .acidRainWears(sl, pos.above().above())
                    && wear < WEAR_MAX) {
                wear++;
                changed = true;
            }
            changed |= process(level, pos);
        } else {
            // Diagnóstico: el módulo ve el mundo pero no encuentra controlador
            // formado (anillos 1-2, mismo nivel). Una línea por cambio de estado.
            if (wasFormed) {
                com.angel.erosionflow.ErosionFlow.LOGGER.warn(
                        "[erosionflow] módulo {} en {} perdió su controlador formado",
                        moduleId(), pos);
            }            for (int i = 0; i < LANES; i++) {
                changed |= jobs[i] != null || progresses[i] != 0 || !jobInputs[i].isEmpty();
                jobs[i] = null;
                progresses[i] = 0;
                jobInputs[i] = ItemStack.EMPTY;
                jobHeat[i] = 0;
            }
        }
        if (level instanceof net.minecraft.server.level.ServerLevel sl) {
            // H6-F1: mantiene el registro de emisores al día con el estado real
            // (encendido/procesando); los apagados no quedan registrados.
            com.angel.erosionflow.atmos.RegistroEmisores.actualizar(sl, pos);
        }
        if (changed) setChanged();
    }

    protected boolean process(Level level, BlockPos pos) {
        boolean changed = false;
        for (int lane = 0; lane < LANES; lane++) {
            changed |= processLane(level, pos, lane);
        }
        return changed;
    }

    private boolean processLane(Level level, BlockPos pos, int lane) {
        if (jobs[lane] == null) {
            if (lane >= parallelism() || cooldown > 0) return false;
            return tryStartJob(level, pos, lane);
        }
        Optional<ErosionFlowRecipe> recipe = findRecipe(level, jobs[lane]);
        if (recipe.isEmpty()) {
            jobs[lane] = null;
            progresses[lane] = 0;
            jobInputs[lane] = ItemStack.EMPTY;
            jobHeat[lane] = 0;
            return true;
        }
        progresses[lane] += 20;
        // Duración efectiva: ÷ tier de estructura y ÷ divisor de calor
        // (combustible de la fundidora y/o caldera de vapor en la espalda).
        double speed = Math.max(1, tier) * heatDivisor(lane);
        int tickCost = Math.max(20, (int) Math.round(recipe.get().getDuration() / speed));
        if (progresses[lane] < tickCost) {
            onActiveTick(level, pos);
            return true;
        }
        // Sin hueco para el subproducto líquido: pausa y reintenta (no limpia el job).
        if (!checkFinishFluids(level, pos, recipe.get(), lane)) return true;
        // Un ítem = una cocción: limpiar el job o genera infinito.
        progresses[lane] = 0;
        jobs[lane] = null;
        cooldown = EJECT_COOLDOWN_TICKS;
        applyFinishFluids(level, pos, recipe.get(), lane);
        finish(level, pos, lane, recipe.get());
        jobInputs[lane] = ItemStack.EMPTY;
        jobHeat[lane] = 0;
        return true;
    }

    /** Divisor de velocidad por calor: combustible del job (y caldera acoplada). */
    protected float heatDivisor(int lane) {
        float fuel = com.angel.erosionflow.chem.FuelTiers.divisor(jobHeat[lane]);
        float boiler = boilerAttached() ? 1.5f : 1f;
        return Math.max(fuel, boiler);
    }

    /**
     * true si hay una caldera formada y ardiendo pegada a la CARA TRASERA
     * (la opuesta al controlador, a 1-3 bloques). La coquera queda exenta:
     * la pirolisis real va sin aire.
     */
    boolean boilerAttached() {
        if (!formed || controllerPos == null || ScaffoldPattern.COKE_OVEN_ID.equals(moduleId())) return false;
        Level level = getLevel();
        if (level == null) return false;
        BlockPos me = getBlockPos();
        int dx = me.getX() - controllerPos.getX();
        int dz = me.getZ() - controllerPos.getZ();
        Direction back = Direction.fromDelta(dx > 0 ? 1 : dx < 0 ? -1 : 0, 0, dz > 0 ? 1 : dz < 0 ? -1 : 0);
        if (back == null) return false;
        for (int d = 1; d <= 3; d++) {
            BlockPos p = me.relative(back, d);
            if (level.getBlockEntity(p) instanceof ScaffoldBoilerBlockEntity boiler
                    && boiler.isFormed() && boiler.isBurning()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Ganchos de fluidos para módulos con líquidos (lavadora): por
     * defecto no hacen nada. {@code checkStartFluids} puede consumir la
     * entrada (se llama al aceptar el job); si la salida no tiene hueco,
     * el proceso pausa sin limpiar el job. El parámetro {@code lane}
     * permite resolver recursos por cocción (combustible de la fundidora
     * con su temperatura).
     */
    protected boolean checkStartFluids(Level level, BlockPos pos, ErosionFlowRecipe recipe, int lane) {
        return true;
    }

    protected boolean checkFinishFluids(Level level, BlockPos pos, ErosionFlowRecipe recipe, int lane) {
        return true;
    }

    protected void applyFinishFluids(Level level, BlockPos pos, ErosionFlowRecipe recipe, int lane) {
    }

    /**
     * Latido con job activo (cada 20 ticks por lane en marcha). Por
     * defecto nada; el coke oven ventea vapor aquí.
     */
    protected void onActiveTick(Level level, BlockPos pos) {
    }

    /** Coge 1 ítem del buffer del embudo (pipes) o del área de la boca si le encaja receta. */
    private boolean tryStartJob(Level level, BlockPos pos, int lane) {
        if (!wearGate(level, pos)) return false;
        // 1. Buffer del embudo de entrada (lo llenan pipes, el pull de arriba o el jugador).
        if (level.getBlockEntity(pos.above()) instanceof ScaffoldFunnelBlockEntity funnel) {
            ItemStack peek = funnel.peekBuffer().copy();
            if (!peek.isEmpty()) {
                SingleStackContainer probe = new SingleStackContainer();
                probe.setInput(peek);
                java.util.List<ErosionFlowRecipe> options =
                        ErosionFlowRecipe.findAllFor(level, probe, moduleId());
                if (options.isEmpty()) {
                    diagOnce("norecipe:" + moduleId() + ":" + peek.getItem(),
                            () -> "[erosionflow] " + moduleId() + " en " + pos
                                    + " no tiene receta para " + peek.getItem());
                } else {
                    ErosionFlowRecipe match = options.get(level.random.nextInt(options.size()));
                    if (!checkStartFluids(level, pos, match, lane)) {
                        diagOnce("nofluid:" + match.getId(),
                                () -> "[erosionflow] " + match.getId() + " en " + pos
                                        + " no arranca por fluidos de entrada"
                                        + " (clase=" + getClass().getSimpleName() + ")");
                        return false;
                    }
                    jobs[lane] = match.getId();
                    progresses[lane] = 0;
                    jobInputs[lane] = peek.copy();
                    jobInputs[lane].setCount(1);
                    funnel.consumeBuffer(match.getConsume());
                    return true;
                }
            }
        }
        // 2. Entidades lanzadas a la boca: 3 de ancho x 2 de alto sobre el módulo.
        List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class,
                new AABB(pos.offset(-1, 1, -1), pos.offset(1, 2, 1)));
        for (ItemEntity entity : items) {
            ItemStack stack = entity.getItem();
            SingleStackContainer probe = new SingleStackContainer();
            probe.setInput(stack);
            java.util.List<ErosionFlowRecipe> options = ErosionFlowRecipe.findAllFor(level, probe, moduleId());
            if (options.isEmpty()) continue;
            ErosionFlowRecipe match = options.get(level.random.nextInt(options.size()));
            if (!checkStartFluids(level, pos, match, lane)) return false;
            jobs[lane] = match.getId();
            progresses[lane] = 0;
            jobInputs[lane] = stack.copyWithCount(1);
            stack.shrink(match.getConsume());
            if (stack.isEmpty()) entity.discard();
            else entity.setItem(stack);
            return true;
        }
        return false;
    }

    /** Deja el resultado en el inventario de debajo; el subproducto humea por la chimenea. */
    private void finish(Level level, BlockPos pos, int lane, ErosionFlowRecipe recipe) {
        // Desgaste: una cocción más hacia el mantenimiento.
        wear++;
        // Tirada del resultado (el lavado pierde polvo con cierta probabilidad).
        boolean yielded = Stoichiometry.roll(recipe.getResultChance(), Stoichiometry.MAX_CHANCE,
                level.random.nextInt(Stoichiometry.MAX_CHANCE));
        String outDesc = "(sin resultado)";
        if (yielded) {
            ItemStack out = recipe.getResultItem(level.registryAccess());
            outDesc = out.getItem() + " x" + out.getCount();
            // Producto principal: primero el de abajo (línea principal) y, si
            // no cabe todo, repartido entre los demás inventarios del 5x3x5.
            ItemStack leftover = insertAcross(itemOutputs(level, pos, true), out);
            if (!leftover.isEmpty()) {
                BlockPos mouth = pos.above().above();
                level.addFreshEntity(new ItemEntity(level, mouth.getX() + 0.5, mouth.getY() + 0.2,
                        mouth.getZ() + 0.5, leftover));
            }
        }
        // Multi-yield: TODAS las recetas del input tiran su chance, no solo la elegida.
        int extras = yieldExtras(level, pos, recipe, jobInputs[lane]);
        boolean byproduct = dropByproduct(level, pos, recipe);
        com.angel.erosionflow.ErosionFlow.LOGGER.info(
                "Scaffold terminó {}: {} (+{} extras, subproducto: {})", recipe.getId(),
                outDesc, extras, byproduct ? "sí" : "no");
    }

    /**
     * Tira cada receta compatible con el input (menos la principal) y
     * deposita lo que salga. SOLO en mid (el basic es 1 ítem limpio):
     * sin este gate el basic rendía ~1.4 por polvo y parecía duplicar.
     * Puro el reparto de tiradas: testeable.
     */
    private int yieldExtras(Level level, BlockPos pos, ErosionFlowRecipe main, ItemStack input) {
        if (!byproductsEnabled() || input.isEmpty()) return 0;
        SingleStackContainer probe = new SingleStackContainer();
        probe.setInput(input.copy());
        java.util.List<ErosionFlowRecipe> won = rollExtras(
                ErosionFlowRecipe.findAllFor(level, probe, moduleId()), main.getId(),
                () -> level.random.nextInt(Stoichiometry.MAX_CHANCE));
        int n = 0;
        for (ErosionFlowRecipe r : won) {
            ItemStack leftover = insertAcross(itemOutputs(level, pos, true),
                    r.getResultItem(level.registryAccess()));
            if (!leftover.isEmpty()) {
                BlockPos mouth = pos.above().above();
                level.addFreshEntity(new ItemEntity(level, mouth.getX() + 0.5, mouth.getY() + 0.2,
                        mouth.getZ() + 0.5, leftover));
            }
            n++;
        }
        return n;
    }

    /**
     * De los candidatos, devuelve los que ganan su tirada (sin contar la
     * receta principal). Los rolls vienen de fuera para poder testearlo.
     */
    static java.util.List<ErosionFlowRecipe> rollExtras(
            java.util.List<ErosionFlowRecipe> candidates, ResourceLocation mainId,
            java.util.function.IntSupplier rolls) {
        java.util.List<ErosionFlowRecipe> won = new java.util.ArrayList<>();
        for (ErosionFlowRecipe r : candidates) {
            if (r.getId().equals(mainId)) continue;
            if (Stoichiometry.roll(r.getResultChance(), Stoichiometry.MAX_CHANCE, rolls.getAsInt())) {
                won.add(r);
            }
        }
        return won;
    }

    /**
     * Inventarios de salida detectados en el 7x3x7 alrededor del módulo
     * (en mid la pared queda a 2 y los adosados a 3).
     * Con {@code includeMain} va primero el de debajo (tolva/embudo de
     * salida: la línea principal). Los embudos de entrada (arriba o de
     * máquinas vecinas) NUNCA cuentan como salida. Varios permitidos.
     */
    java.util.List<net.minecraftforge.items.IItemHandler> itemOutputs(Level level, BlockPos pos,
                                                                            boolean includeMain) {
        java.util.List<net.minecraftforge.items.IItemHandler> out = new java.util.ArrayList<>();
        BlockEntity below = level.getBlockEntity(pos.below());
        if (includeMain && below != null) {
            below.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).ifPresent(out::add);
        }
        BlockEntity funnel = level.getBlockEntity(pos.above());
        for (int dy = -1; dy <= 1; dy++)
            for (int dz = -3; dz <= 3; dz++)
                for (int dx = -3; dx <= 3; dx++) {
                    BlockPos p = pos.offset(dx, dy, dz);
                    BlockEntity be = level.getBlockEntity(p);
                    if (be == null || be == below || be == funnel) continue;
                    if (be instanceof ScaffoldFunnelBlockEntity) continue;
                    be.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).ifPresent(out::add);
                }
        return out;
    }

    /** Mete la pila repartida entre los handlers; devuelve lo que no cupo. */
    static ItemStack insertAcross(java.util.List<net.minecraftforge.items.IItemHandler> handlers,
                                  ItemStack stack) {
        ItemStack rest = stack.copy();
        for (net.minecraftforge.items.IItemHandler h : handlers) {
            if (rest.isEmpty()) break;
            rest = ItemHandlerHelper.insertItemStacked(h, rest, false);
        }
        return rest;
    }

    /**
     * Subproducto: las capas de gas humean sobre la chimenea; los ítems
     * sólidos van SOLO a los demás inventarios del 5x3x5 (NUNCA al de
     * debajo: así no contaminan la línea principal del producto). Si no
     * hay ninguno, se escupen por la boca. Devuelve si soltó algo.
     */
    private boolean dropByproductInner(Level level, BlockPos pos, ErosionFlowRecipe recipe) {
        ItemStack byproduct = recipe.getByproduct();
        if (byproduct.isEmpty()) return false;
        boolean hit = Stoichiometry.roll(recipe.getChance(), Stoichiometry.MAX_CHANCE,
                level.random.nextInt(Stoichiometry.MAX_CHANCE));
        if (!hit) return false;
        if (byproduct.getItem() instanceof BlockItem blockItem
                && blockItem.getBlock() instanceof com.angel.erosionflow.blocks.SmogLayerBlock layerBlock) {
            return growGasLayer(level, pos.above().above(), layerBlock);
        }
        var secondary = itemOutputs(level, pos, false);
        ItemStack leftover = secondary.isEmpty()
                ? byproduct.copy()
                : insertAcross(secondary, byproduct.copy());
        if (!leftover.isEmpty()) {
            BlockPos mouth = pos.above().above();
            level.addFreshEntity(new ItemEntity(level, mouth.getX() + 0.5, mouth.getY() + 0.2,
                    mouth.getZ() + 0.5, leftover));
        }
        return true;
    }

    /** Apila una capa de gas (tope 8) si hay hueco. */
    private static boolean growGasLayer(Level level, BlockPos target,
                                        com.angel.erosionflow.blocks.SmogLayerBlock layerBlock) {
        // Admite aire o más de la misma capa hasta apilarse a 8.
        BlockState existing = level.getBlockState(target);
        if (!existing.isAir() && existing.getBlock() != layerBlock) return false;
        int layers = existing.isAir() ? 1 : Mth.clamp(existing.getValue(SnowLayerBlock.LAYERS) + 1, 1, 8);
        level.setBlock(target, layerBlock.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers), 3);
        return true;
    }

    private static Optional<ErosionFlowRecipe> findRecipe(Level level, ResourceLocation id) {
        return level.getRecipeManager()
                .getAllRecipesFor(com.angel.erosionflow.recipe.EFRecipes.SCAFFOLD_TYPE.get()).stream()
                .filter(r -> r.getId().equals(id))
                .findFirst();
    }

    /** Subproducto solo en mid (el basic es 1 ítem limpio por diseño). */
    private boolean dropByproduct(Level level, BlockPos pos, ErosionFlowRecipe recipe) {
        if (!byproductsEnabled()) return false;
        return dropByproductInner(level, pos, recipe);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt(TAG_COOLDOWN, cooldown);
        tag.putInt(TAG_WEAR, wear);
        for (int i = 0; i < LANES; i++) {
            tag.putInt(TAG_PROGRESS + i, progresses[i]);
            if (jobs[i] != null) tag.putString(TAG_JOB + i, jobs[i].toString());
            if (!jobInputs[i].isEmpty()) tag.put(TAG_INPUT + i, jobInputs[i].save(new CompoundTag()));
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        cooldown = tag.getInt(TAG_COOLDOWN);
        wear = tag.getInt(TAG_WEAR);
        for (int i = 0; i < LANES; i++) {
            progresses[i] = tag.getInt(TAG_PROGRESS + i);
            jobs[i] = tag.contains(TAG_JOB + i) ? new ResourceLocation(tag.getString(TAG_JOB + i)) : null;
            jobInputs[i] = tag.contains(TAG_INPUT + i)
                    ? ItemStack.of(tag.getCompound(TAG_INPUT + i)) : ItemStack.EMPTY;
        }
        // Migración de mundos con el formato de 1 lane (Job/Progress sueltos).
        if (!tag.contains(TAG_JOB + 0) && tag.contains(TAG_JOB)) {
            jobs[0] = new ResourceLocation(tag.getString(TAG_JOB));
            progresses[0] = tag.getInt(TAG_PROGRESS);
        }
    }
}
