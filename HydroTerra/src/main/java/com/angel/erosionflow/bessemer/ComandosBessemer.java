package com.angel.erosionflow.bessemer;

import com.angel.erosionflow.registry.EFFluids;
import com.angel.erosionflow.temperatura.Termica;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

/**
 * Subcomandos de operador de H12-F2: {@code /erosionflow arrabio llenar
 * <pos> <mb>} llena la capability de fluidos de la boca del Bessemer con
 * arrabio caliente, y {@code /erosionflow vapor llenar <pos> <mb>} llena un
 * tanque/puerto con vapor para probar el soplador. Herramientas de prueba y
 * demostración; no son recetas de supervivencia.
 */
public final class ComandosBessemer {
    private ComandosBessemer() {}

    public static void agregar(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("arrabio")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("llenar")
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .then(Commands.argument("mb",
                                                com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(1.0, 4000.0))
                                        .executes(ctx -> llenarArrabio(ctx.getSource(),
                                                BlockPosArgument.getLoadedBlockPos(ctx, "pos"),
                                                com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "mb")))))));
        root.then(Commands.literal("vapor")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("llenar")
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .then(Commands.argument("mb",
                                                com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 200000))
                                        .executes(ctx -> llenarVapor(ctx.getSource(),
                                                BlockPosArgument.getLoadedBlockPos(ctx, "pos"),
                                                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "mb")))))));
    }

    private static int llenarArrabio(CommandSourceStack src, BlockPos pos, double mb) {
        ServerLevel sl = src.getLevel();
        if (!sl.isLoaded(pos)) {
            src.sendFailure(Component.translatable("comando.erosionflow.pos_no_cargada"));
            return 0;
        }
        var be = sl.getBlockEntity(pos);
        if (be == null) {
            src.sendFailure(Component.translatable("comando.erosionflow.sin_block_entity"));
            return 0;
        }
        IFluidHandler handler = be.getCapability(ForgeCapabilities.FLUID_HANDLER, null).resolve().orElse(null);
        if (handler == null) {
            src.sendFailure(Component.translatable("comando.erosionflow.sin_capability_fluidos"));
            return 0;
        }
        FluidStack stack = new FluidStack(EFFluids.PIG_IRON.get(), (int) Math.round(mb));
        Termica.escribirTemperaturaFluido(stack, Arrabio.TEMP_ENTREGA_C, sl.getGameTime());
        int llenado = handler.fill(stack, IFluidHandler.FluidAction.EXECUTE);
        if (llenado <= 0) {
            src.sendFailure(Component.translatable("comando.erosionflow.arrabio_no_aceptado"));
            return 0;
        }
        final int ok = llenado;
        src.sendSuccess(() -> Component.translatable("comando.erosionflow.arrabio_llenado",
                pos.getX(), pos.getY(), pos.getZ(), ok), false);
        return 1;
    }

    private static int llenarVapor(CommandSourceStack src, BlockPos pos, int mb) {
        ServerLevel sl = src.getLevel();
        if (!sl.isLoaded(pos)) {
            src.sendFailure(Component.translatable("comando.erosionflow.pos_no_cargada"));
            return 0;
        }
        var be = sl.getBlockEntity(pos);
        if (be == null) {
            src.sendFailure(Component.translatable("comando.erosionflow.sin_block_entity"));
            return 0;
        }
        IFluidHandler handler = be.getCapability(ForgeCapabilities.FLUID_HANDLER, null).resolve().orElse(null);
        if (handler == null) {
            src.sendFailure(Component.translatable("comando.erosionflow.sin_capability_fluidos"));
            return 0;
        }
        int llenado = handler.fill(new FluidStack(EFFluids.STEAM.get(), mb), IFluidHandler.FluidAction.EXECUTE);
        if (llenado <= 0) {
            src.sendFailure(Component.translatable("comando.erosionflow.vapor_no_aceptado"));
            return 0;
        }
        final int ok = llenado;
        src.sendSuccess(() -> Component.translatable("comando.erosionflow.vapor_llenado",
                pos.getX(), pos.getY(), pos.getZ(), ok), false);
        return 1;
    }
}
