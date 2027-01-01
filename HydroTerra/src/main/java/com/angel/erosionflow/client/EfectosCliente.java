package com.angel.erosionflow.client;

import com.angel.erosionflow.atmos.Efectos;
import com.angel.erosionflow.net.EfectosSync;

/** Copia cliente de la configuración de efectos (llega del servidor, H6-F4). */
public final class EfectosCliente {
    private EfectosCliente() {}

    private static volatile EfectosSync ACTUAL = new EfectosSync(true, true, true, true,
            400, 1800, 1.0f, 1.0f);

    public static void update(EfectosSync msg) {
        if (msg != null) ACTUAL = msg;
    }

    public static Efectos.Config config() {
        EfectosSync s = ACTUAL;
        return new Efectos.Config(s.maestro(), s.neblina(), s.hojas(), s.lluviaAcida(),
                true, true, true, true, true,
                s.umbralBajo(), s.umbralAlto(), s.intensidadNeblina(), s.intensidadHojas(),
                1.0, 100, 2, 0.35, 1.0).saneada();
    }
}
