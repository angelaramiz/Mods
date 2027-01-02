package com.angel.erosionflow.blocks;

import com.angel.erosionflow.cobre.ControladoresMarco;
import com.angel.erosionflow.cobre.MarcoCobreLogica;
import com.angel.erosionflow.items.ItemGotaFundida;
import com.angel.erosionflow.temperatura.BloqueTermicoVigilado;
import com.angel.erosionflow.temperatura.MapaCalor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Marco de cobre (H18-F5): bloque normal sin BlockEntity ni tick, asociado
 * al cobre de H1 (conduce a 401 W/(m·K), dureza 3.0, 576 mB = 4 lingotes).
 * Su temperatura la lleva el motor de H3 en el mapa disperso (solo existe
 * entrada mientras está caliente); al llegar a 1,085 °C se funde según H3-F7
 * soltando una gota de 576 mB de cobre, conservando la cantidad. Al cruzar
 * el límite de temperatura (300 °C por defecto) avisa a los controladores.
 */
public class CopperFrameBlock extends Block implements BloqueTermicoVigilado {
    public CopperFrameBlock(Properties props) {
        super(props);
    }

    @Override
    public void alCambiarTemperatura(ServerLevel sl, BlockPos pos, BlockState state,
                                     double antesC, double ahoraC, long tick) {
        if (MarcoCobreLogica.debeFundirse(ahoraC)) {
            fundir(sl, pos);
            return;
        }
        double limite = MarcoCobreLogica.limiteTemperatura();
        boolean subioCruzando = antesC < limite && ahoraC >= limite;
        boolean bajoCruzando = antesC >= limite && ahoraC < limite;
        if (subioCruzando || bajoCruzando) {
            ControladoresMarco.notificarCambio(sl, pos);
        }
    }

    private void fundir(ServerLevel sl, BlockPos pos) {
        BlockState estado = sl.getBlockState(pos);
        if (!(estado.getBlock() instanceof CopperFrameBlock)) return;
        // H3-F13: misma lógica compartida que el resto de metales (gota de 576 mB).
        com.angel.erosionflow.temperatura.FundicionMetal.soltarGota(
                sl, pos, MarcoCobreLogica.MATERIAL, MarcoCobreLogica.masaMb());
        ControladoresMarco.notificarCambio(sl, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!level.isClientSide && state.getBlock() != newState.getBlock()
                && level instanceof ServerLevel sl) {
            MapaCalor.get(sl).eliminar(pos);
        }
        super.onRemove(state, level, pos, newState, moving);
    }
}
