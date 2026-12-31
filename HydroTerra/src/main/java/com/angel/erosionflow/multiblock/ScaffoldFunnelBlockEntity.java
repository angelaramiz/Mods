package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.registry.EFBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;

/**
 * BlockEntity del embudo de entrada (centro del nivel superior).
 * Buffer de 4 slots con capability ITEM_HANDLER por todas las caras
 * (las pipes meten/sacan de él) + cada 20 ticks tira 1 ítem del
 * inventario de arriba. El módulo consume de este buffer con prioridad
 * sobre las entidades lanzadas.
 */
public class ScaffoldFunnelBlockEntity extends BlockEntity {
    static final int SLOTS = 4;

    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private LazyOptional<IItemHandler> handler = LazyOptional.of(() -> items);

    /** Recrea la capability tras descargas/recargas (Forge no la revive sola). */
    @Override
    public void reviveCaps() {
        super.reviveCaps();
        handler = LazyOptional.of(() -> items);
    }

    public ScaffoldFunnelBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.SCAFFOLD_FUNNEL.get(), pos, state);
    }

    public ItemStack peekBuffer() {
        return peekFirstNonEmpty(items);
    }

    /** Saca hasta n del buffer, en orden de slots (lo usa el módulo). */
    public ItemStack consumeBuffer(int n) {
        return consumeAcross(items, n);
    }

    /**
     * Come 1 lingote de hierro/cobre si hay (reparación del desgaste).
     * Nunca es input de receta salvo las láminas (que piden 2).
     */
    public boolean consumeRepairIngot() {
        for (int i = 0; i < items.getSlots(); i++) {
            ItemStack s = items.getStackInSlot(i);
            if (!s.isEmpty() && (s.is(net.minecraft.world.item.Items.IRON_INGOT)
                    || s.is(net.minecraft.world.item.Items.COPPER_INGOT))) {
                s.shrink(1);
                items.setStackInSlot(i, s);
                return true;
            }
        }
        return false;
    }

    /** Primer slot no vacío, o EMPTY. Puro. */
    static ItemStack peekFirstNonEmpty(ItemStackHandler handler) {
        for (int i = 0; i < handler.getSlots(); i++) {
            ItemStack stack = handler.getStackInSlot(i);
            if (!stack.isEmpty()) return stack;
        }
        return ItemStack.EMPTY;
    }

    /** Saca hasta n repartido en orden de slots. Devuelve lo sacado. Puro. */
    static ItemStack consumeAcross(ItemStackHandler handler, int n) {
        ItemStack taken = ItemStack.EMPTY;
        int remaining = n;
        for (int i = 0; i < handler.getSlots() && remaining > 0; i++) {
            ItemStack got = handler.extractItem(i, remaining, false);
            if (got.isEmpty()) continue;
            if (taken.isEmpty()) taken = got.copy();
            else if (ItemStack.isSameItemSameTags(taken, got)) taken.grow(got.getCount());
            else break; // distinto ítem: no mezclar (el módulo pide de 1 en 1)
            remaining -= got.getCount();
        }
        return taken;
    }

    /** Mete la pila repartida en orden de slots. Devuelve lo que no cupo. Puro. */
    static ItemStack insertInto(ItemStackHandler handler, ItemStack stack) {
        ItemStack rest = stack.copy();
        for (int i = 0; i < handler.getSlots() && !rest.isEmpty(); i++) {
            rest = handler.insertItem(i, rest, false);
        }
        return rest;
    }

    /** Tira 1 ítem del inventario de arriba si cabe en el buffer. */
    public void pullFromAbove(Level level, BlockPos pos) {
        BlockEntity above = level.getBlockEntity(pos.above());
        if (above == null) return;
        above.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.DOWN).ifPresent(source -> {
            int slot = findPullSlot(source, items);
            if (slot < 0) return;
            ItemStack taken = source.extractItem(slot, 1, false);
            if (!taken.isEmpty()) insertInto(items, taken);
        });
    }

    /**
     * Primer slot de la fuente del que cabe 1 ítem en el destino, o -1.
     * Puro (sin mundo): testeable con ItemStackHandlers de mentira.
     */
    static int findPullSlot(IItemHandler source, ItemStackHandler dest) {
        boolean hasEmpty = false;
        for (int d = 0; d < dest.getSlots(); d++) {
            if (dest.getStackInSlot(d).isEmpty()) {
                hasEmpty = true;
                break;
            }
        }
        for (int i = 0; i < source.getSlots(); i++) {
            ItemStack sim = source.extractItem(i, 1, true);
            if (sim.isEmpty()) continue;
            if (hasEmpty) return i;
            for (int d = 0; d < dest.getSlots(); d++) {
                ItemStack buf = dest.getStackInSlot(d);
                if (ItemStack.isSameItemSameTags(buf, sim)
                        && buf.getCount() < buf.getMaxStackSize()) return i;
            }
        }
        return -1;
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) return handler.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        handler.invalidate();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Items", items.serializeNBT());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        items.deserializeNBT(tag.getCompound("Items"));
        ensureSlots(items, SLOTS);
    }

    /**
     * Mundos viejos guardaron el tamaño en el NBT (2 slots): al ampliar se
     * conserva el contenido (setSize parte de cero). Puro el bucle.
     */
    static void ensureSlots(net.minecraftforge.items.ItemStackHandler handler, int size) {
        if (handler.getSlots() >= size) return;
        java.util.List<ItemStack> keep = new java.util.ArrayList<>();
        for (int i = 0; i < handler.getSlots(); i++) {
            if (!handler.getStackInSlot(i).isEmpty()) keep.add(handler.getStackInSlot(i).copy());
        }
        handler.setSize(size);
        for (int i = 0; i < keep.size() && i < handler.getSlots(); i++) {
            handler.setStackInSlot(i, keep.get(i));
        }
    }
}
