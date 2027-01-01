package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.config.EFConfig;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Subcomandos térmicos de {@code /erosionflow} (H3-F1). */
public final class ComandosTermicos {

    private ComandosTermicos() {}

    public static void agregar(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(construir("temperatura"));
        root.then(construir("temp"));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> construir(String nombre) {
        return Commands.literal(nombre)
                .requires(src -> src.hasPermission(0))
                .executes(ctx -> consultarAmbos(ctx.getSource()))
                .then(Commands.literal("mano").executes(ctx -> consultarMano(ctx.getSource())))
                .then(Commands.literal("bloque").executes(ctx -> consultarBloque(ctx.getSource())))
                .then(Commands.literal("set")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("grados", DoubleArgumentType.doubleArg(-273.0, 5000.0))
                                .executes(ctx -> fijarSimple(ctx,
                                        DoubleArgumentType.getDouble(ctx, "grados"))))
                        .then(Commands.literal("item")
                                .then(Commands.argument("grados", DoubleArgumentType.doubleArg(-273.0, 5000.0))
                                        .executes(ctx -> fijarItem(ctx,
                                                DoubleArgumentType.getDouble(ctx, "grados")))))
                        .then(Commands.literal("bloque")
                                .then(Commands.argument("grados", DoubleArgumentType.doubleArg(-273.0, 5000.0))
                                        .executes(ctx -> fijarBloqueMirado(ctx,
                                                DoubleArgumentType.getDouble(ctx, "grados"))))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .then(Commands.argument("grados", DoubleArgumentType.doubleArg(-273.0, 5000.0))
                                                .executes(ComandosTermicos::fijarBloquePos)))));
    }

    private static long ahora(CommandSourceStack src) {
        return src.getLevel().getGameTime();
    }

    private static double velocidad() {
        return EFConfig.velocidadTermica();
    }

    private static String estadoTexto(double t, String objetoId) {
        var material = ModeloTemperatura.materialDeObjeto(objetoId, com.angel.erosionflow.materiales.Materiales.tablaActiva());
        EstadoTermico e = ModeloTemperatura.estado(t, material);
        return Component.translatable(e.translationKey()).getString();
    }

    private static String lineaItem(ItemStack stack, long ahora) {
        double t = Termica.leerTemperaturaItem(stack, ahora, velocidad());
        String id = Termica.idItem(stack);
        return "Ítem en mano (" + stack.getHoverName().getString() + "): "
                + ModeloTemperatura.formatearCelsius(t) + " °C · " + estadoTexto(t, id);
    }

    private static String lineaBloque(ServerLevel sl, BlockPos pos, long ahora) {
        double t = TemperaturaMundo.getTemperatura(sl, pos, ahora);
        String id = TemperaturaMundo.idBloque(sl.getBlockState(pos));
        return "Bloque " + pos.getX() + " " + pos.getY() + " " + pos.getZ()
                + " (" + sl.getBlockState(pos).getBlock().getName().getString() + "): "
                + ModeloTemperatura.formatearCelsius(t) + " °C · " + estadoTexto(t, id);
    }

    private static BlockPos bloqueMirado(ServerPlayer player) {
        BlockHitResult hit = (BlockHitResult) player.pick(6.0, 0.0F, false);
        if (hit == null || hit.getType() != HitResult.Type.BLOCK) return null;
        return hit.getBlockPos();
    }

    private static int consultarAmbos(CommandSourceStack src) {
        try {
            ServerPlayer player = src.getPlayerOrException();
            ServerLevel sl = player.serverLevel();
            long ahora = ahora(src);
            envia(src, lineaItem(player.getMainHandItem(), ahora));
            BlockPos pos = bloqueMirado(player);
            if (pos != null) envia(src, lineaBloque(sl, pos, ahora));
            return 1;
        } catch (CommandSyntaxException e) {
            envia(src, "Este subcomando requiere un jugador; usa /erosionflow temperatura set bloque <x> <y> <z> <C>");
            return 0;
        }
    }

    private static int consultarMano(CommandSourceStack src) {
        try {
            ServerPlayer player = src.getPlayerOrException();
            envia(src, lineaItem(player.getMainHandItem(), ahora(src)));
            return 1;
        } catch (CommandSyntaxException e) {
            envia(src, "Requiere un jugador");
            return 0;
        }
    }

    private static int consultarBloque(CommandSourceStack src) {
        try {
            ServerPlayer player = src.getPlayerOrException();
            BlockPos pos = bloqueMirado(player);
            if (pos == null) {
                envia(src, "No estás mirando ningún bloque");
                return 0;
            }
            envia(src, lineaBloque(player.serverLevel(), pos, ahora(src)));
            return 1;
        } catch (CommandSyntaxException e) {
            envia(src, "Requiere un jugador");
            return 0;
        }
    }

    private static int fijarItem(CommandContext<CommandSourceStack> ctx, double grados) {
        try {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            ItemStack stack = player.getMainHandItem();
            if (stack.isEmpty()) {
                envia(ctx.getSource(), "No tienes ningún ítem en la mano principal");
                return 0;
            }
            Termica.escribirTemperaturaItem(stack, grados, ahora(ctx.getSource()));
            envia(ctx.getSource(), "Temperatura fijada: " + ModeloTemperatura.formatearCelsius(
                    Math.max(ModeloTemperatura.AMBIENTE_C, grados)) + " °C en "
                    + stack.getHoverName().getString());
            return 1;
        } catch (CommandSyntaxException e) {
            envia(ctx.getSource(), "Requiere un jugador");
            return 0;
        }
    }

    private static int fijarBloqueMirado(CommandContext<CommandSourceStack> ctx, double grados) {
        try {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            BlockPos pos = bloqueMirado(player);
            if (pos == null) {
                envia(ctx.getSource(), "No estás mirando ningún bloque");
                return 0;
            }
            ServerLevel sl = player.serverLevel();
            double t = TemperaturaMundo.setTemperatura(sl, pos, grados, ahora(ctx.getSource()));
            envia(ctx.getSource(), "Temperatura fijada en bloque " + pos.getX() + " " + pos.getY()
                    + " " + pos.getZ() + ": " + ModeloTemperatura.formatearCelsius(t) + " °C");
            return 1;
        } catch (CommandSyntaxException e) {
            envia(ctx.getSource(), "Requiere un jugador");
            return 0;
        }
    }

    private static int fijarBloquePos(CommandContext<CommandSourceStack> ctx) {
        try {
            ServerLevel sl = ctx.getSource().getLevel();
            BlockPos pos = BlockPosArgument.getLoadedBlockPos(ctx, "pos");
            double grados = DoubleArgumentType.getDouble(ctx, "grados");
            double t = TemperaturaMundo.setTemperatura(sl, pos, grados, ahora(ctx.getSource()));
            envia(ctx.getSource(), "Temperatura fijada en bloque " + pos.getX() + " " + pos.getY()
                    + " " + pos.getZ() + ": " + ModeloTemperatura.formatearCelsius(t) + " °C");
            return 1;
        } catch (CommandSyntaxException e) {
            envia(ctx.getSource(), e.getMessage());
            return 0;
        }
    }

    private static int fijarSimple(CommandContext<CommandSourceStack> ctx, double grados) {
        int hecho = 0;
        try {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            if (!player.getMainHandItem().isEmpty()) {
                Termica.escribirTemperaturaItem(player.getMainHandItem(), grados, ahora(ctx.getSource()));
                hecho++;
            }
            BlockPos pos = bloqueMirado(player);
            if (pos != null) {
                TemperaturaMundo.setTemperatura(player.serverLevel(), pos, grados, ahora(ctx.getSource()));
                hecho++;
            }
        } catch (CommandSyntaxException e) {
            envia(ctx.getSource(), "Requiere un jugador");
            return 0;
        }
        envia(ctx.getSource(), "Temperatura fijada a " + ModeloTemperatura.formatearCelsius(
                Math.max(ModeloTemperatura.AMBIENTE_C, grados)) + " °C (" + hecho + " objetivo/s)");
        return hecho > 0 ? 1 : 0;
    }

    private static void envia(CommandSourceStack src, String texto) {
        src.sendSuccess(() -> Component.literal(texto), false);
    }
}
