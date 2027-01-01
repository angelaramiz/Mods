package com.angel.erosionflow.temperatura;

import net.minecraft.core.BlockPos;
import net.minecraftforge.eventbus.api.Event;

/**
 * Evento de ciclo de calor para el mantenimiento de revestimientos (H19):
 * se publica cuando un revestimiento refractario supera su temperatura de
 * uso. H3-F3 solo deja el evento y el aviso; el desgaste completo es H19.
 */
public class EventoCicloCalor extends Event {
    private final BlockPos pos;
    private final Aislamiento.Nivel nivel;
    private final double temperaturaC;
    private final int ciclos;

    public EventoCicloCalor(BlockPos pos, Aislamiento.Nivel nivel, double temperaturaC, int ciclos) {
        this.pos = pos;
        this.nivel = nivel;
        this.temperaturaC = temperaturaC;
        this.ciclos = ciclos;
    }

    public BlockPos pos() {
        return pos;
    }

    public Aislamiento.Nivel nivel() {
        return nivel;
    }

    public double temperaturaC() {
        return temperaturaC;
    }

    public int ciclos() {
        return ciclos;
    }
}
