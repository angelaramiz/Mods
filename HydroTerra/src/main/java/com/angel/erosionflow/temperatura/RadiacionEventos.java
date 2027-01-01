package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.CrucibleBlock;
import com.angel.erosionflow.blocks.MoltenMetalBlock;
import com.angel.erosionflow.items.ItemPrendaTermica;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** Daño radiante a intervalos alrededor de jugadores y fuentes activas (H3-F9). */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class RadiacionEventos {
    private RadiacionEventos() {}

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.level instanceof ServerLevel sl)) return;
        long ahora = sl.getGameTime();
        if (ahora % 20L != 0L) return;
        for (ServerPlayer player : sl.players()) {
            evaluarJugador(sl, player, ahora);
        }
    }

    static double fuenteC(ServerLevel sl, BlockPos pos, long ahora) {
        BlockState st = sl.getBlockState(pos);
        if (st.is(net.minecraft.world.level.block.Blocks.LAVA)
                || st.getFluidState().getType() == net.minecraft.world.level.material.Fluids.LAVA) {
            return TemperaturaLava.temperatura(pos.getY());
        }
        if (st.getBlock() instanceof MoltenMetalBlock) {
            double t = FundidosActivos.temperatura(sl, pos);
            if (t > ModeloTemperatura.AMBIENTE_C + 1) return t;
            return 0;
        }
        if (st.getBlock() instanceof AbstractFurnaceBlock && st.hasProperty(AbstractFurnaceBlock.LIT)
                && st.getValue(AbstractFurnaceBlock.LIT)) {
            return 600.0;
        }
        if (st.getBlock() instanceof CampfireBlock && st.hasProperty(CampfireBlock.LIT)
                && st.getValue(CampfireBlock.LIT)) {
            return 600.0;
        }
        if (st.getBlock() instanceof CrucibleBlock) {
            return TemperaturaMundo.getTemperatura(sl, pos, ahora);
        }
        return 0;
    }

    private record Muro(boolean hay, Aislamiento.Nivel nivel, boolean bloqueoTotal) {}

    static Muro muroEntre(ServerLevel sl, Vec3 desde, Vec3 hasta) {
        Vec3 d = hasta.subtract(desde);
        int pasos = Math.max(4, (int) Math.ceil(d.length() * 4));
        for (int i = 1; i < pasos; i++) {
            double t = i / (double) pasos;
            BlockPos p = BlockPos.containing(desde.x + d.x * t, desde.y + d.y * t, desde.z + d.z * t);
            BlockState st = sl.getBlockState(p);
            if (st.isAir() || !st.getFluidState().isEmpty()) continue;
            String id = TemperaturaMundo.idBloque(st);
            Aislamiento.Nivel nivel = Aislamiento.nivelDeBloque(id);
            if (nivel != Aislamiento.Nivel.NINGUNO) {
                return new Muro(true, nivel, nivel == Aislamiento.Nivel.NIVEL_3);
            }
            if (st.isSolidRender(sl, p)) {
                return new Muro(true, Aislamiento.Nivel.NINGUNO, true);
            }
        }
        return new Muro(false, Aislamiento.Nivel.NINGUNO, false);
    }

    public static void evaluarJugador(ServerLevel sl, ServerPlayer player, long ahora) {
        if (player.isCreative() || player.isSpectator()) return;
        if (player.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE)) return;
        RadiacionTermica.Prenda prenda = ItemPrendaTermica.prendaEquipada(player);
        BlockPos base = player.blockPosition();
        Vec3 ojo = player.getEyePosition();
        List<Double> danios = new ArrayList<>();
        int r = RadiacionTermica.RADIO_BLOQUES;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    BlockPos pos = base.offset(dx, dy, dz);
                    if (!sl.isLoaded(pos)) continue;
                    double fuente = fuenteC(sl, pos, ahora);
                    if (fuente <= RadiacionTermica.UMBRAL_FUENTE_C) continue;
                    Vec3 centro = Vec3.atCenterOf(pos);
                    double distReal = ojo.distanceTo(centro);
                    int dist = (int) Math.floor(distReal);
                    if (dist < 1) dist = 1;
                    if (dist > RadiacionTermica.RADIO_BLOQUES) continue;
                    Muro muro = muroEntre(sl, ojo, centro);
                    if (muro.bloqueoTotal()) continue;
                    double d = RadiacionTermica.danioFinal(fuente, dist, muro.hay(), muro.nivel(),
                            prenda, false, false, false);
                    if (d > 0) danios.add(d);
                }
            }
        }
        double total = RadiacionTermica.sumarFuentes(danios);
        if (total > 0) {
            player.hurt(sl.damageSources().onFire(), (float) total);
        }
    }
}
