package com.angel.erosionflow.temperatura;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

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
    }

    public static int bloquesActivos(ServerLevel sl) {
        return MapaCalor.get(sl).tamano();
    }
}
