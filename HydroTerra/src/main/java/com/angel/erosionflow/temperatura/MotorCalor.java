package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.oxidacion.OxidacionMundo;
import com.angel.erosionflow.oxidacion.OxidacionTermica;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Ticker térmico del mundo (H3-F4): conduce entre los 6 vecinos, radia a
 * distancia corta (radio máximo y saltos configurables) y elimina las
 * entradas al volver al ambiente. Solo recorre el mapa disperso de bloques
 * activos; nunca recorre el mundo ni carga chunks. No simula físicamente
 * todo: es una aproximación simple y limitada por intervalo.
 */
public final class MotorCalor {

    public static final double K_LAVA = 1.7;
    public static final double K_DEFECTO = 1.5;

    private static long msAcumulados;
    private static long pasos;
    private static long msUltimoPaso;
    private static long ultimoTamano;

    public static long msAcumulados() { return msAcumulados; }
    public static long pasosEjecutados() { return pasos; }
    public static long msUltimoPaso() { return msUltimoPaso; }
    public static long ultimoTamano() { return ultimoTamano; }
    public static double msPromedio() { return pasos == 0 ? 0.0 : (double) msAcumulados / pasos; }
    public static void reiniciarMetricas() { msAcumulados = 0; pasos = 0; msUltimoPaso = 0; }

    private MotorCalor() {}

    public static double conductividad(BlockState state) {
        if (state == null) return K_DEFECTO;
        String id = TemperaturaMundo.idBloque(state);
        return Materiales.asociacionDe(id)
                .flatMap(a -> Materiales.tablaActiva().porId(a.materialId()))
                .map(Material::conduccionTermica)
                .orElse(K_DEFECTO);
    }

    public static boolean esLava(BlockState state) {
        if (state == null) return false;
        return state.is(net.minecraft.world.level.block.Blocks.LAVA)
                || state.getFluidState().getType() == net.minecraft.world.level.material.Fluids.LAVA;
    }

    public static boolean relevante(BlockState state) {
        if (state == null || state.isAir()) return false;
        if (!state.getFluidState().isEmpty()) return false;
        String id = TemperaturaMundo.idBloque(state);
        return Materiales.asociacionDe(id).isPresent() || state.hasBlockEntity();
    }

    private static boolean relevante(BlockState state, boolean permitirBE) {
        return relevante(state);
    }

    /** ¿Hay un muro sólido entre los centros de dos bloques? */
    public static boolean muroEntre(ServerLevel sl, BlockPos a, BlockPos b) {
        Vec3 ca = Vec3.atCenterOf(a);
        Vec3 cb = Vec3.atCenterOf(b);
        Vec3 d = cb.subtract(ca);
        int pasosMuestra = Math.max(3, (int) Math.ceil(d.length() * 4));
        for (int i = 1; i < pasosMuestra; i++) {
            double t = i / (double) pasosMuestra;
            BlockPos p = BlockPos.containing(ca.x + d.x * t, ca.y + d.y * t, ca.z + d.z * t);
            if (p.equals(a) || p.equals(b)) continue;
            BlockState st = sl.getBlockState(p);
            if (st.isSolidRender(sl, p)) return true;
        }
        return false;
    }

    public static void tick(ServerLevel sl) {
        long t0 = System.nanoTime();
        long ahora = sl.getGameTime();
        double vel = EFConfig.velocidadTermica();
        TransferenciaTermica.Parametros params = TransferenciaTermica.activos();
        MapaCalor mapa = MapaCalor.get(sl);
        ultimoTamano = mapa.tamano();
        if (mapa.tamano() == 0) {
            registrarMs(t0);
            return;
        }
        Map<Long, Double> base = new HashMap<>();
        Map<Long, BlockPos> posPorClave = new HashMap<>();
        for (BlockPos pos : mapa.posicionesActivas()) {
            if (!sl.isLoaded(pos)) continue;
            MapaCalor.Entrada e = mapa.entradas().get(pos.asLong());
            if (e == null) continue;
            // H3-F20: el agua enfría rápido (tau*0.03) y bloquea la oxidación.
            e.enAgua = OxidacionMundo.bajoAgua(sl, pos);
            double t = MapaCalor.temperaturaActual(e, ahora, vel);
            base.put(pos.asLong(), t);
            posPorClave.put(pos.asLong(), pos);
        }
        if (base.isEmpty()) {
            registrarMs(t0);
            return;
        }
        Map<Long, Double> deltas = new HashMap<>();
        double factorIntervalo = Math.max(0.1, params.intervaloTicks() / 10.0);

        // 1) Conducción a los 6 vecinos directos (y fuentes de lava vecinas)
        for (Map.Entry<Long, Double> ent : base.entrySet()) {
            long key = ent.getKey();
            double tA = ent.getValue();
            BlockPos pos = posPorClave.get(key);
            BlockState stateA = sl.getBlockState(pos);
            double kA = conductividad(stateA);
            for (Direction dir : Direction.values()) {
                BlockPos np = pos.relative(dir);
                if (!sl.isLoaded(np)) continue;
                BlockState ns = sl.getBlockState(np);
                long nk = np.asLong();
                if (esLava(ns)) {
                    double lavaT = TemperaturaLava.temperatura(np.getY());
                    if (lavaT > tA) {
                        double d = TransferenciaTermica.transferencia(lavaT, tA, K_LAVA, kA, factorIntervalo);
                        deltas.merge(key, d, Double::sum);
                    }
                    continue;
                }
                if (base.containsKey(nk)) {
                    if (key < nk) {
                        double tB = base.get(nk);
                        double kB = conductividad(ns);
                        double d = TransferenciaTermica.transferencia(tA, tB, kA, kB, factorIntervalo);
                        // A cede d si tA>tB (d>0); si tA<tB d<0 => B cede a A
                        deltas.merge(key, -d, Double::sum);
                        deltas.merge(nk, d, Double::sum);
                    }
                } else if (relevante(ns) && tA > ModeloTemperatura.AMBIENTE_C + 1.0) {
                    double kB = conductividad(ns);
                    double d = TransferenciaTermica.transferencia(tA, ModeloTemperatura.AMBIENTE_C,
                            kA, kB, factorIntervalo);
                    if (d > 0.08 && tA - d > ModeloTemperatura.AMBIENTE_C + 0.5) {
                        deltas.merge(key, -d, Double::sum);
                        deltas.merge(nk, d, Double::sum);
                    }
                }
            }
        }

        // 2) Radiación a corta distancia entre bloques activos
        int radio = params.radioRadiacion();
        if (radio > 0) {
            for (Map.Entry<Long, Double> ent : base.entrySet()) {
                long key = ent.getKey();
                double tA = ent.getValue();
                if (tA <= ModeloTemperatura.AMBIENTE_C + 1.0) continue;
                BlockPos pos = posPorClave.get(key);
                for (int dx = -radio; dx <= radio; dx++) {
                    for (int dy = -radio; dy <= radio; dy++) {
                        for (int dz = -radio; dz <= radio; dz++) {
                            if (dx == 0 && dy == 0 && dz == 0) continue;
                            double distReal = Math.sqrt(dx * dx + dy * dy + dz * dz);
                            if (distReal > radio + 1e-6) continue;
                            BlockPos np = pos.offset(dx, dy, dz);
                            long nk = np.asLong();
                            if (!base.containsKey(nk) || key >= nk) continue;
                            double tB = base.get(nk);
                            if (Math.abs(tA - tB) <= 1.0) continue;
                            int dist = Math.max(1, (int) Math.round(distReal));
                            boolean muro = muroEntre(sl, pos, np);
                            if (tA > tB) {
                                double d = TransferenciaTermica.transferenciaRadiacion(
                                        tA, tB, dist, muro, radio, params.coeficienteRadiacion(), 1.0);
                                if (d > 0) {
                                    deltas.merge(key, -d, Double::sum);
                                    deltas.merge(nk, d, Double::sum);
                                }
                            } else {
                                double d = TransferenciaTermica.transferenciaRadiacion(
                                        tB, tA, dist, muro, radio, params.coeficienteRadiacion(), 1.0);
                                if (d > 0) {
                                    deltas.merge(nk, -d, Double::sum);
                                    deltas.merge(key, d, Double::sum);
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3) Aplicar y eliminar los que vuelven al ambiente
        boolean cambio = false;
        for (Map.Entry<Long, Double> ent : base.entrySet()) {
            long key = ent.getKey();
            BlockPos pos = posPorClave.get(key);
            double nueva = TransferenciaTermica.limitar(
                    ent.getValue() + deltas.getOrDefault(key, 0.0),
                    ModeloTemperatura.AMBIENTE_C, params.temperaturaMaximaC());
            if (ModeloTemperatura.esAmbiente(nueva)) {
                mapa.eliminarPorClave(key);
                cambio = true;
                continue;
            }
            MapaCalor.Entrada e = mapa.entradas().get(key);
            if (e == null) continue;
            long dtOx = Math.max(0L, ahora - e.tick);
            double tempOx = (ent.getValue() + nueva) * 0.5;
            // H3-F20: oxidación en el mismo paso térmico, solo bloques activos.
            if (tempOx > ModeloTemperatura.AMBIENTE_C + 0.5 && dtOx > 0) {
                BlockState stateOx = sl.getBlockState(pos);
                String matOx = e.materialId == null || e.materialId.isEmpty()
                        ? TemperaturaMundo.materialIdDe(stateOx) : e.materialId;
                if (!matOx.isEmpty()) {
                    OxidacionTermica.paso(sl, pos, matOx, e.masaMb, tempOx, dtOx,
                            OxidacionMundo.expuestoAire(sl, pos), e.enAgua);
                }
            }
            e.tempC = nueva;
            e.tick = ahora;
            cambio = true;
            BlockEntity be = sl.getBlockEntity(pos);
            if (be instanceof TermicaBlockEntity termica) {
                termica.datosTermicos().fijar(nueva, ahora);
            }
            BlockState stateA = sl.getBlockState(pos);
            if (stateA.getBlock() instanceof BloqueTermicoVigilado vigilado) {
                vigilado.alCambiarTemperatura(sl, pos, stateA, ent.getValue(), nueva, ahora);
            }
            // H3-F13: solo se evalúa si la temperatura cambió en un bloque activo.
            if (Math.abs(nueva - ent.getValue()) > 1e-6 && sl.getBlockState(pos).getBlock() == stateA.getBlock()) {
                FundicionMetal.evaluarBloque(sl, pos, stateA, nueva, ahora);
            }
        }
        for (Map.Entry<Long, Double> ent : deltas.entrySet()) {
            long key = ent.getKey();
            if (base.containsKey(key)) continue;
            double acum = ent.getValue();
            if (acum <= ModeloTemperatura.AMBIENTE_C + 0.5) continue;
            BlockPos np = BlockPos.of(key);
            if (!sl.isLoaded(np)) continue;
            BlockState ns = sl.getBlockState(np);
            if (!relevante(ns) || esLava(ns)) continue;
            double nueva = TransferenciaTermica.limitar(acum, ModeloTemperatura.AMBIENTE_C,
                    params.temperaturaMaximaC());
            if (ModeloTemperatura.esAmbiente(nueva)) continue;
            mapa.setTemperaturaSinDirty(np, nueva, ahora,
                    TemperaturaMundo.materialIdDe(ns), TemperaturaMundo.masaDe(ns));
            if (ns.getBlock() instanceof BloqueTermicoVigilado vigilado) {
                vigilado.alCambiarTemperatura(sl, np, ns, ModeloTemperatura.AMBIENTE_C, nueva, ahora);
            }
            if (sl.getBlockState(np).getBlock() == ns.getBlock()) {
                FundicionMetal.evaluarBloque(sl, np, ns, nueva, ahora);
            }
            cambio = true;
        }
        if (cambio) {
            // Eliminar entradas que hayan quedado frías por la vía directa
            mapa.eliminarFrias(ahora, vel);
            mapa.setDirty();
        }
        registrarMs(t0);
    }

    private static void registrarMs(long t0) {
        msUltimoPaso = Math.max(0L, (System.nanoTime() - t0) / 1_000_000L);
        msAcumulados += msUltimoPaso;
        pasos++;
    }
}
