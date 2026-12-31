package com.angel.erosionflow.net;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Snapshot del panel del controlador (servidor → cliente).
 *
 * <p>Solo datos, sin referencias a cliente: esta clase se carga también en
 * servidor dedicado.</p>
 */
public class PanelSync {
    private final int containerId;
    private final CompoundTag data;

    public PanelSync(int containerId, CompoundTag data) {
        this.containerId = containerId;
        this.data = data.copy();
    }

    public PanelSync(FriendlyByteBuf buf) {
        this.containerId = buf.readVarInt();
        CompoundTag tag = buf.readNbt();
        this.data = tag == null ? new CompoundTag() : tag;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(containerId);
        buf.writeNbt(data);
    }

    public int containerId() {
        return containerId;
    }

    public CompoundTag data() {
        return data;
    }
}
