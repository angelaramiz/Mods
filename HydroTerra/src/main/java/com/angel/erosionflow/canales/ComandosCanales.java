package com.angel.erosionflow.canales;

import com.angel.erosionflow.items.CucharonColada;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Subcomandos de canales de colada (H3-F11) para {@code /erosionflow}:
 * {@code cucharon llenar [material]} y {@code canales}. Permiso de operador
 * para llenar; mensajes con componentes traducibles.
 */
public final class ComandosCanales {
    private ComandosCanales() {}

    public static void agregar(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("cucharon")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("llenar")
                        .executes(ctx -> llenar(ctx.getSource(), "copper"))
                        .then(Commands.argument("material",
                                        com.mojang.brigadier.arguments.StringArgumentType.word())
                                .executes(ctx -> llenar(ctx.getSource(),
                                        com.mojang.brigadier.arguments.StringArgumentType.getString(
                                                ctx, "material")))))
                .then(Commands.literal("vaciar")
                        .executes(ctx -> vaciar(ctx.getSource()))));
        root.then(Commands.literal("canales")
                .requires(src -> src.hasPermission(0))
                .executes(ctx -> estado(ctx.getSource()))
                .then(Commands.literal("verter")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                .then(Commands.argument("material", com.mojang.brigadier.arguments.StringArgumentType.word())
                                        .then(Commands.argument("mb", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(1, 4000))
                                                .executes(ctx -> verter(ctx.getSource(),
                                                        net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos"),
                                                        com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "material"),
                                                        com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "mb"))))))));
    }

    private static int llenar(CommandSourceStack src, String material) {
        ServerPlayer player;
        try {
            player = src.getPlayerOrException();
        } catch (Exception sinJugador) {
            src.sendFailure(Component.translatable("comando.erosionflow.jugador_requerido"));
            return 0;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof CucharonColada)) {
            src.sendFailure(Component.translatable("comando.erosionflow.cucharon_requerido"));
            return 0;
        }
        double fusion = CanalColadaLogica.fusionC(material);
        if (!Double.isFinite(fusion)) {
            src.sendFailure(Component.translatable("comando.erosionflow.cucharon_material_desconocido", material));
            return 0;
        }
        double temp = Math.min(CanalColadaLogica.limiteTemperatura(), fusion + 150.0);
        CucharonColada.setContenido(stack, material, CucharonColada.CAPACIDAD_MB, temp, "");
        src.sendSuccess(() -> Component.translatable("comando.erosionflow.cucharon_llenado",
                Component.translatable("fluid.erosionflow.molten_" + material),
                Math.round(CucharonColada.CAPACIDAD_MB),
                com.angel.erosionflow.temperatura.ModeloTemperatura.formatearCelsius(temp)), false);
        return 1;
    }

    private static int vaciar(CommandSourceStack src) {
        try {
            ServerPlayer player = src.getPlayerOrException();
            ItemStack stack = player.getMainHandItem();
            if (stack.getItem() instanceof CucharonColada) CucharonColada.vaciar(stack);
            src.sendSuccess(() -> Component.translatable("comando.erosionflow.cucharon_vaciado"), false);
            return 1;
        } catch (Exception sinJugador) {
            src.sendFailure(Component.translatable("comando.erosionflow.jugador_requerido"));
            return 0;
        }
    }

    private static int verter(CommandSourceStack src, net.minecraft.core.BlockPos pos, String material, double mb) {
        if (!(src.getLevel().getBlockEntity(pos) instanceof
                com.angel.erosionflow.multiblock.CanalColadaBlockEntity be)) {
            src.sendFailure(Component.translatable("comando.erosionflow.canal_no_encontrado"));
            return 0;
        }
        double fusion = CanalColadaLogica.fusionC(material);
        if (!Double.isFinite(fusion)) {
            src.sendFailure(Component.translatable("comando.erosionflow.cucharon_material_desconocido", material));
            return 0;
        }
        double temp = Math.min(CanalColadaLogica.limiteTemperatura(), fusion + 150.0);
        double aceptado = be.recibirFundido(material, mb, temp, "", src.getLevel().getGameTime());
        if (aceptado <= 0) {
            src.sendFailure(Component.translatable("mensaje.erosionflow.canal_lleno"));
            return 0;
        }
        final double ok = aceptado;
        src.sendSuccess(() -> Component.translatable("comando.erosionflow.canal_vertido",
                pos.getX(), pos.getY(), pos.getZ(),
                Component.translatable("fluid.erosionflow.molten_" + material),
                Math.round(ok),
                com.angel.erosionflow.temperatura.ModeloTemperatura.formatearCelsius(temp)), false);
        return 1;
    }

    private static int estado(CommandSourceStack src) {
        int activos = CanalColadaRed.totalActivos();
        src.sendSuccess(() -> Component.translatable("comando.erosionflow.canales_estado",
                activos,
                Math.round(CanalColadaLogica.capacidad()),
                Math.round(CanalColadaLogica.caudal()),
                CanalColadaLogica.intervaloTicks(),
                com.angel.erosionflow.temperatura.ModeloTemperatura.formatearCelsius(
                        CanalColadaLogica.limiteTemperatura())), false);
        return 1;
    }
}
