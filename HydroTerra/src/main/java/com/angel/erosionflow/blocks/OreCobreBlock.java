package com.angel.erosionflow.blocks;

import com.angel.erosionflow.cobre.Grado;
import com.angel.erosionflow.cobre.MineralesCobre;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;

import java.util.ArrayList;
import java.util.List;

/**
 * Mena de cobre con grado visible (H18-F4): {@code erosionflow:malachite_ore}
 * (malaquita en caliza) y {@code erosionflow:native_copper_ore} (cobre nativo
 * en basalto). El grado es estado del bloque; al minarlo suelta una pieza
 * del mismo grado (72/144/216 mB equivalentes). Bloque normal sin tick ni
 * datos por bloque.
 */
public class OreCobreBlock extends Block {
    public static final EnumProperty<Grado> GRADO = EnumProperty.create("grado", Grado.class);
    private final MineralesCobre.Tipo tipo;

    public OreCobreBlock(Properties props, MineralesCobre.Tipo tipo) {
        super(props);
        this.tipo = tipo;
        registerDefaultState(stateDefinition.any().setValue(GRADO, Grado.NORMAL));
    }

    public MineralesCobre.Tipo tipo() {
        return tipo;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(GRADO);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        Grado grado = state.hasProperty(GRADO) ? state.getValue(GRADO) : Grado.NORMAL;
        ResourceLocation key = new ResourceLocation(com.angel.erosionflow.cobre.GeneracionVetas.botin(tipo, grado));
        Item item = BuiltInRegistries.ITEM.get(key);
        List<ItemStack> out = new ArrayList<>();
        if (item != null && item != Items.AIR) out.add(new ItemStack(item, 1));
        return out;
    }
}
