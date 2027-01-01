package com.angel.erosionflow.edad;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Subcomandos de era de {@code /erosionflow era} (H18-F1). */
public final class ComandosEra {
    private ComandosEra() {}

    public static void agregar(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("era")
                .requires(src -> src.hasPermission(0))
                .executes(ctx -> mostrar(ctx.getSource()))
                .then(Commands.literal("fijar")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("era",
                                        com.mojang.brigadier.arguments.StringArgumentType.word())
                                .suggests((ctx, sb) -> {
                                    for (Era e : Era.values()) sb.suggest(e.id());
                                    return sb.buildFuture();
                                })
                                .executes(ctx -> fijar(ctx.getSource(),
                                        com.mojang.brigadier.arguments.StringArgumentType.getString(
                                                ctx, "era"))))));
    }

    private static int mostrar(CommandSourceStack src) {
        ServerPlayer player;
        try {
            player = src.getPlayerOrException();
        } catch (Exception sinJugador) {
            src.sendSuccess(() -> Component.translatable("comando.erosionflow.era_consola"), false);
            return 0;
        }
        Era era = ErasJugador.eraDe(player);
        src.sendSuccess(() -> Component.translatable("comando.erosionflow.era",
                Component.translatable(era.translationKey())), false);
        return 1;
    }

    private static int fijar(CommandSourceStack src, String id) {
        ServerPlayer player;
        try {
            player = src.getPlayerOrException();
        } catch (Exception sinJugador) {
            src.sendSuccess(() -> Component.translatable("comando.erosionflow.era_consola"), false);
            return 0;
        }
        Era era = Era.porId(id);
        ErasJugador.fijar(player, era);
        src.sendSuccess(() -> Component.translatable("comando.erosionflow.era_fijada",
                Component.translatable(era.translationKey())), false);
        return 1;
    }
}
