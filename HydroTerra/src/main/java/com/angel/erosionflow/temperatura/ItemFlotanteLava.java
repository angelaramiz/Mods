package com.angel.erosionflow.temperatura;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * H3-F13b: gotas de metal fundido y escorias que flotan de forma determinista
 * sobre la lava, en el punto donde cayeron los ítems. Sin velocidad aleatoria,
 * sin hundirse, inmunes al fuego/lava y recogibles. Solo se rastrea la lista
 * corta de ítems flotantes (no todos los ítems del mundo).
 */
public final class ItemFlotanteLava {

    private ItemFlotanteLava() {}

    private record Ancla(double x, double y, double z) {}

    private static final Map<ServerLevel, Map<ItemEntity, Ancla>> FLOTAN =
            Collections.synchronizedMap(new WeakHashMap<>());

    /**
     * Fija el ítem sobre la superficie de la lava en (x, z). La altura se
     * calcula con la altura real del fluido en el bloque de lava.
     */
    public static void anclar(ServerLevel sl, ItemEntity ie, double x, double z, BlockPos lavaPos) {
        if (sl == null || ie == null || lavaPos == null) return;
        FluidState fs = sl.getFluidState(lavaPos);
        double alto = fs.getType() == Fluids.LAVA
                ? Math.max(0.2, Math.min(1.0, fs.getHeight(sl, lavaPos)))
                : 0.9;
        double y = lavaPos.getY() + alto + 0.02;
        anclarEn(sl, ie, x, y, z);
    }

    public static void anclarEn(ServerLevel sl, ItemEntity ie, double x, double y, double z) {
        ie.setNoGravity(true);
        ie.setInvulnerable(true);
        ie.setRemainingFireTicks(0);
        ie.setDeltaMovement(0.0, 0.0, 0.0);
        ie.setPos(x, y, z);
        ie.setUnlimitedLifetime();
        ie.getPersistentData().putBoolean("ErosionFlowFlotante", true);
        FLOTAN.computeIfAbsent(sl, k -> new WeakHashMap<>()).put(ie, new Ancla(x, y, z));
    }

    public static boolean estaAnclado(ItemEntity ie) {
        if (ie == null) return false;
        for (Map<ItemEntity, Ancla> m : FLOTAN.values()) {
            if (m.containsKey(ie)) return true;
        }
        return false;
    }

    /** Mantiene cada ítem flotante en su ancla (llamado al inicio/fin del tick). */
    public static void tick(ServerLevel sl, long ahora) {
        Map<ItemEntity, Ancla> mapa = FLOTAN.get(sl);
        if (mapa == null || mapa.isEmpty()) return;
        for (Map.Entry<ItemEntity, Ancla> e : new ArrayList<>(mapa.entrySet())) {
            ItemEntity ie = e.getKey();
            if (!ie.isAlive() || ie.isRemoved()) {
                mapa.remove(ie);
                continue;
            }
            Ancla a = e.getValue();
            ie.setNoGravity(true);
            ie.setInvulnerable(true);
            ie.setRemainingFireTicks(0);
            ie.setDeltaMovement(0.0, 0.0, 0.0);
            ie.setPos(a.x(), a.y(), a.z());
            ie.setUnlimitedLifetime();
        }
        if (mapa.isEmpty()) FLOTAN.remove(sl);
    }

    public static int cantidad(ServerLevel sl) {
        Map<ItemEntity, Ancla> m = FLOTAN.get(sl);
        return m == null ? 0 : m.size();
    }

    public static void limpiar(ServerLevel sl) {
        FLOTAN.remove(sl);
    }
}
