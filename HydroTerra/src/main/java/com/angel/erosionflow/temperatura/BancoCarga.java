package com.angel.erosionflow.temperatura;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import com.angel.erosionflow.atmos.AtmosphereStorage;
import java.util.List;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Banco de carga para la medición de rendimiento H3-F10 (pilas calientes en cofres y bloques calientes). */
public final class BancoCarga {
    private BancoCarga() {}

    private static final Map<ServerLevel, List<BlockPos>> BLOQUES = new WeakHashMap<>();
    private static final Map<ServerLevel, List<BlockPos>> CONTENEDORES = new WeakHashMap<>();

    public static int cargar(ServerLevel sl, BlockPos centro, int nBloques, int nPilas) {
        limpiar(sl);
        long ahora = sl.getGameTime();
        List<BlockPos> puestosBloques = new ArrayList<>();
        List<BlockPos> puestosCont = new ArrayList<>();

        // Bloques de metal calientes: rejilla en el aire alrededor del centro, solo en chunks cargados
        int colocados = 0;
        int lado = Math.max(4, (int) Math.ceil(Math.sqrt(Math.max(1, nBloques))));
        for (int capa = 0; colocados < nBloques && capa < 16; capa++) {
            for (int i = 0; i < lado * lado && colocados < nBloques; i++) {
                int cx = i % lado - lado / 2;
                int cz = i / lado - lado / 2;
                BlockPos pos = centro.offset(cx, 3 + capa * 2, 8 + cz);
                if (!sl.isLoaded(pos)) continue;
                BlockState prev = sl.getBlockState(pos);
                if (!prev.isAir() && !prev.canBeReplaced()) continue;
                sl.setBlock(pos, Blocks.IRON_BLOCK.defaultBlockState(), 3);
                TemperaturaMundo.setTemperatura(sl, pos, 1200.0, ahora);
                puestosBloques.add(pos);
                colocados++;
            }
        }
        // Pilas calientes en barriles (27 pilas por barril, 64 ítems por pila), sin tick por ítem
        int pilas = 0;
        int nBarriles = (int) Math.ceil(nPilas / 27.0);
        int anchoB = Math.max(3, (int) Math.ceil(Math.sqrt(nBarriles)));
        int bcol = 0;
        for (int b = 0; b < nBarriles && pilas < nPilas; b++) {
            int bx = b % anchoB - anchoB / 2;
            int bz = b / anchoB - anchoB / 2;
            BlockPos pos = centro.offset(-8 + bx * 2, 0, 4 + bz * 2);
            if (!sl.isLoaded(pos)) continue;
            BlockState prev = sl.getBlockState(pos);
            if (!prev.isAir() && !prev.canBeReplaced()) pos = pos.above();
            sl.setBlock(pos, Blocks.BARREL.defaultBlockState(), 3);
            if (sl.getBlockEntity(pos) instanceof BarrelBlockEntity barril) {
                for (int slot = 0; slot < 27 && pilas < nPilas; slot++) {
                    ItemStack pila = new ItemStack(Items.IRON_INGOT, 64);
                    Termica.escribirTemperaturaItem(pila, 1200.0, ahora);
                    barril.setItem(slot, pila);
                    pilas++;
                }
                barril.setChanged();
            }
            puestosCont.add(pos);
        }
        BLOQUES.put(sl, puestosBloques);
        CONTENEDORES.put(sl, puestosCont);
        return colocados + pilas;
    }


    // ---------------- H18-F5: carga de la Edad del Cobre ----------------
    private static final Map<ServerLevel, List<BlockPos>> POSICIONES_H18 = new WeakHashMap<>();
    private static final Map<ServerLevel, List<ChunkPos>> CHUNKS_H18 = new WeakHashMap<>();
    private static final Map<ServerLevel, int[]> RESUMEN_H18 = new WeakHashMap<>();

    /** Resumen [hornos, pilas, torres, marcos, chunksContaminados]. */
    public static int[] resumenH18(ServerLevel sl) {
        int[] r = RESUMEN_H18.get(sl);
        return r == null ? new int[]{0, 0, 0, 0, 0} : r;
    }

    /**
     * Carga H18 de rendimiento: 100 hornos de arcilla activos con fuelle,
     * 100 pilas de carbonización cargadas, 30 torres de marcos de cobre (5
     * marcos + controlador) y 49 chunks contaminados alrededor del jugador.
     */
    public static int cargarH18(ServerLevel sl, BlockPos centro) {
        limpiar(sl);
        long ahora = sl.getGameTime();
        List<BlockPos> puestas = new ArrayList<>();
        List<ChunkPos> chunks = new ArrayList<>();
        int hornos = 0, pilas = 0, torres = 0, marcos = 0;
        int cy = centro.getY();
        // 100 hornos de arcilla activos con fuelle encima.
        for (int i = 0; i < 10; i++) {
            for (int j = 0; j < 10; j++) {
                BlockPos kp = new BlockPos(centro.getX() - 14 + i * 3, cy, centro.getZ() + 3 + j * 3);
                BlockPos bp = kp.above();
                if (!sl.isLoaded(kp) || !sl.getBlockState(kp).isAir()) continue;
                if (!sl.getBlockState(bp).isAir()) continue;
                sl.setBlock(kp, com.angel.erosionflow.blocks.EFBlocks.CLAY_KILN.get().defaultBlockState(), 3);
                sl.setBlock(bp, com.angel.erosionflow.blocks.EFBlocks.BELLOWS.get().defaultBlockState(), 3);
                if (sl.getBlockEntity(kp) instanceof com.angel.erosionflow.multiblock.ClayKilnBlockEntity k) {
                    ItemStack carbon = new ItemStack(Items.CHARCOAL, 2);
                    for (int f = 0; f < 10; f++) {
                        k.cargarCombustible("minecraft:charcoal", carbon, sl, kp, ahora, true);
                    }
                    ItemStack mineral = new ItemStack(
                            com.angel.erosionflow.registry.EFItems.NATIVE_COPPER_NORMAL.get(), 8);
                    for (int n = 0; n < 8; n++) {
                        k.cargarMineral("erosionflow:native_copper_normal", mineral, true);
                    }
                    AireForzado.activar(sl, bp, 24000);
                    hornos++;
                    puestas.add(kp);
                    puestas.add(bp);
                } else {
                    sl.setBlock(kp, Blocks.AIR.defaultBlockState(), 3);
                    sl.setBlock(bp, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        // 100 pilas de carbonización cargadas (sin ticker; datos activos).
        for (int i = 0; i < 10; i++) {
            for (int j = 0; j < 10; j++) {
                BlockPos pp = new BlockPos(centro.getX() - 34 + i * 2, cy, centro.getZ() + 1 + j * 2);
                if (!sl.isLoaded(pp) || !sl.getBlockState(pp).isAir()) continue;
                sl.setBlock(pp, com.angel.erosionflow.blocks.EFBlocks.CARBONIZATION_PILE.get()
                        .defaultBlockState().setValue(
                                com.angel.erosionflow.blocks.CarbonizationPileBlock.ESTADO, 1), 3);
                if (sl.getBlockEntity(pp) instanceof com.angel.erosionflow.blocks.CarbonizationPileBlockEntity be) {
                    CompoundTag tag = new CompoundTag();
                    tag.putLong("InicioTick", ahora);
                    tag.putInt("Troncos", 4);
                    be.load(tag);
                    pilas++;
                    puestas.add(pp);
                } else {
                    sl.setBlock(pp, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        // 30 torres de marcos de cobre (5 de alto) con su controlador.
        for (int i = 0; i < 5; i++) {
            for (int j = 0; j < 6; j++) {
                int bx = centro.getX() + 2 + i * 4;
                int bz = centro.getZ() - 26 + j * 4;
                boolean ok = true;
                for (int h = 0; h < 5; h++) {
                    if (!sl.isLoaded(new BlockPos(bx, cy + h, bz))
                            || !sl.getBlockState(new BlockPos(bx, cy + h, bz)).isAir()) {
                        ok = false; break;
                    }
                }
                BlockPos cp = new BlockPos(bx + 1, cy, bz);
                if (!ok || !sl.isLoaded(cp) || !sl.getBlockState(cp).isAir()) continue;
                for (int h = 0; h < 5; h++) {
                    BlockPos fp = new BlockPos(bx, cy + h, bz);
                    sl.setBlock(fp, com.angel.erosionflow.blocks.EFBlocks.COPPER_FRAME.get().defaultBlockState(), 3);
                    puestas.add(fp);
                    marcos++;
                }
                sl.setBlock(cp, com.angel.erosionflow.blocks.EFBlocks.FRAME_CONTROLLER.get().defaultBlockState(), 3);
                puestas.add(cp);
                torres++;
            }
        }
        // 7x7 chunks contaminados alrededor del jugador.
        ChunkPos centroChunk = new ChunkPos(centro);
        var atm = AtmosphereStorage.get(sl);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                ChunkPos cp = new ChunkPos(centroChunk.x + dx, centroChunk.z + dz);
                atm.set(cp, com.angel.erosionflow.atmos.AtmosGas.CO2, 1500);
                atm.set(cp, com.angel.erosionflow.atmos.AtmosGas.SO2, 500);
                atm.set(cp, com.angel.erosionflow.atmos.AtmosGas.DUST, 400);
                chunks.add(cp);
            }
        }
        POSICIONES_H18.put(sl, puestas);
        CHUNKS_H18.put(sl, chunks);
        RESUMEN_H18.put(sl, new int[]{hornos, pilas, torres, marcos, chunks.size()});
        return puestas.size();
    }

    public static void limpiar(ServerLevel sl) {
        List<BlockPos> bloques = BLOQUES.remove(sl);
        if (bloques != null) {
            MapaCalor mapa = MapaCalor.get(sl);
            for (BlockPos p : bloques) {
                if (sl.isLoaded(p)) {
                    sl.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                    mapa.eliminar(p);
                }
            }
        }
        List<BlockPos> cont = CONTENEDORES.remove(sl);
        if (cont != null) {
            for (BlockPos p : cont) {
                if (sl.isLoaded(p)) sl.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
        }
        List<BlockPos> h18 = POSICIONES_H18.remove(sl);
        if (h18 != null) {
            MapaCalor mapa = MapaCalor.get(sl);
            for (BlockPos p : h18) {
                if (sl.isLoaded(p)) {
                    sl.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                    mapa.eliminar(p);
                }
            }
        }
        List<ChunkPos> chunks = CHUNKS_H18.remove(sl);
        if (chunks != null) {
            var atm = AtmosphereStorage.get(sl);
            for (ChunkPos cp : chunks) {
                for (com.angel.erosionflow.atmos.AtmosGas g : com.angel.erosionflow.atmos.AtmosGas.values()) {
                    atm.set(cp, g, 0);
                }
            }
        }
        AireForzado.limpiar(sl);
        RESUMEN_H18.remove(sl);
    }

    public static int bloquesActivos(ServerLevel sl) {
        return MapaCalor.get(sl).tamano();
    }
}
