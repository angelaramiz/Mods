package com.angel.erosionflow.items;

import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.registry.EFItems;
import com.angel.erosionflow.temperatura.PepitasFlujo;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pepita de metal (H3-F13 adenda): la celda de flujo no-fuente que solidifica
 * suelta pepitas equivalentes a su nivel. Conserva el material en NBT
 * ({@code MaterialId}), igual que {@link ItemGotaFundida}; cada pepita vale
 * 16 mB. La textura es gris neutro y se tiñe por material en el cliente.
 */
public class ItemPepitaMetal extends Item {
    public static final String TAG_MATERIAL = "MaterialId";

    /** Colores metálicos reconocibles por material (0xRRGGBB). */
    private static final Map<String, Integer> COLORES = Map.ofEntries(
            Map.entry("copper", 0xD97A45),
            Map.entry("tin", 0xB8C2C8),
            Map.entry("lead", 0x7D8896),
            Map.entry("zinc", 0xA9B7C2),
            Map.entry("silver", 0xDCE4EC),
            Map.entry("gold", 0xF2C94C),
            Map.entry("iron", 0xC9CFD6),
            Map.entry("aluminum", 0xD0D8DE),
            Map.entry("bronze", 0xC98A4B),
            Map.entry("brass", 0xD9B24C),
            Map.entry("steel", 0x8E9BA8),
            Map.entry("pig_iron", 0x9C6B55)
    );

    public ItemPepitaMetal(Properties props) {
        super(props);
    }

    /** Cantidad de pepitas acotada a una pila válida (1–64). */
    public static int cantidadPepitas(int pepitas) {
        return Math.max(1, Math.min(64, pepitas));
    }

    /** Escribe el material en el NBT de una pila ya creada. */
    public static ItemStack etiquetar(ItemStack stack, String materialId) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString(TAG_MATERIAL, materialId == null ? "" : materialId);
        return stack;
    }

    /** Crea una pila de N pepitas del material dado (N se acota a 1–64). */
    public static ItemStack crear(String materialId, int pepitas) {
        Item item;
        try {
            item = EFItems.METAL_NUGGET.get();
        } catch (RuntimeException | LinkageError sinRegistro) {
            item = null;
        }
        if (item == null) item = net.minecraft.world.item.Items.STONE; // sólo en pruebas aisladas sin registro
        return crearCon(item, materialId, pepitas);
    }

    /** Variante con ítem explícito (pruebas unitarias sin registro Forge). */
    public static ItemStack crearCon(Item item, String materialId, int pepitas) {
        return etiquetar(new ItemStack(item, cantidadPepitas(pepitas)), materialId);
    }

    /** Material leído del NBT sin exigir el tipo de ítem. */
    public static String materialEtiqueta(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasTag()) return "";
        return stack.getTag().getString(TAG_MATERIAL);
    }

    public static String material(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof ItemPepitaMetal)) return "";
        return materialEtiqueta(stack);
    }

    /** Color de tinte del material (0xRRGGBB); gris neutro si es desconocido. */
    public static int color(String materialId) {
        if (materialId == null) return 0xD0D0D0;
        Integer c = COLORES.get(materialId);
        return c == null ? 0xD0D0D0 : c;
    }

    /** Handle de ItemColors: tinte completo (tintIndex 0). */
    public static int colorItem(ItemStack stack, int tintIndex) {
        if (tintIndex != 0 || stack == null || stack.isEmpty()) return -1;
        String mat = material(stack);
        if (mat.isEmpty()) mat = materialEtiqueta(stack);
        return 0xFF000000 | color(mat);
    }

    private static String nombreMaterial(String materialId) {
        try {
            Material m = Materiales.tablaActiva().porId(materialId).orElse(null);
            if (m != null && m.nombre() != null && !m.nombre().isBlank()) return m.nombre();
        } catch (RuntimeException ignored) {
            // tabla aún no cargada: se usa el id como respaldo
        }
        return materialId;
    }

    @Override
    public Component getName(ItemStack stack) {
        String mat = material(stack);
        if (!mat.isEmpty()) {
            return Component.translatable("item.erosionflow.metal_nugget.named",
                    nombreMaterial(mat).toLowerCase(Locale.ROOT));
        }
        return super.getName(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip,
                                TooltipFlag flag) {
        String mat = material(stack);
        if (!mat.isEmpty()) {
            tooltip.add(Component.literal(nombreMaterial(mat) + " · "
                    + (int) PepitasFlujo.MB_POR_PEPITA + " mB (1 pepita)")
                    .withStyle(ChatFormatting.GOLD));
        }
    }
}
