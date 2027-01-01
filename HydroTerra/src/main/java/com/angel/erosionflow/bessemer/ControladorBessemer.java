package com.angel.erosionflow.bessemer;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.BessemerControllerBlock;
import com.angel.erosionflow.cobre.ValidadorEstructura;
import com.angel.erosionflow.multiblock.BessemerControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Validación del multibloque Bessemer (H12-F2) al cambiar bloques cercanos
 * (no escaneo por tick) y registro de convertidores activos para métricas.
 * Extiende el patrón de H18 ({@link ValidadorEstructura} /
 * {@code ControladoresMarco}). Los bloques sólidos nunca se mueven al
 * invalidarse la estructura.
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ControladorBessemer {
    private ControladorBessemer() {}

    private static final int RADIO_AVISO = 6;
    private static final Map<ServerLevel, Set<BlockPos>> CONTROLADORES =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ServerLevel, Set<BlockPos>> PENDIENTES =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ServerLevel, Deque<BlockPos>> COLA =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ServerLevel, Set<BlockPos>> ACTIVOS =
            Collections.synchronizedMap(new WeakHashMap<>());

    public static void registrar(ServerLevel sl, BlockPos pos) {
        if (sl == null || pos == null) return;
        CONTROLADORES.computeIfAbsent(sl, k -> Collections.synchronizedSet(new HashSet<>()))
                .add(pos.immutable());
    }

    public static void quitar(ServerLevel sl, BlockPos pos) {
        if (sl == null || pos == null) return;
        Set<BlockPos> set = CONTROLADORES.get(sl);
        if (set != null) set.remove(pos);
        Set<BlockPos> pend = PENDIENTES.get(sl);
        if (pend != null) pend.remove(pos);
    }

    public static void solicitar(ServerLevel sl, BlockPos pos) {
        if (sl == null || pos == null) return;
        Set<BlockPos> pend = PENDIENTES.computeIfAbsent(sl,
                k -> Collections.synchronizedSet(new HashSet<>()));
        if (pend.add(pos.immutable())) {
            COLA.computeIfAbsent(sl, k -> new ArrayDeque<>()).add(pos.immutable());
        }
    }

    public static void marcarActivo(ServerLevel sl, BlockPos pos) {
        if (sl == null || pos == null) return;
        ACTIVOS.computeIfAbsent(sl, k -> Collections.synchronizedSet(new HashSet<>()))
                .add(pos.immutable());
    }

    public static void quitarActivo(ServerLevel sl, BlockPos pos) {
        if (sl == null || pos == null) return;
        Set<BlockPos> set = ACTIVOS.get(sl);
        if (set != null) {
            set.remove(pos);
            if (set.isEmpty()) ACTIVOS.remove(sl);
        }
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

    /** Avisa a los controladores cercanos (al colocar/romper bloques de la estructura). */
    public static void notificarCambio(ServerLevel sl, BlockPos cambio) {
        if (sl == null || cambio == null) return;
        Set<BlockPos> set = CONTROLADORES.get(sl);
        if (set == null || set.isEmpty()) return;
        List<BlockPos> copia;
        synchronized (set) {
            copia = new ArrayList<>(set);
        }
        for (BlockPos c : copia) {
            if (Math.abs(c.getX() - cambio.getX()) <= RADIO_AVISO
                    && Math.abs(c.getY() - cambio.getY()) <= RADIO_AVISO
                    && Math.abs(c.getZ() - cambio.getZ()) <= RADIO_AVISO) {
                solicitar(sl, c);
            }
        }
    }

    @SubscribeEvent
    public static void alColocarBloque(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel sl) notificarCambio(sl, event.getPos());
    }

    @SubscribeEvent
    public static void alRomperBloque(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel sl) notificarCambio(sl, event.getPos());
    }

    @SubscribeEvent
    public static void alTickNivel(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel sl)) return;
        Set<BlockPos> pend = PENDIENTES.get(sl);
        if (pend == null || pend.isEmpty()) return;
        Deque<BlockPos> cola = COLA.get(sl);
        if (cola == null) return;
        int hechos = 0;
        while (hechos < 4) {
            BlockPos pos;
            synchronized (cola) {
                pos = cola.poll();
            }
            if (pos == null) break;
            pend.remove(pos);
            if (sl.isLoaded(pos) && sl.getBlockState(pos).getBlock() instanceof BessemerControllerBlock
                    && sl.getBlockEntity(pos) instanceof BessemerControllerBlockEntity) {
                validarYActualizar(sl, pos);
                hechos++;
            } else {
                quitar(sl, pos);
            }
        }
    }

    public static ValidadorEstructura.ResultadoBessemer validarYActualizar(ServerLevel sl, BlockPos pos) {
        BlockState st = sl.getBlockState(pos);
        Direction facing = st.hasProperty(BessemerControllerBlock.FACING)
                ? st.getValue(BessemerControllerBlock.FACING) : Direction.NORTH;
        ValidadorEstructura.ResultadoBessemer r = BessemerEstructura.validar(pos, facing,
                p -> {
                    if (!sl.isLoaded(p)) return "minecraft:air";
                    Block b = sl.getBlockState(p).getBlock();
                    ResourceLocation key = ForgeRegistries.BLOCKS.getKey(b);
                    return key == null ? "minecraft:air" : key.toString();
                });
        if (sl.getBlockEntity(pos) instanceof BessemerControllerBlockEntity be) {
            be.aplicarResultado(r);
        } else if (st.getBlock() instanceof BessemerControllerBlock
                && st.getValue(BessemerControllerBlock.VALIDO) != r.valida()) {
            sl.setBlock(pos, st.setValue(BessemerControllerBlock.VALIDO, r.valida()), 3);
        }
        return r;
    }

    public static ValidadorEstructura.ResultadoBessemer validarAhora(ServerLevel sl, BlockPos pos,
                                                                      net.minecraft.server.level.ServerPlayer player) {
        ValidadorEstructura.ResultadoBessemer r = validarYActualizar(sl, pos);
        if (player != null) player.displayClientMessage(mensaje(r), false);
        return r;
    }

    public static Component nombreBloque(String key) {
        if (key == null || key.isEmpty()) return Component.literal("?");
        if (key.startsWith("erosionflow:")) {
            return Component.translatable("block.erosionflow." + key.substring("erosionflow:".length()));
        }
        if ("minecraft:air".equals(key)) return Component.translatable("block.minecraft.air");
        return Component.literal(key);
    }

    public static Component mensaje(ValidadorEstructura.ResultadoBessemer r) {
        if (r == null) return Component.translatable("mensaje.erosionflow.bessemer_invalido_patron",
                Component.literal("?"), 0, 0, 0, Component.literal("?"));
        if (r.valida()) {
            return Component.translatable("mensaje.erosionflow.bessemer_valido",
                    r.siliceOk(), r.siliceTotal());
        }
        if (r.motivo() == ValidadorEstructura.Motivo.SILICE) {
            return Component.translatable("mensaje.erosionflow.bessemer_invalido_silice",
                    nombreBloque(r.falloBloqueKey()), r.falloX(), r.falloY(), r.falloZ(),
                    nombreBloque(r.esperadoKey()), r.siliceOk(), r.siliceTotal());
        }
        return Component.translatable("mensaje.erosionflow.bessemer_invalido_patron",
                nombreBloque(r.falloBloqueKey()), r.falloX(), r.falloY(), r.falloZ(),
                nombreBloque(r.esperadoKey()));
    }
}
