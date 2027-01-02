package com.angel.erosionflow.events;

import com.angel.erosionflow.atmos.AtmosphereStorage;
import com.angel.erosionflow.atmos.AtmosphereTicker;
import com.angel.erosionflow.atmos.AtmosGas;
import com.angel.erosionflow.atmos.AtmosphereSim;
import com.angel.erosionflow.lith.LithificationTicker;
import com.angel.erosionflow.net.Net;
import com.angel.erosionflow.util.ChunkTracker;
import com.mojang.brigadier.Command;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(bus = Mod.EventBusSubscriber.Bus.FORGE)
public class CommonEvents {
    @SubscribeEvent
    public static void onWorldTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (event.level.isClientSide()) return;
        if (!(event.level instanceof ServerLevel sl)) return;
        int tick = (int) (sl.getServer().getTickCount() & Integer.MAX_VALUE);
        AtmosphereTicker.procesarDetecciones(sl);
        var loaded = ChunkTracker.getLoaded(sl.dimension());
        for (var pos : loaded) {
            LithificationTicker.tickChunk(sl, pos, tick);
            AtmosphereTicker.tickChunk(sl, pos, tick);
        }
        if (tick % Net.GAS_SYNC_INTERVAL == 0) {
            Net.syncAir(sl);
        }
        if (tick % 20 == 0) {
            AtmosphereTicker.applyAirEffects(sl);
        }
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (event.getChunk() instanceof LevelChunk lc) {
            ChunkTracker.add(sl.dimension(), lc.getPos());
            // H6-F1: restaura emisores activos y detecta fuentes estáticas una sola vez.
            com.angel.erosionflow.atmos.RegistroEmisores.alCargarChunk(sl, lc);
            com.angel.erosionflow.atmos.AtmosphereTicker.encolarDeteccionEstaticas(sl, lc.getPos());
            com.angel.erosionflow.atmos.AtmosphereTicker.alCargarChunk(sl, lc.getPos());
            com.angel.erosionflow.atmos.ConexionHumos.invalidar(sl);
        }
    }

    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (event.getChunk() instanceof LevelChunk lc) {
            ChunkTracker.remove(sl.dimension(), lc.getPos());
            var atm = AtmosphereStorage.existing(sl);
            if (atm != null) atm.marcarTick(lc.getPos(), sl.getGameTime());
            com.angel.erosionflow.atmos.RegistroEmisores.limpiarChunk(sl, lc.getPos());
            com.angel.erosionflow.atmos.ConexionHumos.limpiarChunk(sl, lc.getPos());
        }
    }

    @SubscribeEvent
    public static void onNeighborNotify(net.minecraftforge.event.level.BlockEvent.NeighborNotifyEvent event) {
        if (event.getLevel() instanceof ServerLevel sl) {
            com.angel.erosionflow.atmos.RegistroEmisores.actualizar(sl, event.getPos());
            com.angel.erosionflow.atmos.ConexionHumos.invalidar(sl);
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(net.minecraftforge.event.level.BlockEvent.BreakEvent event) {
        // Modelo spend de AdPother: romper un bloque de gas GASTA la polución
        // del chunk (si no, el mantenimiento/regeneración lo haría volver).
        var state = event.getState();
        com.angel.erosionflow.atmos.AtmosGas gas = null;
        int amount = 0;
        if (state.getBlock() instanceof com.angel.erosionflow.blocks.SmogLayerBlock layer) {
            gas = layer.gas();
            amount = state.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS) * 100;
        } else if (state.getBlock() instanceof com.angel.erosionflow.blocks.GasConcentrationBlock conc) {
            gas = conc.gas();
            amount = state.getValue(com.angel.erosionflow.blocks.GasConcentrationBlock.LEVEL) * 400;
        }
        if (event.getLevel() instanceof ServerLevel slBreak) {
            com.angel.erosionflow.atmos.RegistroEmisores.retirar(slBreak, event.getPos());
            com.angel.erosionflow.atmos.ConexionHumos.invalidar(slBreak);
        }
        if (gas == null || !(event.getLevel() instanceof ServerLevel sl)) return;
        var storage = AtmosphereStorage.existing(sl);
        if (storage != null) {
            var pos = new net.minecraft.world.level.ChunkPos(event.getPos());
            storage.shift(pos, gas, -amount);
        }
    }

    @SubscribeEvent
    public static void onLeftClickBlock(
            net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock event) {
        // El charco es líquido: ni en creativo se arranca (el creativo no
        // pasa por BreakEvent; este sí se dispara antes del destroyAndAck).
        // Se reenvía el bloque para que el cliente no se quede con aire fantasma.
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        net.minecraft.core.BlockPos pos = event.getPos();
        if (!sl.getBlockState(pos).is(com.angel.erosionflow.blocks.EFBlocks.ACID_PUDDLE.get())) return;
        event.setCanceled(true);
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp) {
            sp.connection.send(new net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket(
                    pos, sl.getBlockState(pos)));
        }
    }

    @SubscribeEvent
    public static void onFillBucket(
            net.minecraftforge.event.entity.player.FillBucketEvent event) {
        // La cubeta vacía vainilla solo apunta a fuentes (raycast
        // SOURCE_ONLY): el film ni lo ve. Este evento se dispara antes,
        // así la cubeta del mod recoge ácido de CUALQUIER nivel con su
        // propio raycast ANY. Solo servidor (el cliente predice el fallo
        // vainilla y el servidor lo corrige con el bloque + inventario).
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
        if (!event.getEmptyBucket().is(net.minecraft.world.item.Items.BUCKET)) return;
        net.minecraft.world.phys.Vec3 eye = sp.getEyePosition(1.0F);
        net.minecraft.world.phys.Vec3 look = sp.getViewVector(1.0F);
        double reach = sp.getBlockReach();
        net.minecraft.world.phys.Vec3 end =
                eye.add(look.x * reach, look.y * reach, look.z * reach);
        net.minecraft.world.phys.BlockHitResult hit = sl.clip(
                new net.minecraft.world.level.ClipContext(eye, end,
                        net.minecraft.world.level.ClipContext.Block.OUTLINE,
                        net.minecraft.world.level.ClipContext.Fluid.ANY, sp));
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return;
        net.minecraft.core.BlockPos target = hit.getBlockPos();
        var type = sl.getFluidState(target).getType();
        if (type != com.angel.erosionflow.registry.EFFluids.ACID_WATER.get()
                && type != com.angel.erosionflow.registry.EFFluids.ACID_WATER_FLOWING.get()) return;
        if (!sl.mayInteract(sp, target)) return;
        sl.setBlock(target, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 11);
        event.setFilledBucket(new net.minecraft.world.item.ItemStack(
                com.angel.erosionflow.registry.EFItems.ACID_WATER_BUCKET.get()));
        event.setResult(net.minecraftforge.eventbus.api.Event.Result.ALLOW);
        sl.playSound(null, target, net.minecraft.sounds.SoundEvents.BUCKET_FILL,
                net.minecraft.sounds.SoundSource.NEUTRAL, 1.0F, 1.0F);
    }

    @SubscribeEvent
    public static void onPlayerLogout(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        Net.limpiarJugador(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onPlayerLogin(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp) {
            Net.sendEfectos(sp);
            com.angel.erosionflow.edad.ErasJugador.sincronizar(sp);
        }
    }

    @SubscribeEvent
    public static void onRegisterCommands(net.minecraftforge.event.RegisterCommandsEvent event) {
        // 7 gases: co2 ch4 n2o so2 hfc sf6 vapor (orden del enum, índice = gas).
        // H6-F1: 9 gases (CO y polvo al final, índices estables 7 y 8).
        String[] names = {"co2", "ch4", "n2o", "so2", "hfc", "sf6", "vapor", "co", "polvo"};
        var executor = com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 10000);
        com.mojang.brigadier.builder.ArgumentBuilder<net.minecraft.commands.CommandSourceStack, ?> node =
                Commands.argument(names[6], executor).executes(ctx -> {
                    var level = ctx.getSource().getLevel();
                    var pos = new net.minecraft.world.level.ChunkPos(
                            net.minecraft.core.BlockPos.containing(ctx.getSource().getPosition()));
                    AtmosphereStorage storage = AtmosphereStorage.get(level);
                    for (com.angel.erosionflow.atmos.AtmosGas gas : com.angel.erosionflow.atmos.AtmosGas.values()) {
                        storage.set(pos, gas, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, names[gas.index]));
                    }
                    return showAir(ctx.getSource());
                });
        for (int i = names.length - 2; i >= 0; i--) {
            node = Commands.argument(names[i], executor).then(node);
        }
        var set = Commands.literal("set").requires(src -> src.hasPermission(2)).then(node);
        var root = Commands.literal("erosionflow")
                .then(Commands.literal("air")
                        .requires(src -> src.hasPermission(0))
                        .executes(ctx -> showAir(ctx.getSource()))
                        .then(set))
                .then(Commands.literal("recipes")
                        .requires(src -> src.hasPermission(0))
                        .executes(ctx -> showRecipes(ctx.getSource())))
                .then(Commands.literal("materiales")
                        .requires(src -> src.hasPermission(0))
                        .executes(ctx -> showMateriales(ctx.getSource()))
                        .then(Commands.argument("material",
                                        com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                                .executes(ctx -> showMaterial(ctx.getSource(),
                                        com.mojang.brigadier.arguments.StringArgumentType.getString(
                                                ctx, "material")))))
                .then(Commands.literal("aleaciones")
                        .requires(src -> src.hasPermission(0))
                        .executes(ctx -> showAleaciones(ctx.getSource())))
                .then(Commands.literal("aleacion")
                        .requires(src -> src.hasPermission(0))
                        .then(Commands.argument("mezcla",
                                        com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                                .executes(ctx -> showAleacion(ctx.getSource(),
                                        com.mojang.brigadier.arguments.StringArgumentType.getString(
                                                ctx, "mezcla")))));
        com.angel.erosionflow.temperatura.ComandosTermicos.agregar(root);
        com.angel.erosionflow.edad.ComandosEra.agregar(root);
        com.angel.erosionflow.canales.ComandosCanales.agregar(root);
        com.angel.erosionflow.bessemer.ComandosBessemer.agregar(root);
        com.angel.erosionflow.atmos.ComandosContaminacion.agregar(root);
        com.angel.erosionflow.cobre.ComandosGeologia.agregar(root);
        event.getDispatcher().register(root);
    }

    /** Lista las aleaciones definidas (H1-F3). */
    private static int showAleaciones(net.minecraft.commands.CommandSourceStack src) {
        enviarLineas(src, com.angel.erosionflow.materiales.FormatoAleacion.listarTodas());
        return Command.SINGLE_SUCCESS;
    }

    /** Evalúa una mezcla en el juego: {@code /erosionflow aleacion cobre:9 estaño:1}. */
    private static int showAleacion(net.minecraft.commands.CommandSourceStack src, String texto) {
        try {
            var mezcla = com.angel.erosionflow.materiales.Aleaciones.parsear(texto);
            var resultado = com.angel.erosionflow.materiales.Aleaciones.evaluar(mezcla);
            enviarLineas(src, com.angel.erosionflow.materiales.FormatoAleacion.describir(resultado));
            return resultado.valida() ? Command.SINGLE_SUCCESS : 0;
        } catch (IllegalArgumentException e) {
            enviarLineas(src, "Mezcla rechazada (SINTAXIS): " + e.getMessage());
            return 0;
        }
    }

    /** Lista la tabla activa de materiales (H1-F1). */
    private static int showMateriales(net.minecraft.commands.CommandSourceStack src) {
        enviarLineas(src, com.angel.erosionflow.materiales.FormatoMaterial.listar(
                com.angel.erosionflow.materiales.Materiales.tablaActiva()));
        return Command.SINGLE_SUCCESS;
    }

    /** Consulta un material por id o alias; uno desconocido responde con un mensaje claro. */
    private static int showMaterial(net.minecraft.commands.CommandSourceStack src, String consulta) {
        var opt = com.angel.erosionflow.materiales.Materiales.porId(consulta);
        if (opt.isPresent()) {
            enviarLineas(src, com.angel.erosionflow.materiales.FormatoMaterial.describir(opt.get()));
            return Command.SINGLE_SUCCESS;
        }
        enviarLineas(src, com.angel.erosionflow.materiales.FormatoMaterial.describirDesconocido(
                consulta, com.angel.erosionflow.materiales.Materiales.tablaActiva()));
        return 0;
    }

    /** Envía un texto multilínea como líneas de chat independientes. */
    private static void enviarLineas(net.minecraft.commands.CommandSourceStack src, String texto) {
        for (String linea : texto.split("\n")) {
            src.sendSuccess(() -> Component.literal(linea), false);
        }
    }

    /** Lista las recetas scaffold cargadas (diagnóstico: si sale 0, el datapack no cargó). */
    private static int showRecipes(net.minecraft.commands.CommandSourceStack src) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = src.getPlayerOrException();
        var level = player.serverLevel();
        var recipes = level.getRecipeManager().getAllRecipesFor(
                com.angel.erosionflow.recipe.EFRecipes.SCAFFOLD_TYPE.get());
        String ids = recipes.stream().map(r -> r.getId().toString())
                .collect(java.util.stream.Collectors.joining(", "));
        String msg = "Recetas scaffold (" + recipes.size() + "): " + (ids.isEmpty() ? "(ninguna)" : ids);
        src.sendSuccess(() -> Component.literal(msg), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int showAir(net.minecraft.commands.CommandSourceStack src) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var level = src.getLevel();
        var pos = new net.minecraft.world.level.ChunkPos(
                net.minecraft.core.BlockPos.containing(src.getPosition()));
        int[] v = AtmosphereStorage.peek(level, pos);
        int tier = AtmosphereSim.chunkTier(v);
        StringBuilder sb = new StringBuilder("Aire chunk [" + pos.x + "," + pos.z + "]:");
        String[] names = {"CO2", "CH4", "N2O", "SO2", "HFC", "SF6", "vapor", "CO", "polvo"};
        for (int i = 0; i < names.length && i < v.length; i++) sb.append(' ').append(names[i]).append('=').append(v[i]);
        sb.append(" (tier ").append(tier).append(", domina ").append(AtmosphereSim.dominant(v)).append(')');
        src.sendSuccess(() -> Component.literal(sb.toString()), false);
        return Command.SINGLE_SUCCESS;
    }
}
