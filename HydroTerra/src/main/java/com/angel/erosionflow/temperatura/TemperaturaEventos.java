package com.angel.erosionflow.temperatura;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.oxidacion.OxidacionNbt;
import com.angel.erosionflow.oxidacion.OxidacionMundo;
import com.angel.erosionflow.oxidacion.OxidacionTermica;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Integración del motor térmico con el mundo (H3-F1):
 * <ul>
 *   <li>enfriamiento rápido en agua de ítems sueltos/en mano, con vapor;</li>
 *   <li>limpieza de NBT de ítems calientes en el inventario del jugador al
 *   volver al ambiente (sin tickear cofres ni ítems fríos);</li>
 *   <li>conservar la temperatura al colocar un bloque desde un ítem caliente
 *   y al romper un bloque caliente;</li>
 *   <li>seguimiento mínimo de ítems térmicos sueltos (item entities), no de
 *       todos los ítems del mundo.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class TemperaturaEventos {

    /** Solo item entities relevantes (con temperatura o material convertible). */
    private static final Set<ServerLevel> PENDIENTE_SYNC_SOLIDO =
            Collections.synchronizedSet(java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>()));
    private static final Map<ServerLevel, Set<ItemEntity>> SUELTOS =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ItemEntity, Boolean> EN_AGUA =
            Collections.synchronizedMap(new WeakHashMap<>());

    private TemperaturaEventos() {}

    private static boolean esRelevante(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (Termica.tieneTemperatura(stack)) return true;
        if (OxidacionNbt.tieneDatos(stack)) return true;
        return Materiales.asociacionDe(Termica.idItem(stack)).isPresent()
                || OxidacionNbt.esOxidable(stack, Materiales.tablaActiva());
    }

    @SubscribeEvent
    public static void onItemJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!(event.getEntity() instanceof ItemEntity ie)) return;
        if (esRelevante(ie.getItem())) {
            SUELTOS.computeIfAbsent(sl, k -> Collections.newSetFromMap(new WeakHashMap<>())).add(ie);
        }
    }

    @SubscribeEvent
    public static void onItemLeave(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!(event.getEntity() instanceof ItemEntity ie)) return;
        Set<ItemEntity> set = SUELTOS.get(sl);
        if (set != null) set.remove(ie);
    }

    @SubscribeEvent
    public static void onChunkUnload(net.minecraftforge.event.level.ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel sl
                && event.getChunk() instanceof net.minecraft.world.level.chunk.LevelChunk lc) {
            MapaCalor.get(sl).descargarChunk(lc.getPos());
            LuzCalorMetal.quitarChunk(sl, lc.getPos());
        }
    }

    @SubscribeEvent
    public static void onChunkLoad(net.minecraftforge.event.level.ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel sl
                && event.getChunk() instanceof net.minecraft.world.level.chunk.LevelChunk lc) {
            MapaCalor.get(sl).cargarChunk(lc.getPos(), sl.getGameTime(), EFConfig.velocidadTermica());
        }
    }

    @SubscribeEvent
    public static void onTickInicio(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        if (!(event.level instanceof ServerLevel sl)) return;
        long ahora = sl.getGameTime();
        ItemFlotanteLava.tick(sl, ahora);
        Set<ItemEntity> set = SUELTOS.get(sl);
        if (set == null || set.isEmpty()) return;
        for (ItemEntity ie : new ArrayList<>(set)) {
            if (!ie.isAlive() || ie.isRemoved()) {
                set.remove(ie);
                continue;
            }
            LavaEventos.procesarItemEnLava(sl, ie, ahora);
            if (!ie.isAlive() || ie.isRemoved() || ItemFlotanteLava.estaAnclado(ie)) {
                set.remove(ie);
            }
        }
    }

    @SubscribeEvent
    public static void onTickNivel(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.level instanceof ServerLevel sl)) return;
        long ahora = sl.getGameTime();
        if (ahora % TransferenciaTermica.activos().intervaloTicks() == 0L) {
            MotorCalor.tick(sl);
        }
        if (ahora % 10L == 0L) {
            LuzCalorMetal.actualizar(sl);
        }
        FundidosActivos.tick(sl, ahora);
        // H3-F14 fix ronda 4: la luz de los sólidos recién formados baja
        // gradualmente acorde con su temperatura (cada tick, solo registradas).
        LuzCalorMetal.actualizarTransicion(sl, ahora);
        // Si algo solidificó, el HeatSync+MetalSync sale en el tick siguiente:
        // así el cliente ya recibió el cambio de bloque (y su caché térmica
        // todavía tiene la temperatura líquida predicha) y no hay fotogramas
        // vacíos ni grises en la costura líquido→sólido.
        boolean enviarPendiente = PENDIENTE_SYNC_SOLIDO.remove(sl);
        if (FundidosActivos.consumirSolidificacion(sl)) {
            PENDIENTE_SYNC_SOLIDO.add(sl);
        }
        // v0.2.2: cambios de pepitas/celdas (derrame, gotas, mezclas) salen en
        // un único snapshot coherente al final del tick, con los datos reales.
        boolean cambioMetal = FundidosActivos.consumirCambio(sl);
        if (enviarPendiente || cambioMetal) {
            if (!sl.players().isEmpty()) SincronizacionCalor.enviar(sl, ahora);
        } else if (ahora % 20L == 0L) {
            SincronizacionCalor.enviar(sl, ahora);
        }
        Set<ItemEntity> set = SUELTOS.get(sl);
        if (set == null || set.isEmpty()) return;
        if (ahora % 5L != 0L) return;
        double vel = EFConfig.velocidadTermica();
        List<ItemEntity> copia = new ArrayList<>(set);
        for (ItemEntity ie : copia) {
            if (!ie.isAlive() || ie.isRemoved()) {
                set.remove(ie);
                continue;
            }
            ItemStack stack = ie.getItem();
            if (!Termica.tieneTemperatura(stack)) continue;
            CompoundTag tag = stack.getTag();
            double t0 = tag.getDouble(DatosTermicos.TAG_TEMP);
            long tick = tag.getLong(DatosTermicos.TAG_TICK);
            long dt = Math.max(0L, ahora - tick);
            boolean agua = ie.isInWater() || ie.isInWaterRainOrBubble();
            boolean estabaEnAgua = Boolean.TRUE.equals(EN_AGUA.get(ie));
            if (agua) EN_AGUA.put(ie, Boolean.TRUE); else EN_AGUA.remove(ie);
            if (agua && !estabaEnAgua) {
                // Temple del acero (H3-F8): solo al entrar en agua dentro de 800–900 °C
                String matId = Materiales.asociacionDe(Termica.idItem(stack))
                        .map(a -> a.materialId()).orElse("");
                if (TratamientoAcero.esAcero(matId)) {
                    double tempEntrada = Termica.leerTemperaturaItem(stack, ahora, vel);
                    var tr = TratamientoAcero.leer(stack);
                    var nuevo = TratamientoAcero.templar(matId, tempEntrada, tr);
                    if (nuevo != tr) TratamientoAcero.escribir(stack, nuevo);
                }
            }
            double tau = ModeloTemperatura.tauTicksObjeto(Termica.idItem(stack),
                    Materiales.tablaActiva(), vel);
            if (agua) tau *= ModeloTemperatura.FACTOR_TAU_AGUA;
            double t = ModeloTemperatura.enfriar(t0, ModeloTemperatura.AMBIENTE_C, dt, tau);
            // H3-F20: el metal caliente expuesto al aire acumula oxidación; bajo agua no.
            if (OxidacionNbt.esOxidable(stack, Materiales.tablaActiva())) {
                Material matOx = ModeloTemperatura.materialDeObjeto(Termica.idItem(stack),
                        Materiales.tablaActiva());
                OxidacionNbt.avanzarItem(stack, matOx, (t0 + t) * 0.5, dt / 20.0,
                        !agua, agua, OxidacionTermica.perdidaMaxima());
            }
            Termica.escribirTemperaturaItem(stack, t, ahora);
            if (agua && t0 > ModeloTemperatura.AMBIENTE_C + 1.0) {
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD,
                        ie.getX(), ie.getY() + 0.15, ie.getZ(), 3, 0.16, 0.12, 0.16, 0.015);
                if (ahora % 20L == 0L) {
                    sl.playSound(null, ie.blockPosition(),
                            net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH,
                            net.minecraft.sounds.SoundSource.BLOCKS, 0.35F, 1.4F);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onTickJugador(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayer player)) return;
        ServerLevel sl = player.serverLevel();
        long ahora = sl.getGameTime();
        double vel = EFConfig.velocidadTermica();

        // Mano en agua: enfriado rápido + vapor (solo si hay ítem caliente).
        if (ahora % 5L == 0L && (player.isInWater() || player.isInWaterRainOrBubble())) {
            for (ItemStack stack : new ItemStack[]{player.getMainHandItem(), player.getOffhandItem()}) {
                if (stack.isEmpty() || !Termica.tieneTemperatura(stack)) continue;
                CompoundTag tag = stack.getTag();
                double t0 = tag.getDouble(DatosTermicos.TAG_TEMP);
                long tick = tag.getLong(DatosTermicos.TAG_TICK);
                long dt = Math.max(0L, ahora - tick);
                double tau = ModeloTemperatura.tauTicksObjeto(Termica.idItem(stack),
                        Materiales.tablaActiva(), vel) * ModeloTemperatura.FACTOR_TAU_AGUA;
                double t = ModeloTemperatura.enfriar(t0, ModeloTemperatura.AMBIENTE_C, dt, tau);
                Termica.escribirTemperaturaItem(stack, t, ahora);
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD,
                        player.getX(), player.getEyeY() - 0.2, player.getZ(),
                        3, 0.25, 0.2, 0.25, 0.02);
            }
        }

        // Limpieza/actualización periódica de ítems calientes en el inventario
        // del jugador (no en cofres ni ítems fríos: sin tick por ítem).
        if (ahora % 20L != 0L) return;
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty() && Termica.tieneTemperatura(stack)) {
                double tInv = Termica.actualizarTemperaturaItem(stack, ahora, vel);
                oxidarItemEnMano(stack, tInv, 1.0, player);
            }
        }
        for (ItemStack stack : player.getInventory().armor) {
            if (!stack.isEmpty() && Termica.tieneTemperatura(stack)) {
                Termica.actualizarTemperaturaItem(stack, ahora, vel);
            }
        }
        if (Termica.tieneTemperatura(player.getOffhandItem())) {
            double tOff = Termica.actualizarTemperaturaItem(player.getOffhandItem(), ahora, vel);
            oxidarItemEnMano(player.getOffhandItem(), tOff, 1.0, player);
        }
        // Quemadura de ítems calientes en las manos y protección (H3-F8)
        ItemStack guantes = null;
        for (ItemStack st : player.getInventory().items) {
            if (!st.isEmpty() && st.is(com.angel.erosionflow.registry.EFItems.GLOVES.get())) {
                guantes = st; break;
            }
        }
        if (guantes == null && player.getOffhandItem().is(com.angel.erosionflow.registry.EFItems.GLOVES.get())) {
            guantes = player.getOffhandItem();
        }
        for (int mano = 0; mano < 2; mano++) {
            ItemStack enMano = mano == 0 ? player.getMainHandItem() : player.getOffhandItem();
            if (enMano.isEmpty()) continue;
            double temp = Termica.leerTemperaturaItem(enMano, ahora, vel);
            if (temp <= ModeloTemperatura.SEGURO_C) continue;
            ItemStack otra = mano == 0 ? player.getOffhandItem() : player.getMainHandItem();
            boolean tenazas = otra.is(com.angel.erosionflow.registry.EFItems.TONGS.get());
            String matId = Materiales.asociacionDe(Termica.idItem(enMano))
                    .map(a -> a.materialId()).orElse("");
            Material mat = matId.isEmpty() ? null : Materiales.tablaActiva().porId(matId).orElse(null);
            if (player.isCreative() || player.isSpectator()) continue;
            double danio = ProteccionCalor.danioManoPorSegundo(temp, mat, tenazas, guantes != null, false);
            if (danio > 0) {
                player.hurt(sl.damageSources().onFire(), (float) danio);
            } else if (tenazas && !otra.isEmpty()) {
                final EquipmentSlot ranuraProteccion = mano == 0 ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND;
                otra.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(ranuraProteccion));
            } else if (guantes != null && !guantes.isEmpty()) {
                guantes.hurtAndBreak(1, player, p -> {});
            }
        }
    }

    /** H3-F20: oxidación de un ítem caliente en el inventario (1 s por paso). */
    private static void oxidarItemEnMano(ItemStack stack, double temp, double dtSeg,
                                         ServerPlayer player) {
        if (stack.isEmpty() || temp <= ModeloTemperatura.AMBIENTE_C + 0.5) return;
        if (!OxidacionNbt.esOxidable(stack, Materiales.tablaActiva())) return;
        boolean agua = player.isInWater() || player.isInWaterRainOrBubble();
        Material mat = ModeloTemperatura.materialDeObjeto(Termica.idItem(stack),
                Materiales.tablaActiva());
        OxidacionNbt.avanzarItem(stack, mat, temp, dtSeg, !agua, agua,
                OxidacionTermica.perdidaMaxima());
    }

    @SubscribeEvent
    public static void onColocarBloque(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!(event.getEntity() instanceof net.minecraft.world.entity.player.Player player)) return;
        BlockState colocada = event.getPlacedBlock();
        if (colocada == null) colocada = sl.getBlockState(event.getPos());
        Block bloque = colocada.getBlock();
        ItemStack usado = null;
        for (ItemStack stack : new ItemStack[]{player.getMainHandItem(), player.getOffhandItem()}) {
            if (!stack.isEmpty() && stack.getItem() instanceof BlockItem bi
                    && bi.getBlock() == bloque
                    && (Termica.tieneTemperatura(stack) || OxidacionNbt.tieneDatos(stack))) {
                usado = stack;
                break;
            }
        }
        if (usado == null) return;
        long ahora = sl.getGameTime();
        double temp = Termica.leerTemperaturaItem(usado, ahora, EFConfig.velocidadTermica());
        if (!ModeloTemperatura.esAmbiente(temp)) {
            TemperaturaMundo.setTemperatura(sl, event.getPos(), temp, ahora);
        }
        if (OxidacionNbt.tieneDatos(usado)) {
            OxidacionMundo.Dato d = OxidacionNbt.aDato(usado);
            OxidacionMundo.get(sl).fijar(event.getPos(), d.oxidacion, d.perdidaMb, d.perdidaBaseMb);
        }
    }

    @SubscribeEvent
    public static void onRomperBloque(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        long ahora = sl.getGameTime();
        BlockPos pos = event.getPos();
        double temp = TemperaturaMundo.getTemperatura(sl, pos, ahora);
        OxidacionMundo.Dato oxDato = OxidacionMundo.get(sl).datoCopia(pos);
        boolean oxidado = oxDato != null && (oxDato.oxidacion > 0.0 || oxDato.perdidaMb > 0);
        if (ModeloTemperatura.esAmbiente(temp) && !oxidado) return; // bloques fríos limpios: vainilla intacto
        BlockState state = event.getState();
        BlockEntity be = sl.getBlockEntity(pos);
        net.minecraft.world.entity.player.Player player = event.getPlayer();
        ItemStack tool = player.getMainHandItem();
        List<ItemStack> drops = Block.getDrops(state, sl, pos, be, player, tool);
        event.setCanceled(true);
        sl.removeBlock(pos, false);
        MapaCalor.get(sl).eliminar(pos);
        OxidacionMundo.get(sl).eliminar(pos);
        sl.levelEvent(2001, pos, Block.getId(state));
        double vel = EFConfig.velocidadTermica();
        for (ItemStack drop : drops) {
            if (drop.isEmpty()) continue;
            ItemStack copia = drop.copy();
            if (!ModeloTemperatura.esAmbiente(temp)) {
                Termica.escribirTemperaturaItem(copia, temp, ahora);
            }
            if (oxidado) OxidacionNbt.fijarDesdeDato(copia, oxDato);
            ItemEntity ie = new ItemEntity(sl, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, copia);
            ie.setDefaultPickUpDelay();
            sl.addFreshEntity(ie);
        }
        if (!player.isCreative() && !tool.isEmpty()) {
            tool.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(EquipmentSlot.MAINHAND));
        }
        if (!player.isCreative()) {
            // pequeña experiencia equivalente al bloque roto
            int xp = state.getExpDrop(sl, sl.random, pos, 0, 0);
            if (xp > 0) state.getBlock().popExperience(sl, pos, xp);
        }
    }
}
