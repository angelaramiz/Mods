package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * BlockEntity del controlador del multibloque de andamio (centro de una
 * cara lateral). Cada 20 ticks (lado servidor) prueba los 2 tamaños
 * (basic half=1, mid half=2) en las 4 orientaciones: el módulo queda a
 * {@code half} bloques hacia dentro desde el controlador. Las 8 esquinas
 * de marco delimitan el área, así el nivel se detecta geométricamente.
 * Si no forma, guarda el MOTIVO del intento con marco (para Jade).
 * El módulo consulta {@code isFormed()} y {@code getTier()}/
 * {@code getSize()} para procesar; el controlador no tiene inventario.
 */
public class ScaffoldControllerBlockEntity extends BlockEntity {
    private boolean formed;
    private int tier;
    /** Módulo central (id de bloque): define el tipo de máquina. */
    private String module;
    /** Tamaño formado: 3 (basic) o 5 (mid). */
    private int size;
    /** Motivo del fallo (solo cuando no forma): lo muestra Jade. */
    private String reason;
    /** Posición del módulo central de la estructura formada (para el panel). */
    private BlockPos modulePos;

    public ScaffoldControllerBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.SCAFFOLD_CONTROLLER.get(), pos, state);
    }

    public boolean isFormed() {
        return formed;
    }

    public int getTier() {
        return tier;
    }

    public String getModule() {
        return module;
    }

    public int getSize() {
        return size;
    }

    public String getReason() {
        return reason;
    }

    public BlockPos getModulePos() {
        return modulePos;
    }

    /**
     * Revalida la estructura (basic y luego mid). El controlador ocupa el
     * centro de UNA cara lateral; el módulo queda a {@code half} bloques
     * hacia dentro en cada orientación probada.
     */
    public void revalidate(Level level, BlockPos controllerPos) {
        // Facings laterales (dx,dz) del controlador hacia fuera.
        int[][] facings = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
        boolean found = false;
        int foundTier = 0;
        String foundModule = null;
        int foundSize = 0;
        BlockPos foundModulePos = null;
        String lastReason = null;
        String framedReason = null;
        outer:
        for (int half : new int[]{1, 2}) {
            int w = 2 * half + 1;
            for (int[] f : facings) {
                BlockPos module = controllerPos.offset(-f[0] * half, 0, -f[1] * half);
                BlockPos corner = module.offset(-half, -1, -half);
                String[][][] grid = readGrid(level, corner, w);
                ScaffoldPattern.Validation v = ScaffoldPattern.validateFramed(grid, half);
                if (v.formed() && ScaffoldPattern.CONTROLLER_ID.equals(
                        grid[1][half + f[1] * half][half + f[0] * half])) {
                    found = true;
                    foundTier = v.tier();
                    foundModule = v.module();
                    foundSize = w;
                    foundModulePos = module;
                    break outer;
                }
                // El intento CON esquinas de marco es el que el jugador
                // construyó: su motivo es el que vale para Jade.
                if (hasFrameCorners(grid, half)) framedReason = v.reason();
                lastReason = v.reason();
            }
        }
        String finalReason = found ? null : (framedReason != null ? framedReason : lastReason);
        BlockPos newModulePos = found ? foundModulePos : null;
        if (found != formed || foundTier != tier || foundSize != size
                || (foundModule == null ? module != null : !foundModule.equals(module))
                || (finalReason == null ? reason != null : !finalReason.equals(reason))
                || !java.util.Objects.equals(newModulePos, modulePos)) {
            formed = found;
            tier = foundTier;
            module = foundModule;
            size = foundSize;
            reason = finalReason;
            modulePos = newModulePos;
            setChanged();
        }
    }

    /** true si la rejilla trae las 8 esquinas de marco (tamaño construido). */
    private static boolean hasFrameCorners(String[][][] grid, int half) {
        int w = 2 * half + 1;
        for (int y : new int[]{0, 2})
            for (int z : new int[]{0, w - 1})
                for (int x : new int[]{0, w - 1})
                    if (!ScaffoldPattern.FRAME_ID.equals(grid[y][z][x])) return false;
        return true;
    }

    private static String[][][] readGrid(Level level, BlockPos corner, int width) {
        String[][][] grid = new String[3][width][width];
        for (int y = 0; y < 3; y++)
            for (int z = 0; z < width; z++)
                for (int x = 0; x < width; x++) {
                    BlockState st = level.getBlockState(corner.offset(x, y, z));
                    grid[y][z][x] = st.isAir()
                            ? ScaffoldPattern.AIR_ID
                            : String.valueOf(ForgeRegistries.BLOCKS.getKey(st.getBlock()));
                }
        return grid;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean("Formed", formed);
        tag.putInt("Tier", tier);
        tag.putInt("Size", size);
        if (module != null) tag.putString("Module", module);
        if (reason != null) tag.putString("Reason", reason);
        if (modulePos != null) tag.putLong("ModulePos", modulePos.asLong());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        formed = tag.getBoolean("Formed");
        tier = tag.getInt("Tier");
        size = tag.getInt("Size");
        module = tag.contains("Module") ? tag.getString("Module") : null;
        reason = tag.contains("Reason") ? tag.getString("Reason") : null;
        modulePos = tag.contains("ModulePos") ? BlockPos.of(tag.getLong("ModulePos")) : null;
    }
}
