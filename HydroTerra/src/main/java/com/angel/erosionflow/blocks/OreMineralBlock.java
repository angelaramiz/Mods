package com.angel.erosionflow.blocks;

import com.angel.erosionflow.cobre.GeneracionVetas;
import com.angel.erosionflow.cobre.Grado;
import com.angel.erosionflow.cobre.Rocas;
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
 * Mena con grado visible (H18-F4 para cobre, generalizada en H1-F6 a todas
 * las menas): el grado es estado del bloque ({@code pobre}, {@code normal},
 * {@code rico}) y al minarlo suelta una pieza del mismo grado. Bloque normal
 * sin tick, sin BlockEntity y sin datos por bloque.
 */
public class OreMineralBlock extends Block {
    public static final EnumProperty<Grado> GRADO = EnumProperty.create("grado", Grado.class);
    private final Rocas.Mineral mineral;

    public OreMineralBlock(Properties props, Rocas.Mineral mineral) {
        super(props);
        this.mineral = mineral;
        registerDefaultState(stateDefinition.any().setValue(GRADO, Grado.NORMAL));
    }

    public Rocas.Mineral mineral() {
        return mineral;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(GRADO);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        Grado grado = state.hasProperty(GRADO) ? state.getValue(GRADO) : Grado.NORMAL;
        ResourceLocation key = new ResourceLocation(GeneracionVetas.botin(mineral, grado));
        Item item = BuiltInRegistries.ITEM.get(key);
        List<ItemStack> out = new ArrayList<>();
        if (item != null && item != Items.AIR) out.add(new ItemStack(item, 1));
        return out;
    }
}
