package com.angel.erosionflow.canales;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.multiblock.CanalColadaBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Registro disperso de canales con metal en movimiento (H3-F11). Solo los
 * canales activos se procesan, por intervalos configurables, y el trabajo se
 * detiene cuando no queda metal líquido en movimiento (los vacíos y los
 * taponados salen del registro). No existe un motor general de gravedad.
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CanalColadaRed {
    private CanalColadaRed() {}

    private static final Map<ServerLevel, Set<BlockPos>> ACTIVOS =
            Collections.synchronizedMap(new WeakHashMap<>());

    public static void registrar(ServerLevel sl, BlockPos pos) {
        if (sl == null || pos == null) return;
        ACTIVOS.computeIfAbsent(sl, k -> Collections.synchronizedSet(new HashSet<>()))
                .add(pos.immutable());
    }

    public static void quitar(ServerLevel sl, BlockPos pos) {
        if (sl == null || pos == null) return;
        Set<BlockPos> set = ACTIVOS.get(sl);
        if (set == null) return;
        set.remove(pos);
        if (set.isEmpty()) ACTIVOS.remove(sl);
    }

    public static int activos(ServerLevel sl) {
        Set<BlockPos> set = ACTIVOS.get(sl);
        if (set == null) return 0;
        synchronized (set) {
            return set.size();
        }
    }

    public static int totalActivos() {
        int n = 0;
        for (Set<BlockPos> s : new ArrayList<>(ACTIVOS.values())) {
            synchronized (s) {
                n += s.size();
            }
        }
        return n;
    }

    @SubscribeEvent
    public static void alTickNivel(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel sl)) return;
        Set<BlockPos> set = ACTIVOS.get(sl);
        if (set == null || set.isEmpty()) return;
        long ahora = sl.getGameTime();
        int intervalo = CanalColadaLogica.intervaloTicks();
        if (ahora % intervalo != 0L) return;
        List<BlockPos> copia;
        synchronized (set) {
            copia = new ArrayList<>(set);
        }
        for (BlockPos pos : copia) {
            if (!sl.isLoaded(pos)) continue;
            if (sl.getBlockEntity(pos) instanceof CanalColadaBlockEntity be) {
                be.paso(sl, ahora);
            } else {
                set.remove(pos);
            }
        }
    }
}
