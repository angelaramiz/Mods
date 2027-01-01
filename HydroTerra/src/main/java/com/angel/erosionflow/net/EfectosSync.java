package com.angel.erosionflow.net;

import com.angel.erosionflow.atmos.Efectos;
import net.minecraft.network.FriendlyByteBuf;

/** Configuración visual de efectos de contaminación (servidor → cliente, H6-F4). */
public record EfectosSync(boolean maestro, boolean neblina, boolean hojas, boolean lluviaAcida,
                          int umbralBajo, int umbralAlto, float intensidadNeblina,
                          float intensidadHojas) {
    public EfectosSync(FriendlyByteBuf buf) {
        this(buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(),
                buf.readVarInt(), buf.readVarInt(), buf.readFloat(), buf.readFloat());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBoolean(maestro); buf.writeBoolean(neblina);
        buf.writeBoolean(hojas); buf.writeBoolean(lluviaAcida);
        buf.writeVarInt(umbralBajo); buf.writeVarInt(umbralAlto);
        buf.writeFloat(intensidadNeblina); buf.writeFloat(intensidadHojas);
    }

    public static EfectosSync desde(Efectos.Config c) {
        return new EfectosSync(c.maestro(), c.neblina(), c.hojas(), c.lluviaAcida(),
                c.umbralBajo(), c.umbralAlto(),
                (float) c.intensidadNeblina(), (float) c.intensidadHojas());
    }

    public EfectosSync porDefecto() {
        Efectos.Config c = Efectos.Config.POR_DEFECTO;
        return desde(c);
    }
}
