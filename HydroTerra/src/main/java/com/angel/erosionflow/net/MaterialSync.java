package com.angel.erosionflow.net;

import net.minecraft.network.FriendlyByteBuf;

import java.util.Objects;

/**
 * Tabla de materiales completa en JSON (servidor → cliente), H1-F4.
 *
 * <p>Solo datos, sin referencias a cliente: esta clase se carga también en
 * servidor dedicado. El cliente la guarda en
 * {@code client.ClientMaterialCache}.</p>
 */
public class MaterialSync {

    /** Límite holgado para la tabla (16–32 materiales ocupan unos pocos KB). */
    public static final int MAX_BYTES = 1 << 20;

    private final String json;

    public MaterialSync(String json) {
        this.json = (json == null || json.isBlank()) ? "{}" : json;
    }

    public MaterialSync(FriendlyByteBuf buf) {
        this.json = buf.readUtf(MAX_BYTES);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(json, MAX_BYTES);
    }

    public String json() {
        return json;
    }

    @Override
    public boolean equals(Object otro) {
        return otro instanceof MaterialSync m && Objects.equals(json, m.json);
    }

    @Override
    public int hashCode() {
        return Objects.hash(json);
    }
}
