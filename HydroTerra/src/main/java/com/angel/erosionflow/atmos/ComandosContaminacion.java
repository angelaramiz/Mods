package com.angel.erosionflow.atmos;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** Subcomandos de contaminación de {@code /erosionflow} (H6-F1). */
public final class ComandosContaminacion {
    private ComandosContaminacion() {}

    public static void agregar(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("contaminacion")
                .requires(src -> src.hasPermission(0))
                .executes(ctx -> mostrar(ctx.getSource())));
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
        return 1;
    }
}
