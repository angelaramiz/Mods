package com.angel.erosionflow.net;

import com.angel.erosionflow.edad.Era;
import net.minecraft.network.FriendlyByteBuf;

import java.util.Objects;

/** Sincronización servidor → cliente de la era del jugador (H18-F1). */
public class EraSync {
    private final String era;

    public EraSync(Era era) {
        this.era = (era == null ? Era.PIEDRA : era).id();
    }

    public EraSync(FriendlyByteBuf buf) {
        this.era = Era.porId(buf.readUtf(32)).id();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(era, 32);
    }

    public Era era() {
        return Era.porId(era);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof EraSync e && Objects.equals(era, e.era);
    }

    @Override
    public int hashCode() {
        return Objects.hash(era);
    }
}
