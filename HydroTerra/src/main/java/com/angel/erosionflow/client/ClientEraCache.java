package com.angel.erosionflow.client;

import com.angel.erosionflow.edad.Era;

/** Caché cliente de la era sincronizada del jugador local (H18-F1). */
public final class ClientEraCache {
    private static volatile Era era = Era.PIEDRA;

    private ClientEraCache() {}

    public static Era era() {
        return era;
    }

    public static void update(Era nueva) {
        if (nueva != null) era = nueva;
    }
}
