package com.angel.erosionflow.client;

import com.angel.erosionflow.net.PanelSync;
import net.minecraft.client.Minecraft;

/**
 * Aplica snapshots del panel a la pantalla abierta (solo cliente, nunca
 * referenciar desde código común).
 */
public final class PanelClient {
    private PanelClient() {}

    public static void update(PanelSync msg) {
        if (Minecraft.getInstance().screen instanceof ControllerScreen s
                && s.getMenu().containerId == msg.containerId()) {
            s.refresh(msg.data());
        }
    }
}
