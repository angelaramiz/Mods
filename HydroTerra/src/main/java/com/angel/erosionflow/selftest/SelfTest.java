package com.angel.erosionflow.selftest;

import com.angel.erosionflow.atmos.AtmosGas;
import com.angel.erosionflow.atmos.AtmosphereStorage;
import com.angel.erosionflow.blocks.EFBlocks;
import com.angel.erosionflow.multiblock.ScaffoldBoilerBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldBoilerBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldFunnelBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldFluidPortBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.file.Files;

/**
 * Self-test headless (sin entrar al juego): si existe el fichero
 * {@code selftest} junto al server (run/server/selftest), al arrancar el
 * servidor dedicado construye rigs (lavadora basic+mid, coquera, caldera,
 * bomba de aire), verifica arranque y fin de cada uno, escribe
 * SELFTEST PASS/FAIL en el log y apaga el servidor.
 *
 * <p>Solo vive si el marcador existe: en producción no hace nada. Todo
 * por API pública (setBlock, capabilities, tanques): cero clases cliente.
 * La bomba se verifica en blanco (extracción directa): su -2/s es
 * indistinguible de difusión/decaimiento en ticks normales.</p>
 */
@Mod.EventBusSubscriber(modid = com.angel.erosionflow.ErosionFlow.MODID,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public class SelfTest {
    private static boolean armed;
    private static int t0 = -1;
    private static boolean verdictDone;
    private static boolean startChecked;
    private static final StringBuilder report = new StringBuilder();

    // Módulos centrales de los rigs (chunks separados).
    private static final BlockPos WASH_BASIC = new BlockPos(0, 100, 0);
    private static final BlockPos WASH_MID = new BlockPos(100, 100, 0);
    private static final BlockPos COKE = new BlockPos(200, 100, 0);
    private static final BlockPos BOILER = new BlockPos(-100, 100, 0);
    private static final BlockPos PUMP = new BlockPos(0, 100, 100);
    /** Esquina de la plataforma ácida (chunk 6,6 exacto, y=100). */
    private static final BlockPos ACID = new BlockPos(96, 100, 96);

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        java.nio.file.Path marker = server.getServerDirectory().toPath().resolve("selftest");
        if (!Files.exists(marker)) return;
        armed = true;
        ServerLevel level = server.overworld();
        level.setWeatherParameters(999999, 0, false, false);
        // Lavadoras (ciclo con agua): polvo + 3000 agua.
        buildShell(level, WASH_BASIC, 1, EFBlocks.SCAFFOLD_WASHER.get());
        rigFluids(level, WASH_BASIC, 1, Fluids.WATER, 3000);
        feedDust(level, WASH_BASIC.above(), "erosionflow:mineral_dust");
        buildShell(level, WASH_MID, 2, EFBlocks.SCAFFOLD_WASHER.get());
        rigFluids(level, WASH_MID, 2, Fluids.WATER, 3000);
        feedDust(level, WASH_MID.above(), "erosionflow:deep_mineral_dust");
        // Coquera: 1 carbón, sin agua; suelta 500 creosota (solo puerto de salida).
        buildShell(level, COKE, 1, EFBlocks.SCAFFOLD_COKE_OVEN.get());
        set(level, COKE.offset(-2, 0, 0), EFBlocks.SCAFFOLD_FLUID_OUTPUT.get());
        feedDust(level, COKE.above(), "minecraft:coal");
        // Caldera: 1 carbón + 3000 agua; arde 400t y suelta 250 vapor.
        // (rigFluids ya deja entrada en +2 con agua y salida en -2.)
        buildShell(level, BOILER, 1, EFBlocks.SCAFFOLD_BOILER.get());
        rigFluids(level, BOILER, 1, Fluids.WATER, 3000);
        feedDust(level, BOILER.above(), "minecraft:coal");
        // Bomba de aire standalone: un bloque, sin formación.
        set(level, PUMP, EFBlocks.SCAFFOLD_AIR_PUMP.get());
        // Plataforma ácida: todo el chunk 6,6 en piedra a y=100 con cielo
        // abierto hasta arriba (si no, el heightmap apunta a las colinas).
        wipe(level, ACID.offset(8, 0, 8), 8);
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                level.setBlock(ACID.offset(dx, 0, dz), Blocks.STONE.defaultBlockState(), 3);
                for (int dy = 1; dy <= 40; dy++) {
                    level.setBlock(ACID.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        for (int[] c : new int[][]{{0, 0}, {6, 0}, {12, 0}, {-7, 0}, {0, 6}, {6, 6}}) {
            level.setChunkForced(c[0], c[1], true);
        }
        t0 = server.getTickCount();
        com.angel.erosionflow.ErosionFlow.LOGGER.warn("SELFTEST: 5 rigs construidos, t0={}", t0);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (!armed || verdictDone) return;
        MinecraftServer server = event.getServer();
        int t = server.getTickCount() - t0;
        if (t < 0) return;
        ServerLevel level = server.overworld();
        if (t >= 200 && !startChecked) {
            startChecked = true;
            checkWashStart(level, "basic", WASH_BASIC);
            checkWashStart(level, "mid", WASH_MID);
            checkCokeStart(level);
            checkBoilerStart(level);
            checkPump(level);
        }
        if (t >= 1100) {
            checkWashFinish(level, "basic", WASH_BASIC);
            checkWashFinish(level, "mid", WASH_MID);
            checkCokeFinish(level);
            checkBoilerIdle(level);
            checkAcid(level);
            boolean pass = !report.toString().contains("FAIL");
            com.angel.erosionflow.ErosionFlow.LOGGER.warn("SELFTEST {}:\n{}",
                    pass ? "PASS" : "FAIL", report);
            verdictDone = true;
            server.halt(false);
        }
        if (t > 3000 && !verdictDone) {
            com.angel.erosionflow.ErosionFlow.LOGGER.warn("SELFTEST FAIL: timeout\n{}", report);
            verdictDone = true;
            server.halt(false);
        }
    }

    // ------------------------------------------------------------------
    // Aserciones
    // ------------------------------------------------------------------

    private static void checkWashStart(ServerLevel level, String name, BlockPos mod) {
        String tag = name + "-wash-start";
        if (!moduleFormed(level, mod)) {
            report.append(tag).append(" FAIL: módulo no formado\n");
            return;
        }
        if (name.equals("mid") && moduleSize(level, mod) != 5) {
            report.append(tag).append(" FAIL: size mid != 5\n");
            return;
        }
        BlockPos inPort = firstPort(level, mod, name.equals("mid") ? 2 : 1, true);
        int water = inPort == null ? -1 : fluidAmount(level, inPort, Fluids.WATER);
        boolean funnelEmpty = funnelEmpty(level, mod.above());
        if (water == 2750 && funnelEmpty) {
            report.append(tag).append(" PASS\n");
        } else {
            report.append(tag).append(" FAIL: agua=").append(water)
                    .append(" embudo-vacío=").append(funnelEmpty).append('\n');
        }
    }

    private static void checkWashFinish(ServerLevel level, String name, BlockPos mod) {
        String tag = name + "-wash-finish";
        BlockPos outPort = firstPort(level, mod, name.equals("mid") ? 2 : 1, false);
        int dirty = outPort == null ? -1 : anyAmount(level, outPort);
        if (dirty >= 250) {
            report.append(tag).append(" PASS (sucia=").append(dirty).append(")\n");
        } else {
            report.append(tag).append(" FAIL: sucia=").append(dirty).append('\n');
        }
    }

    private static void checkCokeStart(ServerLevel level) {
        if (!moduleFormed(level, COKE)) {
            report.append("coke-start FAIL: no formado\n");
            return;
        }
        report.append(funnelEmpty(level, COKE.above()) ? "coke-start PASS\n" : "coke-start FAIL: carbón sin consumir\n");
    }

    private static void checkCokeFinish(ServerLevel level) {
        BlockPos outPort = firstPort(level, COKE, 1, false);
        int creo = outPort == null ? -1 : fluidAmount(level, outPort,
                com.angel.erosionflow.registry.EFFluids.CREOSOTE_OIL.get());
        boolean hasCoke = belowHas(level, COKE.below(), "erosionflow:coke");
        if (creo >= 500 && hasCoke) {
            report.append("coke-finish PASS (creosota=").append(creo).append(")\n");
        } else {
            report.append("coke-finish FAIL: creosota=").append(creo).append(" coque=").append(hasCoke).append('\n');
        }
    }

    private static void checkBoilerStart(ServerLevel level) {
        if (!moduleFormed(level, BOILER)) {
            report.append("boiler-start FAIL: no formado\n");
            return;
        }
        BlockPos inPort = firstPort(level, BOILER, 1, true);
        int water = inPort == null ? -1 : fluidAmount(level, inPort, Fluids.WATER);
        BlockPos outPort = firstPort(level, BOILER, 1, false);
        int steam = outPort == null ? -1 : fluidAmount(level, outPort,
                com.angel.erosionflow.registry.EFFluids.STEAM.get());
        boolean burning = level.getBlockEntity(BOILER)
                instanceof ScaffoldBoilerBlockEntity b && b.isBurning();
        // El vapor gotea 25 mb/40t durante la quemada: a T+200 ya hay de sobra.
        // La sal (1 por ciclo) queda en la tolva de abajo.
        if (water == 2750 && funnelEmpty(level, BOILER.above()) && burning && steam >= 50
                && belowHas(level, BOILER.below(), "erosionflow:salt")) {
            report.append("boiler-start PASS (ardiendo, vapor=").append(steam).append(", sal)\n");
        } else {
            report.append("boiler-start FAIL: agua=").append(water)
                    .append(" embudo-vacío=").append(funnelEmpty(level, BOILER.above()))
                    .append(" ardiendo=").append(burning)
                    .append(" vapor=").append(steam).append('\n');
        }
    }

    private static void checkBoilerIdle(ServerLevel level) {
        // 1 carbón = 400t de quemado: a T+1100 ya paró, con los 250 de vapor
        // completos (10 microcuotas x 25) y sin redrenar agua.
        BlockPos inPort = firstPort(level, BOILER, 1, true);
        int water = inPort == null ? -1 : fluidAmount(level, inPort, Fluids.WATER);
        BlockPos outPort = firstPort(level, BOILER, 1, false);
        int steam = outPort == null ? -1 : fluidAmount(level, outPort,
                com.angel.erosionflow.registry.EFFluids.STEAM.get());
        boolean burning = level.getBlockEntity(BOILER)
                instanceof ScaffoldBoilerBlockEntity b && b.isBurning();
        if (water == 2750 && steam == 250 && !burning) {
            report.append("boiler-idle PASS (ciclo único, sin redrenar)\n");
        } else {
            report.append("boiler-idle FAIL: agua=").append(water)
                    .append(" vapor=").append(steam)
                    .append(" ardiendo=").append(burning).append('\n');
        }
    }

    /**
     * Lluvia ácida determinista: SO2 a tope + 600 intentos directos sobre
     * plataforma de piedra. Debe corroer (cualquier etapa) y sembrar
     * charcos. Después, un charco a tope sobre grava debe dar lodo.
     */
    private static void checkAcid(ServerLevel level) {
        ChunkPos chunk = new ChunkPos(ACID);
        var storage = AtmosphereStorage.get(level);
        storage.set(chunk, AtmosGas.SO2, 5000);
        // Lluvia fija: el lodo sale casi seguro (evaporación al 4%, no al 60%).
        level.setWeatherParameters(0, 6000, true, false);
        for (int i = 0; i < 200; i++) {
            com.angel.erosionflow.atmos.AtmosphereTicker.acidRain(level, chunk, 3);
        }
        int cambiados = 0;
        int charcos = 0;
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                BlockPos p = ACID.offset(dx, 0, dz);
                var b = level.getBlockState(p).getBlock();
                if (b != Blocks.STONE) cambiados++;
                BlockPos top = ACID.offset(dx, 1, dz);
                if (isAcidFluid(level, top)) charcos++;
            }
        }
        if (cambiados > 0) {
            report.append("acid-corrode PASS (celdas tocadas=").append(cambiados).append(")\n");
        } else {
            report.append("acid-corrode FAIL: plataforma intacta\n");
        }
        if (charcos >= 3) {
            report.append("acid-charcos PASS (").append(charcos).append(")\n");
        } else {
            report.append("acid-charcos FAIL: solo ").append(charcos).append('\n');
        }
        // Flujo natural: fuente al borde + aire al este -> la física
        // vainilla lo lleva sola en unos ticks directos.
        BlockPos post = ACID.offset(1, 0, 1);
        BlockPos src = ACID.offset(1, 1, 1);
        BlockPos east = ACID.offset(2, 1, 1);
        level.setBlock(post, Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(src, com.angel.erosionflow.blocks.EFBlocks.ACID_WATER.get()
                .defaultBlockState(), 3);
        level.setBlock(east, Blocks.AIR.defaultBlockState(), 3);
        var acid = com.angel.erosionflow.registry.EFFluids.ACID_WATER.get();
        for (int i = 0; i < 12 && !isAcidFluid(level, east); i++) {
            acid.tick(level, src, level.getFluidState(src));
        }
        if (isAcidFluid(level, east)) {
            report.append("acid-flujo PASS (física vainilla)\n");
        } else {
            report.append("acid-flujo FAIL: no se extendió al este\n");
        }
        // Fuente a tope sobre grava -> lodo en ≤50 ticks propios.
        BlockPos g = ACID.offset(7, 0, 7);
        BlockPos gp = ACID.offset(7, 1, 7);
        level.setBlock(g, Blocks.GRAVEL.defaultBlockState(), 3);
        level.setBlock(gp, com.angel.erosionflow.blocks.EFBlocks.ACID_WATER.get()
                .defaultBlockState(), 3);
        boolean lodo = false;
        for (int i = 0; i < 50 && !lodo; i++) {
            var st = level.getBlockState(gp);
            if (!(st.getBlock() instanceof com.angel.erosionflow.blocks.AcidWaterBlock)) break;
            st.randomTick(level, gp, level.random);
            lodo = level.getBlockState(g).is(EFBlocks.ACID_MUD.get());
        }
        report.append(lodo ? "acid-lodo PASS\n" : "acid-lodo FAIL: sin lodo bajo el ácido\n");
    }

    /** true si la celda lleva agua ácida (fuente o fluyendo). */
    private static boolean isAcidFluid(ServerLevel level, BlockPos pos) {
        var type = level.getFluidState(pos).getType();
        return type == com.angel.erosionflow.registry.EFFluids.ACID_WATER.get()
                || type == com.angel.erosionflow.registry.EFFluids.ACID_WATER_FLOWING.get();
    }

    private static void checkPump(ServerLevel level) {        if (!(level.getBlockEntity(PUMP)
                instanceof com.angel.erosionflow.multiblock.AirPumpBlockEntity pump)) {
            report.append("pump FAIL: sin block entity\n");
            return;
        }
        // Extracción en blanco (determinista): 100 SF6, 10 pasos directos → 80.
        ChunkPos chunk = new ChunkPos(PUMP);
        var storage = AtmosphereStorage.get(level);
        storage.set(chunk, AtmosGas.SF6, 100);
        for (int i = 0; i < 10; i++) pump.scrubTick(level, PUMP);
        int left = storage.copyOf(chunk)[AtmosGas.SF6.index];
        if (left == 80) {
            report.append("pump PASS (100→80 en 10 pasos)\n");
        } else {
            report.append("pump FAIL: SF6=").append(left).append(" (esperaba 80)\n");
        }
    }

    // ------------------------------------------------------------------
    // Lecturas
    // ------------------------------------------------------------------

    private static boolean moduleFormed(ServerLevel level, BlockPos mod) {
        return level.getBlockEntity(mod)
                instanceof com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity m && m.isFormed();
    }

    private static int moduleSize(ServerLevel level, BlockPos mod) {
        return level.getBlockEntity(mod)
                instanceof com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity m ? m.getSize() : 0;
    }

    private static BlockPos firstPort(ServerLevel level, BlockPos mod, int half, boolean input) {
        for (var p : ScaffoldFluidPortBlockEntity.boundPortPositions(level, mod, half, input)) {
            return p;
        }
        return null;
    }

    private static int fluidAmount(ServerLevel level, BlockPos p, Fluid fluid) {
        if (level.getBlockEntity(p) instanceof ScaffoldFluidPortBlockEntity port) {
            var s = port.stored();
            if (!s.isEmpty() && s.getFluid() == fluid) return s.getAmount();
        }
        return -1;
    }

    private static int anyAmount(ServerLevel level, BlockPos p) {
        if (level.getBlockEntity(p) instanceof ScaffoldFluidPortBlockEntity port) {
            var s = port.stored();
            if (!s.isEmpty()) return s.getAmount();
        }
        return -1;
    }

    private static boolean funnelEmpty(ServerLevel level, BlockPos p) {
        return !(level.getBlockEntity(p) instanceof ScaffoldFunnelBlockEntity f)
                || f.peekBuffer().isEmpty();
    }

    private static boolean belowHas(ServerLevel level, BlockPos below, String itemId) {
        var be = level.getBlockEntity(below);
        if (be == null) return false;
        var handler = be.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).orElse(null);
        if (handler == null) return false;
        for (int i = 0; i < handler.getSlots(); i++) {
            var st = handler.getStackInSlot(i);
            if (!st.isEmpty() && String.valueOf(ForgeRegistries.ITEMS.getKey(st.getItem())).equals(itemId)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------
    // Construcción de rigs
    // ------------------------------------------------------------------

    private static void wipe(ServerLevel level, BlockPos center, int r) {
        for (int dy = -3; dy <= 4; dy++)
            for (int dz = -r; dz <= r; dz++)
                for (int dx = -r; dx <= r; dx++) {
                    level.setBlock(center.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                }
    }

    /** Cáscara basic/mid (half) con el módulo dado: marcos, soportes, controlador norte, embudo y tolva. */
    private static void buildShell(ServerLevel level, BlockPos m, int half, Block moduleBlock) {
        wipe(level, m, half + 4);
        var casing = EFBlocks.PRIMITIVE_SUPPORT.get().defaultBlockState();
        var frame = EFBlocks.SCAFFOLD_FRAME.get().defaultBlockState();
        for (int dy = -1; dy <= 1; dy++)
            for (int dz = -half; dz <= half; dz++)
                for (int dx = -half; dx <= half; dx++) {
                    BlockPos p = m.offset(dx, dy, dz);
                    boolean corner = Math.abs(dy) == 1 && Math.abs(dx) == half && Math.abs(dz) == half;
                    level.setBlock(p, corner ? frame : casing, 3);
                }
        set(level, m, moduleBlock);
        set(level, m.offset(0, 0, -half), EFBlocks.SCAFFOLD_CONTROLLER.get());
        set(level, m.above(), EFBlocks.SCAFFOLD_FUNNEL.get());
        level.setBlock(m.below(), Blocks.HOPPER.defaultBlockState(), 3);
    }

    /** Puertos este/oeste adosados fuera + agua en el de entrada. */
    private static void rigFluids(ServerLevel level, BlockPos m, int half, Fluid fluid, int mb) {
        BlockPos inPort = m.offset(half + 1, 0, 0);
        set(level, inPort, EFBlocks.SCAFFOLD_FLUID_INPUT.get());
        BlockPos outPort = m.offset(-(half + 1), 0, 0);
        set(level, outPort, EFBlocks.SCAFFOLD_FLUID_OUTPUT.get());
        fillPort(level, inPort, fluid, mb);
    }

    private static void set(ServerLevel level, BlockPos p, Block b) {
        level.setBlock(p, b.defaultBlockState(), 3);
    }

    private static void fillPort(ServerLevel level, BlockPos p, Fluid fluid, int mb) {
        if (level.getBlockEntity(p) instanceof ScaffoldFluidPortBlockEntity port) {
            port.fill(new FluidStack(fluid, mb), FluidAction.EXECUTE);
        }
    }

    private static void feedDust(ServerLevel level, BlockPos funnelPos, String itemId) {
        if (level.getBlockEntity(funnelPos) instanceof ScaffoldFunnelBlockEntity funnel) {
            var stack = new ItemStack(
                    ForgeRegistries.ITEMS.getValue(new ResourceLocation(itemId)), 1);
            funnel.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP)
                    .ifPresent(h -> h.insertItem(0, stack, false));
        }
    }
}
