package com.angel.erosionflow.atmos;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

import java.util.Locale;

/** Subcomandos de contaminación de {@code /erosionflow} (H6-F1). */
public final class ComandosContaminacion {
    private ComandosContaminacion() {}

    public static void agregar(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("contaminacion")
                .requires(src -> src.hasPermission(0))
                .executes(ctx -> mostrar(ctx.getSource()))
                .then(Commands.literal("limpiar")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> limpiar(ctx.getSource()))));
        // H6-F2: consulta y fijado del viento por dimensión.
        root.then(Commands.literal("viento")
                .requires(src -> src.hasPermission(0))
                .executes(ctx -> mostrarViento(ctx.getSource()))
                .then(Commands.literal("fijar")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("grados", DoubleArgumentType.doubleArg(-360.0, 720.0))
                                .then(Commands.argument("fuerza", DoubleArgumentType.doubleArg(0.0, 1.0))
                                        .executes(ctx -> fijarViento(ctx.getSource(),
                                                DoubleArgumentType.getDouble(ctx, "grados"),
                                                DoubleArgumentType.getDouble(ctx, "fuerza"))))))
                .then(Commands.literal("quitar")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> quitarViento(ctx.getSource()))));
    }

    private static int limpiar(CommandSourceStack src) {
        AtmosphereStorage st = AtmosphereStorage.existing(src.getLevel());
        if (st != null) st.clearAll();
        src.sendSuccess(() -> Component.translatable("comando.erosionflow.contaminacion_limpiada"), false);
        return 1;
    }

    public static int mostrarViento(CommandSourceStack src) {
        ServerLevel sl = src.getLevel();
        Viento.Datos v = Viento.de(sl);
        String grados = String.format(Locale.ROOT, "%.0f", v.grados());
        String fuerza = String.format(Locale.ROOT, "%.2f", v.fuerza());
        Component estado = Component.translatable(v.fijo()
                ? "comando.erosionflow.viento_fijado" : "comando.erosionflow.viento_auto");
        src.sendSuccess(() -> Component.translatable("comando.erosionflow.viento_info",
                grados, Viento.cardinal(v.grados()), fuerza, estado), false);
        return 1;
    }

    private static int fijarViento(CommandSourceStack src, double grados, double fuerza) {
        AtmosphereStorage.get(src.getLevel()).fijarViento((float) Math.toRadians(grados), (float) fuerza);
        src.sendSuccess(() -> Component.translatable("comando.erosionflow.viento_fijar",
                String.format(Locale.ROOT, "%.0f", grados),
                Viento.cardinal(grados),
                String.format(Locale.ROOT, "%.2f", Math.max(0, Math.min(1, fuerza)))), false);
        return 1;
    }

    private static int quitarViento(CommandSourceStack src) {
        AtmosphereStorage.get(src.getLevel()).quitarViento();
        src.sendSuccess(() -> Component.translatable("comando.erosionflow.viento_quitar"), false);
        return 1;
    }

    public static int mostrar(CommandSourceStack src) {
        ServerLevel sl = src.getLevel();
        ChunkPos posEncontrada;
        try {
            posEncontrada = new ChunkPos(src.getPlayerOrException().blockPosition());
        } catch (Exception e) {
            posEncontrada = new ChunkPos(0, 0);
        }
        final ChunkPos pos = posEncontrada;
        int[] v = AtmosphereStorage.peek(sl, pos);
        Emisiones.Tasa tasa = Emisiones.Tasa.deArreglo(v);
        int nivel = AtmosphereSim.chunkTier(v);
        src.sendSuccess(() -> Component.translatable("comando.erosionflow.contaminacion",
                pos.x, pos.z,
                v[AtmosGas.CO2.index], v[AtmosGas.CH4.index], v[AtmosGas.N2O.index],
                v[AtmosGas.SO2.index], v[AtmosGas.HFC.index], v[AtmosGas.SF6.index],
                v[AtmosGas.STEAM.index], v[AtmosGas.CO.index], v[AtmosGas.DUST.index],
                nivel, AtmosphereSim.dominant(v).name()), false);
        src.sendSuccess(() -> Component.translatable("comando.erosionflow.contaminacion_emisores",
                RegistroEmisores.emisoresEnChunk(sl, pos), RegistroEmisores.totalActivos(sl),
                Emisiones.describir(RegistroEmisores.tasaDeChunk(sl, pos))), false);
        Viento.Datos viento = Viento.de(sl);
        String grados = String.format(Locale.ROOT, "%.0f", viento.grados());
        String fuerza = String.format(Locale.ROOT, "%.2f", viento.fuerza());
        Component estado = Component.translatable(viento.fijo()
                ? "comando.erosionflow.viento_fijado" : "comando.erosionflow.viento_auto");
        src.sendSuccess(() -> Component.translatable("comando.erosionflow.viento_info",
                grados, Viento.cardinal(viento.grados()), fuerza, estado), false);
        return 1;
    }
}
