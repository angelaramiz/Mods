package com.angel.erosionflow.oxidacion;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.MetalParcialBlock;
import com.angel.erosionflow.items.HerramientasCobre;
import com.angel.erosionflow.items.ItemTermico;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.registry.EFItems;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import com.angel.erosionflow.temperatura.TemperaturaMundo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * H3-F20: limpieza de metal oxidado.
 * <ul>
 *   <li>Golpear (clic izquierdo o derecho) un bloque frío o tibio (≤150 °C)
 *   con martillo o herramienta desprende la cascarilla: el bloque vuelve a su
 *   textura limpia y suelta ítems de cascarilla/óxido por la masa perdida.</li>
 *   <li>Los ítems oxidados se limpian en mesa de trabajo con una lima (receta
 *   {@code erosionflow:limpieza}) o en la mano con martillo/lima y el ítem en
 *   la otra mano.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = ErosionFlow.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class OxidacionEventos {

    private OxidacionEventos() {}

    public static boolean esHerramientaLimpieza(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        var item = stack.getItem();
        if (item instanceof ItemTermico t && t.tipo() == ItemTermico.Tipo.MARTILLO) return true;
        if (item instanceof HerramientasCobre.Martillo) return true;
        try {
            if (item == EFItems.LIMA.get()) return true;
        } catch (RuntimeException | LinkageError sinRegistro) {
            // pruebas aisladas sin registro de ítems
        }
        return item instanceof TieredItem;
    }

    public static boolean esMartillo(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        var item = stack.getItem();
        return (item instanceof ItemTermico t && t.tipo() == ItemTermico.Tipo.MARTILLO)
                || item instanceof HerramientasCobre.Martillo;
    }

    private static String materialDeBloque(BlockState state) {
        if (state.getBlock() instanceof MetalParcialBlock p) return p.materialId();
        return TemperaturaMundo.materialIdDe(state);
    }

    private static boolean bloqueOxidable(BlockState state) {
        if (state.getBlock() instanceof MetalParcialBlock) return true;
        String id = TemperaturaMundo.idBloque(state);
        var a = Materiales.asociacionDe(id).orElse(null);
        if (a == null) return false;
        if (a.forma() != com.angel.erosionflow.materiales.FormaMaterial.BLOQUE
                && a.forma() != com.angel.erosionflow.materiales.FormaMaterial.MARCO) return false;
        Material m = Materiales.tablaActiva().porId(a.materialId()).orElse(null);
        return m != null && m.esMetalElaborado();
    }

    /** Intenta limpiar un bloque oxidado; devuelve true si lo limpió. */
    public static boolean intentarLimpiarBloque(ServerLevel sl, BlockPos pos, ServerPlayer player,
                                                ItemStack herramienta, InteractionHand mano) {
        BlockState state = sl.getBlockState(pos);
        if (!bloqueOxidable(state)) return false;
        OxidacionMundo mundo = OxidacionMundo.get(sl);
        OxidacionMundo.Dato dato = mundo.datoCopia(pos);
        if (dato == null || dato.oxidacion <= 0.0) return false;
        long ahora = sl.getGameTime();
        double temp = TemperaturaMundo.getTemperatura(sl, pos, ahora);
        if (temp > ModeloTemperatura.UMBRAL_TIBIO_C) {
            player.displayClientMessage(Component.translatable(
                    "message.erosionflow.limpiar_caliente",
                    ModeloTemperatura.formatearCelsius(temp)), true);
            return true; // consumido: no usar la herramienta como bloque
        }
        int cascarilla = mundo.limpiar(pos);
        String mat = materialDeBloque(state);
        if (cascarilla > 0) CascarillaItems.soltar(sl, pos, mat, cascarilla);
        sl.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                10, 0.3, 0.2, 0.3, 0.04);
        sl.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5,
                5, 0.25, 0.15, 0.25, 0.02);
        sl.playSound(null, pos, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.55F, 1.75F);
        if (!player.getAbilities().instabuild && herramienta != null && !herramienta.isEmpty()) {
            herramienta.hurtAndBreak(1, player,
                    p -> p.broadcastBreakEvent(mano == null ? EquipmentSlot.MAINHAND
                            : (mano == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND
                            : EquipmentSlot.OFFHAND)));
        }
        return true;
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        ItemStack tool = event.getItemStack();
        if (!esHerramientaLimpieza(tool)) return;
        if (intentarLimpiarBloque(sl, event.getPos(), sp, tool, event.getHand())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.CONSUME);
        }
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        ItemStack tool = sp.getMainHandItem();
        if (!esHerramientaLimpieza(tool)) return;
        if (intentarLimpiarBloque(sl, event.getPos(), sp, tool, InteractionHand.MAIN_HAND)) {
            event.setCanceled(true);
            // Refresca el bloque al cliente para que no quede el paso de romper.
            sp.connection.send(new net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket(
                    event.getPos(), sl.getBlockState(event.getPos())));
        }
    }

    /** Limpia un ítem oxidado en la mano usando una herramienta en la otra. */
    private static boolean limpiarItemEnMano(ServerLevel sl, ServerPlayer sp,
                                             ItemStack oxidado, ItemStack herramienta,
                                             InteractionHand manoHerramienta) {
        if (oxidado == null || oxidado.isEmpty() || !OxidacionNbt.tieneOxidacion(oxidado)) return false;
        if (herramienta == null || herramienta.isEmpty() || !esHerramientaLimpieza(herramienta)) return false;
        if (!OxidacionNbt.esOxidable(oxidado, Materiales.tablaActiva())) return false;
        String mat = OxidacionNbt.materialId(oxidado);
        int porUnidad = OxidacionNbt.limpiarItem(oxidado);
        int cascarilla = porUnidad * Math.max(1, oxidado.getCount());
        if (cascarilla > 0) {
            CascarillaItems.soltarEn(sl, sp.getX(), sp.getY() + 0.8, sp.getZ(), mat, cascarilla);
        }
        sl.sendParticles(ParticleTypes.CRIT, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                8, 0.25, 0.25, 0.25, 0.03);
        sl.playSound(null, sp.blockPosition(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS,
                0.45F, 1.85F);
        if (!sp.getAbilities().instabuild) {
            herramienta.hurtAndBreak(1, sp, p -> p.broadcastBreakEvent(
                    manoHerramienta == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND
                            : EquipmentSlot.OFFHAND));
        }
        return true;
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        ItemStack main = sp.getMainHandItem();
        ItemStack off = sp.getOffhandItem();
        boolean hecho = false;
        if (OxidacionNbt.tieneOxidacion(main) && esHerramientaLimpieza(off)) {
            hecho = limpiarItemEnMano(sl, sp, main, off, InteractionHand.OFF_HAND);
        } else if (OxidacionNbt.tieneOxidacion(off) && esHerramientaLimpieza(main)) {
            hecho = limpiarItemEnMano(sl, sp, off, main, InteractionHand.MAIN_HAND);
        }
        if (hecho) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.CONSUME);
        }
    }
}
