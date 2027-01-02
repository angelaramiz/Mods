package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.blocks.CanalColadaBlock;
import com.angel.erosionflow.blocks.MoldBlock;
import com.angel.erosionflow.canales.CanalColadaDatos;
import com.angel.erosionflow.canales.CanalColadaLogica;
import com.angel.erosionflow.canales.CanalColadaRed;
import com.angel.erosionflow.canales.FlujoCanales;
import com.angel.erosionflow.cobre.EstadoAcero;
import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.items.CucharonColada;
import com.angel.erosionflow.items.ItemGotaFundida;
import com.angel.erosionflow.registry.EFBlockEntities;
import com.angel.erosionflow.temperatura.CrisolLogica;
import com.angel.erosionflow.temperatura.MetalPepitas;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/**
 * BlockEntity de un canal de colada (H3-F11). Guarda el nivel de metal en mB
 * solo mientras hay metal o tapón; un canal vacío no conserva datos activos
 * ni entra en el registro de procesamiento ({@link CanalColadaRed}). El
 * metal se enfría con el motor de H3 (tau propio del canal) y al solidificar
 * forma un tapón recuperable.
 */
public class CanalColadaBlockEntity extends BlockEntity implements com.angel.erosionflow.cobre.DestinoFundido {
    private final CanalColadaDatos datos = new CanalColadaDatos();
    private long ultimoPaso;

    public CanalColadaBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.CASTING_CHANNEL.get(), pos, state);
    }

    public CanalColadaDatos datos() { return datos; }
    public String material() { return datos.material(); }
    public int pepitas() { return datos.pepitas(); }
    public double mb() { return datos.mb(); }
    public double tempC() { return datos.tempC(); }
    public boolean tapon() { return datos.tapon(); }
    public String estadoAcero() { return datos.estadoAcero(); }
    public boolean tieneMetal() { return datos.tieneMetalLiquido(); }

    private static double velocidad() {
        try {
            return EFConfig.velocidadTermica();
        } catch (RuntimeException | LinkageError sinConfig) {
            return 1.0;
        }
    }

    @Override
    public double espacioPara(String materialNuevo) {
        if (datos.tapon()) return 0;
        return MetalPepitas.mb(CanalColadaLogica.espacioParaPepitas(
                datos.material(), datos.pepitas(), materialNuevo));
    }

    /** Recibe metal de una salida (válvula, cucharón, otra fuente) conservando mB. */
    @Override
    public double recibirFundido(String materialNuevo, double mbNuevo, double tempNuevo,
                                 String estadoNuevo, long ahora) {
        return MetalPepitas.mb(recibirFundidoPepitas(materialNuevo,
                MetalPepitas.mbFloorAPepitas(mbNuevo), tempNuevo, estadoNuevo, ahora));
    }

    /** H3-F18: recepción en pepitas enteras; devuelve las pepitas aceptadas. */
    public int recibirFundidoPepitas(String materialNuevo, int pepitasNuevas, double tempNuevo,
                                     String estadoNuevo, long ahora) {
        if (datos.tapon()) return 0;
        CanalColadaLogica.Recepcion r = CanalColadaLogica.recibirPepitas(
                datos.material(), datos.pepitas(), datos.tempC(), materialNuevo, pepitasNuevas, tempNuevo);
        if (!r.aceptada()) return 0;
        datos.fijarPepitas(materialNuevo, r.pepitasTotal(), r.tempC(), estadoNuevo == null ? "" : estadoNuevo);
        ultimoPaso = ahora;
        ServerLevel sl = nivel();
        if (sl != null) {
            if (datos.tieneMetalLiquido()) CanalColadaRed.registrar(sl, getBlockPos());
            setChanged();
            sync(sl);
        } else {
            setChanged();
        }
        return r.pepitasAceptadas();
    }

    private ServerLevel nivel() {
        return level instanceof ServerLevel sl ? sl : null;
    }

    /** Un paso de flujo (llamado por {@link CanalColadaRed} solo para canales activos). */
    public void paso(ServerLevel sl, long ahora) {
        if (!datos.tieneMetalLiquido()) {
            CanalColadaRed.quitar(sl, getBlockPos());
            return;
        }
        long dt = ultimoPaso <= 0 ? CanalColadaLogica.intervaloTicks() : ahora - ultimoPaso;
        dt = Math.max(1, Math.min(400, dt));
        ultimoPaso = ahora;
        double t = CanalColadaLogica.enfriar(datos.tempC(), (int) dt, velocidad());
        boolean cambio = false;
        if (Math.abs(t - datos.tempC()) > 0.01) {
            datos.fijarTemperatura(t);
            cambio = true;
        }
        if (CanalColadaLogica.solidifica(datos.material(), t)) {
            solidificar(sl);
            return;
        }
        BlockState estado = sl.getBlockState(getBlockPos());
        Direction facing = estado.hasProperty(CanalColadaBlock.FACING)
                ? estado.getValue(CanalColadaBlock.FACING) : Direction.NORTH;
        FlujoCanales.Celda origen = datos.aCelda();
        FlujoCanales.Paso p = FlujoCanales.paso(new RedMundo(sl), getBlockPos(), facing,
                CanalColadaLogica.caudalPepitas(), ahora, origen);
        if (p.movido()) cambio = true;
        if (!datos.tieneMetalLiquido()) CanalColadaRed.quitar(sl, getBlockPos());
        if (cambio) {
            setChanged();
            sync(sl);
        }
    }

    private void solidificar(ServerLevel sl) {
        datos.solidificar();
        CanalColadaRed.quitar(sl, getBlockPos());
        BlockState st = sl.getBlockState(getBlockPos());
        if (st.getBlock() instanceof CanalColadaBlock && !st.getValue(CanalColadaBlock.TAPON)) {
            sl.setBlock(getBlockPos(), st.setValue(CanalColadaBlock.TAPON, true), Block.UPDATE_ALL);
        }
        setChanged();
        sync(sl);
        BlockPos p = getBlockPos();
        sl.sendParticles(ParticleTypes.SMOKE, p.getX() + 0.5, p.getY() + 0.55, p.getZ() + 0.5,
                6, 0.25, 0.1, 0.25, 0.01);
        sl.playSound(null, p, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 0.9F);
    }

    /** Aplica una celda de canal ya calculada por el flujo puro. */
    public void aplicarCelda(FlujoCanales.Celda c) {
        if (c == null || !FlujoCanales.CANAL.equals(c.tipo)) return;
        ServerLevel sl = nivel();
        if (!c.tieneMetal()) {
            datos.limpiar();
            if (sl != null) {
                CanalColadaRed.quitar(sl, getBlockPos());
                setChanged();
                sync(sl);
            } else {
                setChanged();
            }
            return;
        }
        datos.desdeCelda(c);
        ultimoPaso = sl != null ? sl.getGameTime() : ultimoPaso;
        if (sl != null) {
            if (datos.tieneMetalLiquido()) CanalColadaRed.registrar(sl, getBlockPos());
            setChanged();
            sync(sl);
        } else {
            setChanged();
        }
    }

    /** Retira el tapón solidificado y devuelve el metal recuperado sin perderlo. */
    public boolean retirarTapon(ServerLevel sl, BlockPos pos, Player player) {
        if (!datos.tieneDatosActivos() || !datos.tapon()) return false;
        String mat = datos.material();
        int pepitas = datos.pepitas();
        double temp = datos.tempC();
        String estado = datos.estadoAcero();
        List<ItemStack> piezas = crearPiezas(mat, pepitas, temp, estado, sl.getGameTime());
        for (ItemStack stack : piezas) {
            if (stack.isEmpty()) continue;
            if (player == null || !player.getInventory().add(stack)) {
                ItemEntity it = new ItemEntity(sl, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, stack);
                it.setDefaultPickUpDelay();
                sl.addFreshEntity(it);
            }
        }
        datos.limpiar();
        CanalColadaRed.quitar(sl, pos);
        BlockState st = sl.getBlockState(pos);
        if (st.getBlock() instanceof CanalColadaBlock && st.getValue(CanalColadaBlock.TAPON)) {
            sl.setBlock(pos, st.setValue(CanalColadaBlock.TAPON, false), Block.UPDATE_ALL);
        }
        setChanged();
        sync(sl);
        sl.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5,
                10, 0.25, 0.15, 0.25, 0.05);
        sl.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7F, 0.8F);
        if (player != null) {
            player.displayClientMessage(Component.translatable("mensaje.erosionflow.canal_tapon_retirado",
                    Component.translatable("fluid.erosionflow.molten_" + mat), Math.round(MetalPepitas.mb(pepitas))), false);
        }
        return true;
    }

    /** Al romper el canal, soltar el metal que contiene (líquido o tapón) sin perderlo. */
    public void soltarContenido(ServerLevel sl, BlockPos pos) {
        if (!datos.tieneDatosActivos()) return;
        for (ItemStack stack : crearPiezas(datos.material(), datos.pepitas(), datos.tempC(),
                datos.estadoAcero(), sl.getGameTime())) {
            if (!stack.isEmpty()) Block.popResource(sl, pos, stack);
        }
        datos.limpiar();
        CanalColadaRed.quitar(sl, pos);
        setChanged();
        sync(sl);
    }

    public static List<ItemStack> crearPiezas(String material, double mb, String estadoAcero) {
        return crearPiezas(material, MetalPepitas.pepitasDesdeMb(mb, "canal"), 20.0, estadoAcero, 0L);
    }

    public static List<ItemStack> crearPiezas(String material, int pepitas, double tempC,
                                              String estadoAcero, long ahora) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack stack : com.angel.erosionflow.temperatura.FundicionMetal
                .crearPiezas(material, pepitas, tempC, ahora)) {
            if (stack.isEmpty()) continue;
            if (estadoAcero != null && !estadoAcero.isEmpty() && EstadoAcero.esAcero(material)) {
                EstadoAcero.aplicar(stack, estadoAcero);
            }
            out.add(stack);
        }
        return out;
    }

    /** Pasar metal del canal a un cucharón vacío (conserva mB, temperatura y estado). */
    public boolean llenarCucharon(ItemStack cucharon, ServerLevel sl, BlockPos pos, Player player) {
        if (!datos.tieneMetalLiquido()) {
            if (player != null) player.displayClientMessage(
                    Component.translatable("mensaje.erosionflow.canal_sin_metal"), false);
            return false;
        }
        if (CucharonColada.lleno(cucharon)) return false;
        int cantidad = Math.min(datos.pepitas(), CucharonColada.PEPITAS_CAPACIDAD);
        String mat = datos.material();
        double temp = datos.tempC();
        String estado = datos.estadoAcero();
        CucharonColada.setContenidoPepitas(cucharon, mat, cantidad, temp, estado);
        datos.fijarPepitas(mat, datos.pepitas() - cantidad, temp, estado);
        if (!datos.tieneMetalLiquido()) {
            datos.limpiar();
            CanalColadaRed.quitar(sl, pos);
        }
        setChanged();
        sync(sl);
        if (player != null) player.displayClientMessage(Component.translatable(
                "mensaje.erosionflow.canal_cucharon_lleno",
                Component.translatable("fluid.erosionflow.molten_" + mat),
                Math.round(MetalPepitas.mb(cantidad)),
                ModeloTemperatura.formatearCelsius(temp)), false);
        return true;
    }

    /** Verter el cucharón en el canal. */
    public boolean recibirDelCucharon(ItemStack cucharon, ServerLevel sl, BlockPos pos, Player player) {
        if (!CucharonColada.lleno(cucharon)) return false;
        String mat = CucharonColada.material(cucharon);
        int pepitasCucharon = CucharonColada.pepitas(cucharon);
        double mb = CucharonColada.masaMb(cucharon);
        double temp = CucharonColada.temperaturaC(cucharon);
        String estado = CucharonColada.estadoAcero(cucharon);
        if (datos.tapon()) {
            if (player != null) player.displayClientMessage(
                    Component.translatable("mensaje.erosionflow.canal_tapon_bloquea"), false);
            return false;
        }
        CanalColadaLogica.Recepcion r = CanalColadaLogica.recibirPepitas(
                datos.material(), datos.pepitas(), datos.tempC(), mat, pepitasCucharon, temp);
        if (!r.aceptada()) {
            if (player != null) {
                if (r.rechazadoPorTemperatura()) {
                    player.displayClientMessage(Component.translatable(
                            "mensaje.erosionflow.canal_temperatura_limite",
                            ModeloTemperatura.formatearCelsius(CanalColadaLogica.limiteTemperatura()),
                            ModeloTemperatura.formatearCelsius(temp)), false);
                } else if (r.rechazadoPorMaterial()) {
                    player.displayClientMessage(Component.translatable(
                            "mensaje.erosionflow.canal_otro_material"), false);
                } else {
                    player.displayClientMessage(Component.translatable(
                            "mensaje.erosionflow.canal_lleno"), false);
                }
            }
            return false;
        }
        datos.fijarPepitas(mat, r.pepitasTotal(), r.tempC(), estado);
        ultimoPaso = sl.getGameTime();
        CanalColadaRed.registrar(sl, pos);
        int resto = pepitasCucharon - r.pepitasAceptadas();
        if (resto > 0) CucharonColada.setContenidoPepitas(cucharon, mat, resto, temp, estado);
        else CucharonColada.vaciar(cucharon);
        setChanged();
        sync(sl);
        if (player != null) player.displayClientMessage(Component.translatable(
                "mensaje.erosionflow.canal_recibido",
                Component.translatable("fluid.erosionflow.molten_" + mat),
                Math.round(r.aceptadoMb()),
                ModeloTemperatura.formatearCelsius(r.tempC())), false);
        return true;
    }

    private void sync(ServerLevel sl) {
        BlockState st = sl.getBlockState(getBlockPos());
        sl.sendBlockUpdated(getBlockPos(), st, st, 3);
        var paquete = ClientboundBlockEntityDataPacket.create(this);
        for (ServerPlayer jugador : sl.players()) {
            if (jugador.blockPosition().distSqr(getBlockPos()) <= 96.0 * 96.0) {
                jugador.connection.send(paquete);
            }
        }
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        if (level instanceof ServerLevel sl && datos.tieneMetalLiquido()) {
            CanalColadaRed.registrar(sl, getBlockPos());
        }
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel sl) CanalColadaRed.quitar(sl, getBlockPos());
        super.setRemoved();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        // Solo se guardan datos activos; canal vacío = sin claves propias.
        datos.escribirNBT(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        datos.leerNBT(tag);
        ultimoPaso = level != null ? level.getGameTime() : 0L;
        if (level instanceof ServerLevel sl && datos.tieneMetalLiquido()) {
            CanalColadaRed.registrar(sl, getBlockPos());
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        saveAdditional(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Vista de la red de canales sobre el mundo real (moldes como destino). */
    private static final class RedMundo implements FlujoCanales.Red {
        private final ServerLevel sl;

        RedMundo(ServerLevel sl) {
            this.sl = sl;
        }

        @Override
        public FlujoCanales.Celda celda(BlockPos p) {
            if (!sl.isLoaded(p)) return new FlujoCanales.Celda(FlujoCanales.SOLIDO, 0);
            BlockState st = sl.getBlockState(p);
            if (st.getBlock() instanceof CanalColadaBlock
                    && sl.getBlockEntity(p) instanceof CanalColadaBlockEntity be) {
                return be.datos.aCelda();
            }
            if (st.getBlock() instanceof MoldBlock
                    && sl.getBlockEntity(p) instanceof MoldBlockEntity mold) {
                FlujoCanales.Celda c = new FlujoCanales.Celda(FlujoCanales.MOLDE, mold.capacidadPepitas());
                c.material = mold.material();
                c.pepitas = mold.pepitas();
                c.tempC = mold.tempC();
                c.tapon = mold.tienePieza();
                c.estadoAcero = mold.estadoAcero();
                return c;
            }
            if (st.isAir() || st.canBeReplaced()) return new FlujoCanales.Celda(FlujoCanales.VACIO, 0);
            return new FlujoCanales.Celda(FlujoCanales.SOLIDO, 0);
        }

        @Override
        public void fijarCanal(BlockPos p, FlujoCanales.Celda c) {
            if (sl.getBlockEntity(p) instanceof CanalColadaBlockEntity be) {
                be.aplicarCelda(c);
            }
        }

        @Override
        public int depositar(BlockPos p, String material, int pepitas, double tempC,
                             String estadoAcero, long ahora) {
            if (sl.getBlockEntity(p) instanceof MoldBlockEntity mold) {
                double aceptadoMb = mold.recibirFundido(material, MetalPepitas.mb(pepitas),
                        tempC, estadoAcero, ahora);
                return MetalPepitas.pepitasDesdeMb(aceptadoMb, "canal->molde");
            }
            return 0;
        }
    }
}
