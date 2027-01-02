package com.angel.erosionflow.blocks;

import com.angel.erosionflow.temperatura.FundicionMetal;
import com.angel.erosionflow.temperatura.FundidosActivos;
import com.angel.erosionflow.temperatura.PepitasFlujo;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import java.util.function.Supplier;

/** Bloque de metal fundido en el mundo (H3-F7): enfría y solidifica. */
public class MoltenMetalBlock extends LiquidBlock {
    private final String materialId;

    public MoltenMetalBlock(String materialId, Supplier<? extends FlowingFluid> fluid) {
        super(fluid, BlockBehaviour.Properties.of().mapColor(MapColor.FIRE).replaceable()
                .noCollission().strength(100.0F).noLootTable().noOcclusion()
                .pushReaction(PushReaction.DESTROY).sound(SoundType.EMPTY)
                .lightLevel(st -> 11));
        this.materialId = materialId;
    }

    public String materialId() {
        return materialId;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
        super.onPlace(state, level, pos, oldState, moving);
        if (level instanceof ServerLevel sl) {
            FundidosActivos.registrar(sl, pos, materialId);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel sl) {
            FundidosActivos.quitar(sl, pos);
            // H3-F13 adenda H3-F15: una celda de flujo no-fuente nunca se pierde.
            // Al solidificar (o si el flujo se corta/retira) suelta pepitas
            // equivalentes a su nivel de llenado (1–8 pepitas de 16 mB).
            if (state.hasProperty(LiquidBlock.LEVEL)) {
                int nivel = state.getValue(LiquidBlock.LEVEL);
                int pepitas = PepitasFlujo.pepitasParaNivel(nivel);
                if (pepitas > 0) {
                    FundicionMetal.soltarPepitas(sl, pos, materialId, pepitas);
                }
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }
}
