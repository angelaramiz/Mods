package com.angel.erosionflow.oxidacion;

import com.angel.erosionflow.registry.EFItems;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * H3-F20: entrega de ítems de cascarilla/óxido al mundo o como pila.
 * Cada ítem vale 1 mB de metal perdido (contabilidad exacta).
 */
public final class CascarillaItems {

    private CascarillaItems() {}

    public static Item itemPara(String materialId) {
        String id = Oxidacion.cascarillaItemId(materialId);
        if (id.isEmpty()) return null;
        try {
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
            if (item != null && item != net.minecraft.world.item.Items.AIR) return item;
        } catch (RuntimeException | LinkageError sinRegistro) {
            // pruebas aisladas sin registros
        }
        try {
            return switch (id) {
                case "erosionflow:cascarilla_hierro" -> EFItems.CASCARILLA_HIERRO.get();
                case "erosionflow:oxido_cobre" -> EFItems.OXIDO_COBRE.get();
                case "erosionflow:cascarilla_metal" -> EFItems.CASCARILLA_METAL.get();
                default -> null;
            };
        } catch (RuntimeException | LinkageError sinRegistro) {
            return null;
        }
    }

    /** Pila única (máx. 64) de cascarilla; vacía si el metal no genera cascarilla. */
    public static ItemStack crearPila(String materialId, int cantidad) {
        if (cantidad <= 0) return ItemStack.EMPTY;
        Item item = itemPara(materialId);
        if (item == null) return ItemStack.EMPTY;
        return new ItemStack(item, Math.min(64, cantidad));
    }

    /** Suelta {@code cantidad} ítems (1 mB cada uno) agrupados en pilas de 64. */
    public static void soltar(ServerLevel sl, BlockPos pos, String materialId, int cantidad) {
        if (sl == null || pos == null || cantidad <= 0) return;
        Item item = itemPara(materialId);
        if (item == null) return;
        int resto = cantidad;
        while (resto > 0) {
            int n = Math.min(64, resto);
            resto -= n;
            Block.popResource(sl, pos, new ItemStack(item, n));
        }
    }

    /** Suelta desde una posición decimal (items/limpieza en mesa). */
    public static void soltarEn(ServerLevel sl, double x, double y, double z,
                                String materialId, int cantidad) {
        if (sl == null || cantidad <= 0) return;
        Item item = itemPara(materialId);
        if (item == null) return;
        int resto = cantidad;
        while (resto > 0) {
            int n = Math.min(64, resto);
            resto -= n;
            net.minecraft.world.entity.item.ItemEntity ie = new net.minecraft.world.entity.item.ItemEntity(
                    sl, x, y, z, new ItemStack(item, n));
            ie.setDefaultPickUpDelay();
            sl.addFreshEntity(ie);
        }
    }
}
