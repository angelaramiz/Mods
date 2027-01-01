package com.angel.erosionflow.items;

import com.angel.erosionflow.blocks.OreCobreBlock;
import com.angel.erosionflow.cobre.Rocas;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Cuaderno de rocas (H18-F4): al usarlo sobre un bloque informa de qué
 * minerales puede contener esa roca, leyendo la misma definición {@link Rocas}
 * que usa la generación de vetas. Si no reconoce el bloque, lo dice.
 */
public class CuadernoRocasItem extends Item {
    public CuadernoRocasItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (ctx.getLevel().isClientSide) return InteractionResult.SUCCESS;
        BlockState state = ctx.getLevel().getBlockState(ctx.getClickedPos());
        String id = com.angel.erosionflow.temperatura.TemperaturaMundo.idBloque(state);
        var def = Rocas.definicion(id);
        if (def.isEmpty()) {
            ctx.getPlayer().displayClientMessage(Component.translatable(
                    "mensaje.erosionflow.cuaderno_desconocida", state.getBlock().getName()), false);
            return InteractionResult.CONSUME;
        }
        Rocas.RocaDef roca = def.get();
        Component nombre = Component.translatable(roca.nombreKey());
        if (roca.esteril()) {
            ctx.getPlayer().displayClientMessage(Component.translatable(
                    "mensaje.erosionflow.cuaderno_esteril", nombre), false);
            return InteractionResult.CONSUME;
        }
        Component lista = Component.empty();
        for (int i = 0; i < roca.minerales().size(); i++) {
            if (i > 0) lista = lista.copy().append(Component.literal(", "));
            lista = lista.copy().append(Component.translatable(roca.minerales().get(i).nombreKey()));
        }
        Component mensaje = Component.translatable("mensaje.erosionflow.cuaderno_roca", nombre, lista)
                .withStyle(ChatFormatting.GRAY);
        if (state.hasProperty(OreCobreBlock.GRADO)) {
            mensaje = Component.translatable("mensaje.erosionflow.cuaderno_mena", nombre,
                    Component.translatable(state.getValue(OreCobreBlock.GRADO).translationKey()), lista);
        }
        ctx.getPlayer().displayClientMessage(mensaje, false);
        return InteractionResult.CONSUME;
    }
}
