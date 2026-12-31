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
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;

/**
 * BlockEntity del embudo de salida (recogida válida en la base, junto a
 * la tolva vanilla). Buffer de 4 slots con capability por todas las caras;
 * cada 20 ticks empuja su contenido hacia abajo (pipes o inventario).
 * El módulo deposita en él igual que en la tolva.
 */
public class ScaffoldOutputFunnelBlockEntity extends BlockEntity {
    private final ItemStackHandler items = new ItemStackHandler(
            ScaffoldFunnelBlockEntity.SLOTS) {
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

    public ScaffoldOutputFunnelBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.SCAFFOLD_OUTPUT_FUNNEL.get(), pos, state);
    }

    /** Empuja el contenido (todos los slots) al inventario de debajo, si lo acepta. */
    public void pushDown(Level level, BlockPos pos) {
        BlockEntity below = level.getBlockEntity(pos.below());
        if (below == null) return;
        below.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).ifPresent(handler -> {
            for (int i = 0; i < items.getSlots(); i++) {
                ItemStack stack = items.getStackInSlot(i);
                if (stack.isEmpty()) continue;
                ItemStack rest = ItemHandlerHelper.insertItemStacked(handler, stack.copy(), false);
                items.setStackInSlot(i, rest);
            }
        });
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
        ScaffoldFunnelBlockEntity.ensureSlots(items, ScaffoldFunnelBlockEntity.SLOTS);
    }
}
