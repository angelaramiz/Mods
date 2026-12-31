package com.angel.erosionflow.corrode;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.Map;

/**
 * Cadena de deslavado ÁCIDO (charcos y lodo): la roca se deshace por
 * etapas hasta lodo líquido que fluye. Distinta de {@link CorrosionRule}
 * (contacto con smog, que termina en arena): aquí el final es fluido y
 * por eso deslava suelos y cuevas con gravedad real del fluido.
 *
 * <p>Los bloques del mod se resuelven al llamar (nunca en estático),
 * para no tocar el registro antes de tiempo.</p>
 */
public final class AcidChain {
    private AcidChain() {}

    /**
     * Grava gruesa propia, o null sin juego (tests). Sin esto, resolver el
     * bloque en un test revienta el registro no montado.
     */
    static Block coarseOrNull() {
        try {
            return com.angel.erosionflow.blocks.EFBlocks.COARSE_GRAVEL.get();
        } catch (RuntimeException sinJuego) {
            return null;
        }
    }

    /** true si esta etapa ya es lodo líquido (fluido, no bloque). */
    public static boolean liquefies(Block current) {
        return current == Blocks.GRAVEL || current == Blocks.SAND || current == Blocks.RED_SAND;
    }

    /** true si es suelo blando (se deslava al doble de ritmo que la roca). */
    public static boolean isSoftSoil(Block current) {
        return current == Blocks.GRASS_BLOCK || current == Blocks.DIRT
                || current == Blocks.COARSE_DIRT || current == Blocks.PODZOL
                || current == Blocks.MYCELIUM || current == Blocks.ROOTED_DIRT
                || current == Blocks.FARMLAND || current == Blocks.SAND
                || current == Blocks.RED_SAND || current == Blocks.GRAVEL;
    }

    /** Siguiente etapa sólida, o null si ya es lodo (ver {@code liquefies}). */
    public static Block next(Block current) {
        if (current == Blocks.STONE) return Blocks.COBBLESTONE;
        if (current == Blocks.COBBLESTONE) return coarseOrNull();
        if (current == Blocks.DEEPSLATE) return Blocks.COBBLED_DEEPSLATE;
        if (current == Blocks.COBBLED_DEEPSLATE) return coarseOrNull();
        if (current == Blocks.SANDSTONE) return Blocks.SAND;
        // Suelos: la hierba muere a tierra y los finos se lavan a arena.
        // El cultivo también cae (el ácido no perdona huertas).
        if (current == Blocks.GRASS_BLOCK) return Blocks.DIRT;
        if (current == Blocks.COARSE_DIRT) return Blocks.DIRT;
        if (current == Blocks.PODZOL) return Blocks.DIRT;
        if (current == Blocks.MYCELIUM) return Blocks.DIRT;
        if (current == Blocks.ROOTED_DIRT) return Blocks.DIRT;
        if (current == Blocks.FARMLAND) return Blocks.DIRT;
        if (current == Blocks.DIRT) return Blocks.SAND;
        Block coarse = coarseOrNull();
        if (coarse != null && current == coarse) {
            return Blocks.GRAVEL;
        }
        return null;
    }

    /** Carpintería que pudre a tierra (puertas y trampillas, no: funcionales). */
    private static final java.util.Set<Block> WOODWORK = java.util.Set.copyOf(java.util.List.of(
            Blocks.OAK_STAIRS, Blocks.SPRUCE_STAIRS, Blocks.BIRCH_STAIRS, Blocks.JUNGLE_STAIRS,
            Blocks.ACACIA_STAIRS, Blocks.DARK_OAK_STAIRS, Blocks.MANGROVE_STAIRS, Blocks.CHERRY_STAIRS,
            Blocks.CRIMSON_STAIRS, Blocks.WARPED_STAIRS, Blocks.BAMBOO_STAIRS, Blocks.BAMBOO_MOSAIC_STAIRS,
            Blocks.OAK_SLAB, Blocks.SPRUCE_SLAB, Blocks.BIRCH_SLAB, Blocks.JUNGLE_SLAB,
            Blocks.ACACIA_SLAB, Blocks.DARK_OAK_SLAB, Blocks.MANGROVE_SLAB, Blocks.CHERRY_SLAB,
            Blocks.CRIMSON_SLAB, Blocks.WARPED_SLAB, Blocks.BAMBOO_SLAB, Blocks.BAMBOO_MOSAIC_SLAB,
            Blocks.OAK_FENCE, Blocks.SPRUCE_FENCE, Blocks.BIRCH_FENCE, Blocks.JUNGLE_FENCE,
            Blocks.ACACIA_FENCE, Blocks.DARK_OAK_FENCE, Blocks.MANGROVE_FENCE, Blocks.CHERRY_FENCE,
            Blocks.CRIMSON_FENCE, Blocks.WARPED_FENCE, Blocks.BAMBOO_FENCE));

    /** Troncos y tallos que carbonizan a tierra (misma lista de antes). */
    private static final java.util.Set<Block> WOOD_LOGS = java.util.Set.copyOf(java.util.List.of(
            Blocks.OAK_LOG, Blocks.SPRUCE_LOG, Blocks.BIRCH_LOG, Blocks.JUNGLE_LOG,
            Blocks.ACACIA_LOG, Blocks.DARK_OAK_LOG, Blocks.MANGROVE_LOG, Blocks.CHERRY_LOG,
            Blocks.CRIMSON_STEM, Blocks.WARPED_STEM,
            Blocks.STRIPPED_OAK_LOG, Blocks.STRIPPED_SPRUCE_LOG, Blocks.STRIPPED_BIRCH_LOG,
            Blocks.STRIPPED_JUNGLE_LOG, Blocks.STRIPPED_ACACIA_LOG, Blocks.STRIPPED_DARK_OAK_LOG,
            Blocks.STRIPPED_MANGROVE_LOG, Blocks.STRIPPED_CHERRY_LOG,
            Blocks.STRIPPED_CRIMSON_STEM, Blocks.STRIPPED_WARPED_STEM,
            Blocks.BAMBOO_BLOCK, Blocks.STRIPPED_BAMBOO_BLOCK));

    /** Tablones que carbonizan a tierra (misma lista de antes). */
    private static final java.util.Set<Block> WOOD_PLANKS = java.util.Set.copyOf(java.util.List.of(
            Blocks.OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.BIRCH_PLANKS, Blocks.JUNGLE_PLANKS,
            Blocks.ACACIA_PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.MANGROVE_PLANKS, Blocks.CHERRY_PLANKS,
            Blocks.CRIMSON_PLANKS, Blocks.WARPED_PLANKS));

    /** Piedra que deja escombro (polvo de piedra) al degradarse. */
    private static final java.util.Set<Block> STONE_DEBRIS = java.util.Set.copyOf(java.util.List.of(
            Blocks.STONE, Blocks.COBBLESTONE, Blocks.DEEPSLATE, Blocks.COBBLED_DEEPSLATE,
            Blocks.SANDSTONE, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS,
            Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS));

    /**
     * Desgaste de ESTRUCTURAS por lluvia ácida (el sulfúrico come materia
     * orgánica y deslava la roca con el tiempo). Primero la cadena de
     * suelo (coherente con los charcos), luego la geológica sin registro,
     * luego mampostería y madera vainilla. Null = inmune.
     *
     * <p>Los bloques del mod caen solos a null (no están en el mapa):
     * las máquinas las toca el desgaste, no la lluvia. El vidrio también
     * es inmune (al sulfúrico no le hace nada; solo el fluorhídrico lo
     * come). Las hojas se desintegran (defoliación). Escaleras, losas y
     * vallas de madera pudren como tablones; puertas y trampillas se
     * respetan (son funcionales).</p>
     */
    public static Block structureNext(Block current) {
        Block viaChain = next(current);
        if (viaChain != null) return viaChain;
        Block viaRust = CorrosionRule.next(current);
        if (viaRust != null) return viaRust;
        // Mampostería: ladrillos agrietados y a roca (reentra en cadena).
        if (current == Blocks.STONE_BRICKS) return Blocks.CRACKED_STONE_BRICKS;
        if (current == Blocks.CRACKED_STONE_BRICKS) return Blocks.COBBLESTONE;
        if (current == Blocks.DEEPSLATE_BRICKS) return Blocks.CRACKED_DEEPSLATE_BRICKS;
        if (current == Blocks.CRACKED_DEEPSLATE_BRICKS) return Blocks.COBBLED_DEEPSLATE;
        // Madera: el ácido pela y carboniza hasta tierra (reentra en cadena).
        if (WOOD_LOGS.contains(current) || WOOD_PLANKS.contains(current)) {
            return Blocks.DIRT;
        }
        // Carpintería (escaleras, losas, vallas): pudre igual que el tablón.
        if (WOODWORK.contains(current)) {
            return Blocks.DIRT;
        }
        // Hojas y lana: se deshacen (sin drops: el ácido destruye).
        if (current == Blocks.OAK_LEAVES || current == Blocks.SPRUCE_LEAVES
                || current == Blocks.BIRCH_LEAVES || current == Blocks.JUNGLE_LEAVES
                || current == Blocks.ACACIA_LEAVES || current == Blocks.DARK_OAK_LEAVES
                || current == Blocks.MANGROVE_LEAVES || current == Blocks.CHERRY_LEAVES
                || current == Blocks.AZALEA_LEAVES || current == Blocks.FLOWERING_AZALEA_LEAVES
                || current == Blocks.WHITE_WOOL || current == Blocks.LIGHT_GRAY_WOOL
                || current == Blocks.GRAY_WOOL || current == Blocks.BLACK_WOOL
                || current == Blocks.BROWN_WOOL || current == Blocks.RED_WOOL
                || current == Blocks.ORANGE_WOOL || current == Blocks.YELLOW_WOOL
                || current == Blocks.LIME_WOOL || current == Blocks.GREEN_WOOL
                || current == Blocks.CYAN_WOOL || current == Blocks.LIGHT_BLUE_WOOL
                || current == Blocks.BLUE_WOOL || current == Blocks.PURPLE_WOOL
                || current == Blocks.MAGENTA_WOOL || current == Blocks.PINK_WOOL) {
            return Blocks.AIR;
        }
        return null;
    }

    /**
     * Escombro que deja un bloque al degradarse (10% en cada punto de
     * corrosión): la piedra suelta polvo, la grava pedernal y la madera
     * palos. El resto disuelve sin rastro. Null = sin escombro.
     */
    static net.minecraft.world.item.ItemStack debrisFor(Block current) {
        if (current == Blocks.GRAVEL) {
            return new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FLINT);
        }
        if (WOOD_LOGS.contains(current) || WOOD_PLANKS.contains(current)
                || WOODWORK.contains(current)) {
            return new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK);
        }
        if (STONE_DEBRIS.contains(current) || current == coarseOrNull()) {
            try {
                return new net.minecraft.world.item.ItemStack(
                        com.angel.erosionflow.registry.EFItems.STONE_DUST.get());
            } catch (RuntimeException sinJuego) {
                return null;
            }
        }
        return null;
    }

    /** 10%: suelta el escombro del bloque degradado en su celda. */
    public static void maybeDropDebris(net.minecraft.server.level.ServerLevel level,
            net.minecraft.core.BlockPos pos, Block oldBlock,
            net.minecraft.util.RandomSource random) {
        if (random.nextInt(100) >= 10) return;
        net.minecraft.world.item.ItemStack debris = debrisFor(oldBlock);
        if (debris == null || debris.isEmpty()) return;
        level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level,
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, debris));
    }
}
