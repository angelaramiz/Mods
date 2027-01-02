package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.EFBlocks;
import com.angel.erosionflow.materiales.AsociacionMaterial;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.registry.EFFluids;
import com.angel.erosionflow.registry.EFItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Conversiones de H3-F6 al entrar en contacto con lava:
 * mena -> escoria; metal ya elaborado -> fluido fundido solo si la lava
 * alcanza su punto de fusión; polvos -> escoria/consumidos, nunca metal.
 * Solo actúa sobre bloques afectados por cambios de vecindad o ítems
 * relevantes ya rastreados; no recorre el mundo.
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class LavaEventos {

    private LavaEventos() {}

    private static boolean esLava(BlockState s) {
        return s.is(net.minecraft.world.level.block.Blocks.LAVA)
                || s.getFluidState().getType() == Fluids.LAVA;
    }

    private static double lavaAdyacente(ServerLevel sl, BlockPos pos) {
        double maxima = Double.NaN;
        for (Direction d : Direction.values()) {
            BlockPos np = pos.relative(d);
            if (!sl.isLoaded(np)) continue;
            if (esLava(sl.getBlockState(np))) {
                double t = TemperaturaLava.temperatura(np.getY());
                if (Double.isNaN(maxima) || t > maxima) maxima = t;
            }
        }
        return maxima;
    }

    /** Revisa un bloque concreto (y si es lava, sus 6 vecinos). */
    public static void revisar(ServerLevel sl, BlockPos pos, long ahora) {
        if (!sl.isLoaded(pos)) return;
        BlockState state = sl.getBlockState(pos);
        if (esLava(state)) {
            for (Direction d : Direction.values()) {
                BlockPos np = pos.relative(d);
                if (sl.isLoaded(np)) revisarBloque(sl, np, ahora);
            }
            return;
        }
        revisarBloque(sl, pos, ahora);
    }

    private static void revisarBloque(ServerLevel sl, BlockPos pos, long ahora) {
        BlockState state = sl.getBlockState(pos);
        if (state.isAir() || esLava(state)) return;
        String id = TemperaturaMundo.idBloque(state);
        AsociacionMaterial asoc = Materiales.asociacionDe(id).orElse(null);
        if (asoc == null) return;
        double lavaT = lavaAdyacente(sl, pos);
        if (Double.isNaN(lavaT)) return;
        Material mat = Materiales.tablaActiva().porId(asoc.materialId()).orElse(null);
        ReglasLava.Resultado r = ReglasLava.evaluarBloque(id, asoc.forma(), mat, lavaT);
        if (r == ReglasLava.Resultado.ESCORIA) {
            sl.setBlockAndUpdate(pos, EFBlocks.SLAG_BLOCK.get().defaultBlockState());
            MapaCalor.get(sl).eliminar(pos);
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.7,
                    pos.getZ() + 0.5, 8, 0.25, 0.2, 0.25, 0.02);
            sl.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 0.8F);
        } else if (r == ReglasLava.Resultado.FUNDIDO) {
            // H3-F13: misma ruta compartida que cualquier otra fuente de calor.
            if (EFFluids.bloqueFundido(asoc.materialId()) != null) {
                FundicionMetal.colocarBloqueFundido(sl, pos, asoc.materialId());
            }
        } else if (r == ReglasLava.Resultado.CALIENTA) {
            // bloque metálico que aún no funde: asegurar que entra al motor térmico
            if (!MapaCalor.get(sl).contiene(pos)) {
                TemperaturaMundo.setTemperatura(sl, pos,
                        ModeloTemperatura.AMBIENTE_C + 1.0, ahora);
            }
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        revisar(sl, event.getPos(), sl.getGameTime());
    }

    @SubscribeEvent
    public static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        revisar(sl, event.getPos(), sl.getGameTime());
    }

    /** Procesa un ítem suelto en contacto con lava (llamado antes del tick vanilla). */
    public static void procesarItemEnLava(ServerLevel sl, ItemEntity ie, long ahora) {
        ItemStack stack = ie.getItem();
        if (stack.isEmpty()) return;
        BlockPos pos = ie.blockPosition();
        boolean lava = ie.isInLava()
                || sl.getFluidState(pos).getType() == Fluids.LAVA
                || sl.getFluidState(pos.below()).getType() == Fluids.LAVA;
        if (!lava) return;
        BlockPos lavaPos = sl.getFluidState(pos).getType() == Fluids.LAVA ? pos : pos.below();
        double lavaT = TemperaturaLava.temperatura(lavaPos.getY());
        String id = Termica.idItem(stack);
        if (ReglasLava.esEscoria(id)) return; // la escoria ya flota; no se reprocesa
        AsociacionMaterial asoc = Materiales.asociacionDe(id).orElse(null);
        if (asoc == null) return;
        Material mat = Materiales.tablaActiva().porId(asoc.materialId()).orElse(null);
        ReglasLava.Resultado r = ReglasLava.evaluarItem(id, asoc.forma(), mat, lavaT);
        switch (r) {
            case ESCORIA -> {
                ie.setItem(new ItemStack(EFItems.SLAG.get(), stack.getCount()));
                // H3-F13b: la escoria flota visible, determinista e inmune a quemarse.
                ItemFlotanteLava.anclar(sl, ie, ie.getX(), ie.getZ(), lavaPos);
                sl.sendParticles(ParticleTypes.LARGE_SMOKE, ie.getX(), ie.getY() + 0.15, ie.getZ(),
                        5, 0.15, 0.1, 0.15, 0.02);
                sl.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 0.9F);
            }
            case SE_QUEMA, SE_DISUELVE -> {
                ie.discard();
            }
            case FUNDIDO -> {
                double totalMb = stack.getCount() * ModeloTemperatura.masaMb(asoc.forma());
                boolean colocado = false;
                if (asoc.forma() == com.angel.erosionflow.materiales.FormaMaterial.BLOQUE
                        && EFFluids.bloqueFundido(asoc.materialId()) != null) {
                    colocado = true;
                    for (int i = 0; i < stack.getCount(); i++) {
                        BlockPos destino = i == 0 ? pos : pos.above(i);
                        if (destino.equals(pos) || sl.getBlockState(destino).canBeReplaced()) {
                            FundicionMetal.colocarBloqueFundido(sl, destino, asoc.materialId());
                        } else {
                            colocado = false;
                            break;
                        }
                    }
                    if (colocado) {
                        ie.discard();
                        break;
                    }
                }
                // H3-F13b: gota determinista flotando en el sitio donde cayó el ítem.
                ItemStack gota = com.angel.erosionflow.items.ItemGotaFundida.crear(
                        asoc.materialId(), totalMb);
                double gx = ie.getX(), gz = ie.getZ();
                ie.discard();
                ItemEntity nueva = new ItemEntity(sl, gx, lavaPos.getY() + 1.0, gz, gota);
                nueva.setDefaultPickUpDelay();
                nueva.setDeltaMovement(0.0, 0.0, 0.0);
                sl.addFreshEntity(nueva);
                ItemFlotanteLava.anclar(sl, nueva, gx, gz, lavaPos);
            }
            case CALIENTA -> {
                // metal que aún no funde: se calienta y se empuja fuera de la lava sin perderse
                Termica.escribirTemperaturaItem(stack, lavaT, ahora);
                ie.setRemainingFireTicks(0);
                int y = pos.getY();
                for (int dy = 1; dy <= 6; dy++) {
                    BlockPos arriba = pos.above(dy);
                    if (sl.getFluidState(arriba).isEmpty() && sl.getBlockState(arriba).getCollisionShape(sl, arriba).isEmpty()) {
                        ie.setPos(ie.getX(), arriba.getY() + 0.25, ie.getZ());
                        ie.setDeltaMovement(0, 0.05, 0);
                        break;
                    }
                }
            }
            default -> { }
        }
    }
}
