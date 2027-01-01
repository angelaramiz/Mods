package com.angel.erosionflow.cobre;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.EFBlocks;
import com.angel.erosionflow.blocks.FrameControllerBlock;
import com.angel.erosionflow.multiblock.FrameControllerBlockEntity;
import com.angel.erosionflow.temperatura.TemperaturaMundo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Controlador mínimo de estructuras de marco (H18-F5) detrás de la API de
 * validación pura {@link ValidadorEstructura}. Valida al cambiar la
 * estructura (colocar/romper bloques cerca) y cuando un marco cruza el umbral
 * de temperatura, nunca escaneando el mundo en cada tick. Los bloques
 * sólidos no se mueven al quedar inválida la estructura.
 *
 * <p>Reglas de estructura: marcos conectados en 6 direcciones; la carga son
 * los bloques no vacíos apilados directamente sobre cada columna de marcos
 * hasta el primer hueco; la altura cubre marcos y carga; el controlador no
 * cuenta. En estructuras mixtas se usan los límites del tier más bajo.</p>
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ControladoresMarco {
    private ControladoresMarco() {}

    private static final int MAX_MARCOS_ESCANEO = 512;
    private static final int RADIO_AVISO = 24;

    private static final Map<ServerLevel, Set<BlockPos>> CONTROLADORES =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ServerLevel, Set<BlockPos>> PENDIENTES =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ServerLevel, Deque<BlockPos>> COLA =
            Collections.synchronizedMap(new WeakHashMap<>());

    public static void registrar(ServerLevel sl, BlockPos pos) {
        if (sl == null || pos == null) return;
        CONTROLADORES.computeIfAbsent(sl, k -> Collections.synchronizedSet(new HashSet<>()))
                .add(pos.immutable());
    }

    public static void quitar(ServerLevel sl, BlockPos pos) {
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

    /** Revalida los controladores cercanos a un cambio de estructura o temperatura. */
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
                    && Math.abs(c.getZ() - cambio.getZ()) <= RADIO_AVISO
                    && Math.abs(c.getY() - cambio.getY()) <= RADIO_AVISO) {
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
            if (sl.getBlockState(pos).getBlock() instanceof FrameControllerBlock
                    && sl.getBlockEntity(pos) instanceof FrameControllerBlockEntity) {
                validarYActualizar(sl, pos);
                hechos++;
            } else {
                quitar(sl, pos);
            }
        }
    }

    /** Valida al instante y muestra el resultado al jugador (clic derecho). */
    public static ValidadorEstructura.Resultado validarAhora(ServerLevel sl, BlockPos cpos,
                                                             ServerPlayer player) {
        ValidadorEstructura.Resultado r = validarYActualizar(sl, cpos);
        if (player != null) {
            String falloKey = claveBloqueFallo(sl, cpos, r);
            player.displayClientMessage(mensaje(r, falloKey), false);
        }
        return r;
    }

    public static ValidadorEstructura.Resultado validarYActualizar(ServerLevel sl, BlockPos cpos) {
        ValidadorEstructura.Resultado r = escanearYValidar(sl, cpos, sl.getGameTime());
        if (sl.getBlockEntity(cpos) instanceof FrameControllerBlockEntity be) {
            String falloKey = claveBloqueFallo(sl, cpos, r);
            be.aplicar(r, falloKey);
            BlockState st = sl.getBlockState(cpos);
            if (st.getBlock() instanceof FrameControllerBlock
                    && st.hasProperty(FrameControllerBlock.VALIDO)
                    && st.getValue(FrameControllerBlock.VALIDO) != r.valida()) {
                sl.setBlock(cpos, st.setValue(FrameControllerBlock.VALIDO, r.valida()), 3);
            }
        }
        return r;
    }

    public static String claveBloqueFallo(ServerLevel sl, BlockPos cpos, ValidadorEstructura.Resultado r) {
        if (r == null || !r.tieneFallo()) return "block.erosionflow.copper_frame";
        BlockPos p = new BlockPos(r.falloX(), r.falloY(), r.falloZ());
        if (r.motivo() == ValidadorEstructura.Motivo.SIN_MARCOS && sl.getBlockEntity(cpos) != null) {
            return sl.getBlockState(cpos).getBlock().getDescriptionId();
        }
        BlockState st = sl.isLoaded(p) ? sl.getBlockState(p) : EFBlocks.COPPER_FRAME.get().defaultBlockState();
        return st.getBlock().getDescriptionId();
    }

    /** Escaneo acotado (solo cuando se valida) y validación pura. */
    public static ValidadorEstructura.Resultado escanearYValidar(ServerLevel sl, BlockPos cpos, long ahora) {
        Map<BlockPos, TierMarco> marcos = new LinkedHashMap<>();
        Deque<BlockPos> cola = new ArrayDeque<>();
        for (Direction d : Direction.values()) {
            BlockPos np = cpos.relative(d);
            if (esMarco(sl, np) && !marcos.containsKey(np)) {
                marcos.put(np.immutable(), TierMarco.COBRE);
                cola.add(np.immutable());
            }
        }
        while (!cola.isEmpty() && marcos.size() < MAX_MARCOS_ESCANEO) {
            BlockPos p = cola.poll();
            for (Direction d : Direction.values()) {
                BlockPos np = p.relative(d);
                if (!marcos.containsKey(np) && esMarco(sl, np) && marcos.size() < MAX_MARCOS_ESCANEO) {
                    marcos.put(np.immutable(), TierMarco.COBRE);
                    cola.add(np.immutable());
                }
            }
        }
        if (marcos.isEmpty()) {
            return ValidadorEstructura.Resultado.sinMarcos(cpos.getX(), cpos.getY(), cpos.getZ());
        }
        List<EstructuraMarco.Marco> listaMarcos = new ArrayList<>();
        Map<EstructuraMarco.Pos, Double> temps = new HashMap<>();
        Map<Long, int[]> topePorColumna = new LinkedHashMap<>();
        for (Map.Entry<BlockPos, TierMarco> e : marcos.entrySet()) {
            BlockPos p = e.getKey();
            listaMarcos.add(new EstructuraMarco.Marco(p.getX(), p.getY(), p.getZ(), e.getValue()));
            temps.put(new EstructuraMarco.Pos(p.getX(), p.getY(), p.getZ()),
                    TemperaturaMundo.getTemperatura(sl, p, ahora));
            long col = (((long) p.getX()) << 32) ^ (p.getZ() & 0xFFFFFFFFL);
            int[] actual = topePorColumna.get(col);
            if (actual == null || p.getY() > actual[2]) {
                topePorColumna.put(col, new int[]{p.getX(), p.getZ(), p.getY()});
            }
        }
        // Carga: bloques no vacíos apilados sobre cada columna de marcos hasta el primer hueco.
        List<EstructuraMarco.Pos> carga = new ArrayList<>();
        Set<BlockPos> vistos = new HashSet<>();
        for (int[] col : topePorColumna.values()) {
            int x = col[0], z = col[1], top = col[2];
            for (int y = top + 1; y < sl.getMaxBuildHeight(); y++) {
                BlockPos p = new BlockPos(x, y, z);
                if (!sl.isLoaded(p)) break;
                BlockState st = sl.getBlockState(p);
                if (st.isAir()) break;
                if (esMarco(sl, p)) break;
                if (p.equals(cpos)) continue; // el controlador no cuenta como carga
                if (vistos.add(p)) carga.add(new EstructuraMarco.Pos(x, y, z));
                if (carga.size() > 1024) break;
            }
        }
        EstructuraMarco estructura = new EstructuraMarco(listaMarcos, carga);
        return ValidadorEstructura.validar(estructura,
                m -> temps.getOrDefault(m.pos(), com.angel.erosionflow.temperatura.ModeloTemperatura.AMBIENTE_C));
    }

    private static boolean esMarco(ServerLevel sl, BlockPos pos) {
        if (!sl.isLoaded(pos)) return false;
        Block b = sl.getBlockState(pos).getBlock();
        return b instanceof com.angel.erosionflow.blocks.CopperFrameBlock;
    }

    public static String fmt(double v) {
        return String.format(Locale.ROOT, "%.0f", v);
    }

    /** Mensaje traducible del resultado (controlador y chat). */
    public static Component mensaje(ValidadorEstructura.Resultado r, String falloKey) {
        if (r.valida()) {
            return Component.translatable("mensaje.erosionflow.marco_valido",
                    Component.translatable("tier.erosionflow." + (r.tier() == null ? "cobre" : r.tier().id())),
                    r.carga(), r.limites().cargaMax(), r.altura(), r.limites().alturaMax(),
                    fmt(r.tempMaxC()), fmt(r.limites().tempMaxC()));
        }
        Component razon = switch (r.motivo()) {
            case ALTURA -> Component.translatable("motivo.erosionflow.altura",
                    r.altura(), r.limites().alturaMax());
            case CARGA -> Component.translatable("motivo.erosionflow.carga",
                    r.carga(), r.limites().cargaMax());
            case TEMPERATURA -> Component.translatable("motivo.erosionflow.temperatura",
                    fmt(r.tempMaxC()), fmt(r.limites().tempMaxC()));
            case SIN_MARCOS -> Component.translatable("motivo.erosionflow.sin_marcos");
            default -> Component.translatable("motivo.erosionflow.ok");
        };
        Component bloque = Component.translatable(falloKey == null || falloKey.isEmpty()
                ? "block.erosionflow.copper_frame" : falloKey);
        return Component.translatable("mensaje.erosionflow.marco_invalido",
                razon, bloque, r.falloX(), r.falloY(), r.falloZ());
    }
}
