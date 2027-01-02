package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.atmos.ApiEmisiones;
import com.angel.erosionflow.bessemer.Arrabio;
import com.angel.erosionflow.bessemer.BessemerEstructura;
import com.angel.erosionflow.bessemer.BessemerLogica;
import com.angel.erosionflow.bessemer.ControladorBessemer;
import com.angel.erosionflow.bessemer.EmisionesBessemer;
import com.angel.erosionflow.blocks.BessemerControllerBlock;
import com.angel.erosionflow.blocks.BessemerMouthBlock;
import com.angel.erosionflow.blocks.BessemerValveBlock;
import com.angel.erosionflow.blocks.SteamBlowerBlock;
import com.angel.erosionflow.cobre.DestinoFundido;
import com.angel.erosionflow.cobre.EstadoAcero;
import com.angel.erosionflow.cobre.ValidadorEstructura;
import com.angel.erosionflow.items.CucharonColada;
import com.angel.erosionflow.registry.EFBlockEntities;
import com.angel.erosionflow.registry.EFItems;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * BlockEntity del controlador del convertidor Bessemer (H12-F2). Es un
 * multibloque fijo: ningún bloque se mueve, gira ni se vuelca; solo el
 * renderizador del controlador dibuja la llama y una animación de giro.
 *
 * <p>Solo se procesa cuando está activo (soplando o con metal dentro). Un
 * convertidor detenido no guarda datos activos ni tickea trabajo pesado. La
 * validación estructural se hace al cambiar bloques cercanos mediante
 * {@link ControladorBessemer}.</p>
 */
public class BessemerControllerBlockEntity extends BlockEntity {
    // --- datos de proceso (solo se guardan si hay actividad) ---
    private boolean soplando = false;
    private int cargaPepitas = 0;
    private double tempC = ModeloTemperatura.AMBIENTE_C;
    private double tempBaseC = ModeloTemperatura.AMBIENTE_C;
    private int ticksSoplado = 0;
    private int puffsEmitidos = 0;
    private int aceroPendientePepitas = 0;
    private String estadoAcero = "";
    private int escoriaItemsPendientes = 0;
    private int metalPerdidoPepitas = 0;
    private int usadosRevestimiento = 0;
    private int animTicks = 0;
    private boolean valvulaEstabaAbierta = false;

    // --- caché de validación (no se guarda; se recalcula) ---
    private boolean validado = false;
    private boolean valida = false;
    private String motivo = "patron";
    private boolean falloSilice = false;
    private int falloX, falloY, falloZ;
    private String falloBloqueKey = "";
    private String esperadoKey = "";
    private int siliceOk, siliceTotal;

    private int llamaActual = 0;
    private long pasosProcesados = 0;

    public BessemerControllerBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.BESSEMER_CONTROLLER.get(), pos, state);
    }

    // ------------------ lectura ------------------
    public boolean validado() { return validado; }
    public boolean valida() { return valida; }
    public String motivo() { return motivo; }
    public boolean falloSilice() { return falloSilice; }
    public int falloX() { return falloX; }
    public int falloY() { return falloY; }
    public int falloZ() { return falloZ; }
    public String falloBloqueKey() { return falloBloqueKey; }
    public String esperadoKey() { return esperadoKey; }
    public int siliceOk() { return siliceOk; }
    public int siliceTotal() { return siliceTotal; }
    public boolean soplando() { return soplando; }
    public int cargaPepitas() { return cargaPepitas; }
    public double cargaMb() { return MetalPepitas.mb(cargaPepitas); }
    public double temperaturaC() { return tempC; }
    public int ticksSoplado() { return ticksSoplado; }
    public int aceroPendientePepitas() { return aceroPendientePepitas; }
    public double aceroPendienteMb() { return MetalPepitas.mb(aceroPendientePepitas); }
    public String estadoAcero() { return estadoAcero; }
    public int usadosRevestimiento() { return usadosRevestimiento; }
    public int animTicks() { return animTicks; }
    public int llama() { return llamaActual; }
    public boolean animadorActivo() { return animTicks > 0; }
    public long pasosProcesados() { return pasosProcesados; }
    public int metalPerdidoPepitas() { return metalPerdidoPepitas; }
    public double metalPerdidoMb() { return MetalPepitas.mb(metalPerdidoPepitas); }

    public int vidaMaxima() { return BessemerLogica.vidaColadas(); }
    public int grietas() { return BessemerLogica.grietas(usadosRevestimiento, vidaMaxima()); }
    public boolean revestimientoAgotado() { return BessemerLogica.revestimientoAgotado(usadosRevestimiento, vidaMaxima()); }
    public double carbonoPct() { return BessemerLogica.carbonoPct(ticksSoplado, Arrabio.CARBONO_INICIAL_PCT); }

    public Direction fachada() {
        BlockState st = getBlockState();
        return st.hasProperty(BessemerControllerBlock.FACING)
                ? st.getValue(BessemerControllerBlock.FACING) : Direction.NORTH;
    }

    public boolean tieneDatosActivos() {
        return BessemerLogica.tieneDatosActivos(soplando, cargaPepitas, aceroPendientePepitas, usadosRevestimiento);
    }

    // ------------------ validación ------------------
    public void aplicarResultado(ValidadorEstructura.ResultadoBessemer r) {
        if (r == null) return;
        boolean antesValida = valida;
        validado = true;
        valida = r.valida();
        motivo = r.motivo().id();
        falloSilice = r.faltaSilice();
        falloX = r.falloX(); falloY = r.falloY(); falloZ = r.falloZ();
        falloBloqueKey = r.falloBloqueKey() == null ? "" : r.falloBloqueKey();
        esperadoKey = r.esperadoKey() == null ? "" : r.esperadoKey();
        siliceOk = r.siliceOk(); siliceTotal = r.siliceTotal();
        if (level instanceof ServerLevel sl) {
            enlazarPerifericos(sl, r);
            BlockState st = sl.getBlockState(getBlockPos());
            if (st.getBlock() instanceof BessemerControllerBlock
                    && st.getValue(BessemerControllerBlock.VALIDO) != r.valida()) {
                sl.setBlock(getBlockPos(), st.setValue(BessemerControllerBlock.VALIDO, r.valida()), 3);
            }
        }
        if (antesValida != valida) setChanged();
    }

    private void enlazarPerifericos(ServerLevel sl, ValidadorEstructura.ResultadoBessemer r) {
        if (!r.valida()) return;
        Direction f = fachada();
        BlockPos bomba = BessemerEstructura.posBoca(getBlockPos(), f);
        if (sl.getBlockEntity(bomba) instanceof BessemerMouthBlockEntity m) m.setControlador(getBlockPos());
        BlockPos vpos = BessemerEstructura.posValvula(getBlockPos(), f);
        if (sl.getBlockEntity(vpos) instanceof BessemerValveBlockEntity v) v.setControlador(getBlockPos());
        BlockState vst = sl.getBlockState(vpos);
        Direction out = BessemerEstructura.direccionValvula(f);
        if (vst.getBlock() instanceof BessemerValveBlock && vst.getValue(BessemerValveBlock.FACING) != out) {
            sl.setBlock(vpos, vst.setValue(BessemerValveBlock.FACING, out), 2);
        }
    }

    // ------------------ carga ------------------
    public double recibirArrabio(double mb, double tempNueva, boolean simular) {
        if (level instanceof ServerLevel sl && !validado) {
            ControladorBessemer.validarYActualizar(sl, getBlockPos());
        }
        if (!valida) return 0;
        int pepitasNuevas = MetalPepitas.pepitasDesdeMb(mb, "bessemer");
        BessemerLogica.RecepcionCargaPepitas r = BessemerLogica.recibirCargaPepitas(
                cargaPepitas, tempC, soplando, aceroPendientePepitas > 0, revestimientoAgotado(),
                Arrabio.ID, pepitasNuevas, tempNueva);
        if (!r.aceptada() || simular) return MetalPepitas.mb(r.aceptadas());
        cargaPepitas = r.carga();
        tempC = r.tempC();
        tempBaseC = r.tempC();
        animTicks = Math.max(animTicks, 30);
        actualizarActividad();
        setChanged();
        if (level instanceof ServerLevel sl) sync(sl);
        return MetalPepitas.mb(r.aceptadas());
    }

    /** Carga con cucharón desde arriba (boca o controlador). */
    public boolean recibirCucharón(ItemStack cucharon, Player player, ServerLevel sl) {
        if (!CucharonColada.lleno(cucharon)) {
            if (player != null) player.displayClientMessage(
                    Component.translatable("mensaje.erosionflow.cucharon_vacio"), false);
            return false;
        }
        if (!validado) ControladorBessemer.validarYActualizar(sl, getBlockPos());
        if (!valida) {
            if (player != null) player.displayClientMessage(
                    Component.translatable("mensaje.erosionflow.bessemer_estructura_invalida"), false);
            return false;
        }
        String mat = CucharonColada.material(cucharon);
        int pepitas = CucharonColada.pepitas(cucharon);
        double mb = CucharonColada.masaMb(cucharon);
        double temp = CucharonColada.temperaturaC(cucharon);
        String estado = CucharonColada.estadoAcero(cucharon);
        if (!Arrabio.esArrabio(mat)) {
            if (player != null) player.displayClientMessage(
                    Component.translatable("mensaje.erosionflow.bessemer_solo_arrabio"), false);
            return false;
        }
        BessemerLogica.RecepcionCargaPepitas r = BessemerLogica.recibirCargaPepitas(
                cargaPepitas, tempC, soplando, aceroPendientePepitas > 0, revestimientoAgotado(),
                mat, pepitas, temp);
        if (!r.aceptada()) {
            if (player != null) player.displayClientMessage(mensajeRechazo(r.rechazo(), temp), false);
            return false;
        }
        cargaPepitas = r.carga();
        tempC = r.tempC();
        tempBaseC = r.tempC();
        int resto = pepitas - r.aceptadas();
        if (resto > 0) CucharonColada.setContenidoPepitas(cucharon, mat, resto, temp, estado);
        else CucharonColada.vaciar(cucharon);
        animTicks = Math.max(animTicks, 30);
        actualizarActividad();
        setChanged();
        sync(sl);
        if (player != null) player.displayClientMessage(Component.translatable(
                "mensaje.erosionflow.bessemer_cargado",
                Math.round(MetalPepitas.mb(r.aceptadas())),
                ModeloTemperatura.formatearCelsius(r.tempC())), false);
        return true;
    }

    private static Component mensajeRechazo(BessemerLogica.Rechazo rechazo, double temp) {
        return switch (rechazo) {
            case TEMPERATURA_BAJA -> Component.translatable("mensaje.erosionflow.bessemer_arrabio_frio",
                    ModeloTemperatura.formatearCelsius(temp),
                    ModeloTemperatura.formatearCelsius(Arrabio.FUSION_C));
            case MATERIAL_NO_ARRABIO -> Component.translatable("mensaje.erosionflow.bessemer_solo_arrabio");
            case LLENO -> Component.translatable("mensaje.erosionflow.bessemer_lleno");
            case SOPLANDO -> Component.translatable("mensaje.erosionflow.bessemer_soplando");
            case ESPERANDO_SANGRADO -> Component.translatable("mensaje.erosionflow.bessemer_esperando_sangrado");
            case REVESTIMIENTO_AGOTADO -> Component.translatable("mensaje.erosionflow.bessemer_revestimiento_agotado");
            default -> Component.translatable("mensaje.erosionflow.bessemer_rechazado");
        };
    }

    // ------------------ tick / proceso ------------------
    public void tick(ServerLevel sl, BlockPos pos, BlockState state, long ahora) {
        // Un convertidor detenido (sin soplar y sin metal) no procesa nada.
        if (!BessemerLogica.debeTickear(soplando, cargaPepitas, aceroPendientePepitas)) {
            if (valvulaEstabaAbierta) {
                valvulaEstabaAbierta = false;
                actualizarActividad();
            }
            return;
        }
        int intervalo = BessemerLogica.intervaloTicks();
        if ((ahora + (pos.getX() * 7 + pos.getZ() * 13)) % intervalo != 0) return;
        pasosProcesados++;
        Direction f = fachada();
        int avance = Math.max(1, (int) Math.round(BessemerLogica.avanceTicks(intervalo, BessemerLogica.velocidadTermica())));
        boolean cambio = false;

        if (soplando) {
            if (!valida || revestimientoAgotado()) {
                detenerSoplado(sl, pos, f);
                return;
            }
            BlockPos cajaAire = BessemerEstructura.posCajaAire(pos, f);
            SteamBlowerBlockEntity soplador = SteamBlowerBlockEntity.buscar(sl, cajaAire);
            int necesario = (int) Math.max(1, Math.ceil(BessemerLogica.vaporNecesario(intervalo)));
            if (soplador == null || !soplador.consumir(sl, necesario, false)) {
                if (soplador != null) soplador.marcarActivo(sl, false);
                detenerSoplado(sl, pos, f);
                return;
            }
            ticksSoplado += avance;
            tempC = BessemerLogica.temperaturaBano(ticksSoplado, tempBaseC);
            emitirPuffs(sl, pos, f);
            int llama = BessemerLogica.llama(ticksSoplado, true);
            if (llama != llamaActual) {
                llamaActual = llama;
                cambio = true;
            }
            actualizarEstadoBloque(sl, pos);
            particulasSoplado(sl, pos, f, llama);
            cambio = true;
        } else {
            // Arranque automático del soplado si hay carga, estructura, soplador y vapor.
            if (cargaPepitas > 0 && aceroPendientePepitas <= 0 && valida && !revestimientoAgotado()) {
                BlockPos cajaAire = BessemerEstructura.posCajaAire(pos, f);
                SteamBlowerBlockEntity soplador = SteamBlowerBlockEntity.buscar(sl, cajaAire);
                int necesario = (int) Math.max(1, Math.ceil(BessemerLogica.vaporNecesario(intervalo)));
                if (soplador != null && soplador.disponible(sl, necesario)) {
                    soplando = true;
                    ticksSoplado = 0;
                    puffsEmitidos = 0;
                    tempBaseC = tempC;
                    llamaActual = 1;
                    actualizarActividad();
                    actualizarEstadoBloque(sl, pos);
                    setChanged();
                    sync(sl);
                    cambio = true;
                }
            } else if (aceroPendientePepitas > 0 && valida) {
                BlockPos vpos = BessemerEstructura.posValvula(pos, f);
                boolean abierta = BessemerValveBlock.estaAbierta(sl, vpos);
                valvulaEstabaAbierta = abierta;
                if (abierta) {
                    if (sangrar(sl, pos, f, intervalo, ahora)) cambio = true;
                }
            }
        }
        boolean finAnim = false;
        if (animTicks > 0) {
            animTicks = Math.max(0, animTicks - intervalo);
            cambio = true;
            if (animTicks == 0) finAnim = true;
        }
        if (cambio) {
            setChanged();
            if (soplando && ticksSoplado % 20 == 0) sync(sl);
            if (finAnim) sync(sl);
        }
    }

    private void emitirPuffs(ServerLevel sl, BlockPos pos, Direction f) {
        int objetivo = EmisionesBessemer.puffsHasta(ticksSoplado);
        if (objetivo > puffsEmitidos) {
            int n = objetivo - puffsEmitidos;
            puffsEmitidos = objetivo;
            BlockPos boca = BessemerEstructura.posBoca(pos, f);
            for (int i = 0; i < n; i++) {
                ApiEmisiones.emitirTasa(sl, boca.above(), EmisionesBessemer.tasaSoplado());
            }
        }
    }

    private void particulasSoplado(ServerLevel sl, BlockPos pos, Direction f, int llama) {
        if ((ticksSoplado / Math.max(1, BessemerLogica.intervaloTicks())) % 3 != 0) return;
        BlockPos boca = BessemerEstructura.posBoca(pos, f);
        double x = boca.getX() + 0.5, y = boca.getY() + 1.15, z = boca.getZ() + 0.5;
        if (llama == 1) sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, 3, 0.12, 0.08, 0.12, 0.01);
        else if (llama == 2) sl.sendParticles(ParticleTypes.FLAME, x, y - 0.25, z, 2, 0.10, 0.05, 0.10, 0.005);
        else if (llama == 3) {
            sl.sendParticles(ParticleTypes.FLAME, x, y + 0.2, z, 4, 0.16, 0.14, 0.16, 0.02);
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + 0.3, z, 2, 0.12, 0.1, 0.12, 0.01);
        }
    }

    private void detenerSoplado(ServerLevel sl, BlockPos pos, Direction f) {
        if (!soplando) return;
        BessemerLogica.ResultadoPepitas r = BessemerLogica.evaluarPepitas(cargaPepitas, ticksSoplado);
        soplando = false;
        aceroPendientePepitas = r.aceroPepitas();
        estadoAcero = r.estadoAcero();
        escoriaItemsPendientes = r.escoriaItems();
        metalPerdidoPepitas = r.metalPerdidoPepitas();
        tempC = BessemerLogica.temperaturaSangrado(BessemerLogica.temperaturaBano(ticksSoplado, tempBaseC));
        cargaPepitas = 0;
        llamaActual = 0;
        animTicks = 0;
        BlockPos cajaAire = BessemerEstructura.posCajaAire(pos, f);
        SteamBlowerBlockEntity soplador = SteamBlowerBlockEntity.buscar(sl, cajaAire);
        if (soplador != null) soplador.marcarActivo(sl, false);
        actualizarActividad();
        actualizarEstadoBloque(sl, pos);
        setChanged();
        sync(sl);
    }

    private boolean sangrar(ServerLevel sl, BlockPos pos, Direction f, int dt, long ahora) {
        BlockPos vpos = BessemerEstructura.posValvula(pos, f);
        Direction dir = BessemerEstructura.direccionValvula(f);
        BlockState vst = sl.getBlockState(vpos);
        if (vst.getBlock() instanceof BessemerValveBlock) dir = vst.getValue(BessemerValveBlock.FACING);
        BlockPos destinoPos = vpos.relative(dir);
        if (!sl.isLoaded(destinoPos)) return false;
        if (!(sl.getBlockEntity(destinoPos) instanceof DestinoFundido destino)) return false;
        double hueco = destino.espacioPara("steel");
        int huecoPepitas = MetalPepitas.redondearPepitas(hueco);
        int movPepitas = BessemerLogica.derivarPepitas(aceroPendientePepitas, huecoPepitas, dt);
        if (movPepitas <= 0) return false;
        double tempSalida = BessemerLogica.temperaturaSangrado(tempC);
        double aceptadoMb = destino.recibirFundido("steel", MetalPepitas.mb(movPepitas),
                tempSalida, estadoAcero, ahora);
        int aceptadoPepitas = Math.min(movPepitas, MetalPepitas.redondearPepitas(aceptadoMb));
        if (aceptadoPepitas <= 0) return false;
        aceroPendientePepitas -= aceptadoPepitas;
        animTicks = Math.max(animTicks, 20);
        if (aceroPendientePepitas <= 0) {
            finalizarColada(sl, pos, f);
        }
        setChanged();
        sync(sl);
        return true;
    }

    /** El jugador recoge acero pendiente con un cucharón vacío en la válvula. */
    public boolean llenarCucharonDesdeValvula(ItemStack cucharon, Player player, ServerLevel sl, long ahora) {
        if (aceroPendientePepitas <= 0) return false;
        int cantidad = Math.min(aceroPendientePepitas, CucharonColada.PEPITAS_CAPACIDAD);
        double tempSalida = BessemerLogica.temperaturaSangrado(tempC);
        CucharonColada.setContenidoPepitas(cucharon, "steel", cantidad, tempSalida, estadoAcero);
        aceroPendientePepitas -= cantidad;
        if (player != null) player.displayClientMessage(Component.translatable(
                "mensaje.erosionflow.cucharon_lleno",
                Component.translatable("fluid.erosionflow.molten_steel"),
                Math.round(MetalPepitas.mb(cantidad)), ModeloTemperatura.formatearCelsius(tempSalida)), false);
        if (aceroPendientePepitas <= 0) finalizarColada(sl, getBlockPos(), fachada());
        setChanged();
        sync(sl);
        return true;
    }

    private void finalizarColada(ServerLevel sl, BlockPos pos, Direction f) {
        int items = Math.max(1, escoriaItemsPendientes);
        BlockPos ext = BessemerEstructura.posSalidaEscoriaExterior(pos, f);
        Direction dir = BessemerEstructura.direccionEscoria(f);
        ItemEntity it = new ItemEntity(sl, ext.getX() + 0.5, ext.getY() + 0.35, ext.getZ() + 0.5,
                new ItemStack(EFItems.SLAG.get(), items));
        it.setDefaultPickUpDelay();
        it.setDeltaMovement(dir.getStepX() * 0.12, 0.12, dir.getStepZ() * 0.12);
        sl.addFreshEntity(it);
        sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, ext.getX() + 0.5, ext.getY() + 0.4, ext.getZ() + 0.5,
                8, 0.2, 0.15, 0.2, 0.01);
        sl.playSound(null, ext, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.6F, 0.8F);
        usadosRevestimiento = BessemerLogica.trasColada(usadosRevestimiento, vidaMaxima());
        aceroPendientePepitas = 0;
        estadoAcero = "";
        escoriaItemsPendientes = 0;
        metalPerdidoPepitas = 0;
        tempC = ModeloTemperatura.AMBIENTE_C;
        tempBaseC = ModeloTemperatura.AMBIENTE_C;
        ticksSoplado = 0;
        puffsEmitidos = 0;
        llamaActual = 0;
        animTicks = 0;
        BlockPos cajaAire = BessemerEstructura.posCajaAire(pos, f);
        SteamBlowerBlockEntity soplador = SteamBlowerBlockEntity.buscar(sl, cajaAire);
        if (soplador != null) soplador.marcarActivo(sl, false);
        actualizarActividad();
        actualizarEstadoBloque(sl, pos);
        setChanged();
        sync(sl);
        if (grietas() > 0 && sl.random.nextInt(3) == 0) {
            sl.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5,
                    4, 0.25, 0.2, 0.25, 0.01);
        }
    }

    /** Detener el soplado por clic derecho en el controlador. */
    public void detenerManualmente(ServerLevel sl) {
        if (!soplando) return;
        detenerSoplado(sl, getBlockPos(), fachada());
    }

    /** Al romper el controlador, devolver el metal contenido para no perderlo. */
    public void soltarContenido(ServerLevel sl, BlockPos pos) {
        if (cargaPepitas > 0) {
            net.minecraft.world.level.block.Block.popResource(sl, pos,
                    com.angel.erosionflow.items.ItemGotaFundida.crear(Arrabio.ID,
                            MetalPepitas.mb(cargaPepitas)));
        }
        if (aceroPendientePepitas > 0) {
            for (ItemStack st : CanalColadaBlockEntity.crearPiezas("steel", aceroPendientePepitas,
                    tempC, estadoAcero, sl.getGameTime())) {
                if (!st.isEmpty()) net.minecraft.world.level.block.Block.popResource(sl, pos, st);
            }
        }
        cargaPepitas = 0; aceroPendientePepitas = 0; soplando = false; estadoAcero = ""; llamaActual = 0;
        actualizarActividad();
        setChanged();
    }

    /** Revestir de nuevo con ladrillo de sílice (nivel 2). */
    public boolean revestir(ServerPlayer player, ItemStack stack, ServerLevel sl) {
        if (usadosRevestimiento <= 0 && !revestimientoAgotado()) {
            if (player != null) player.displayClientMessage(
                    Component.translatable("mensaje.erosionflow.bessemer_revestimiento_entero"), false);
            return false;
        }
        usadosRevestimiento = BessemerLogica.revestirNuevo();
        if (player != null && !player.getAbilities().instabuild) stack.shrink(1);
        actualizarActividad();
        actualizarEstadoBloque(sl, getBlockPos());
        setChanged();
        sync(sl);
        if (player != null) player.displayClientMessage(
                Component.translatable("mensaje.erosionflow.bessemer_revestido"), false);
        return true;
    }

    private void actualizarEstadoBloque(ServerLevel sl, BlockPos pos) {
        BlockState st = sl.getBlockState(pos);
        if (!(st.getBlock() instanceof BessemerControllerBlock)) return;
        int g = grietas();
        BlockState nueva = st.setValue(BessemerControllerBlock.LLAMA, llamaActual)
                .setValue(BessemerControllerBlock.GRIETAS, g);
        if (!nueva.equals(st)) sl.setBlock(pos, nueva, 3);
    }

    private void actualizarActividad() {
        if (level instanceof ServerLevel sl) {
            if (BessemerLogica.debeTickear(soplando, cargaPepitas, aceroPendientePepitas)) {
                ControladorBessemer.marcarActivo(sl, getBlockPos());
            } else {
                ControladorBessemer.quitarActivo(sl, getBlockPos());
            }
        }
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

    // ------------------ ciclo de vida ------------------
    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        if (level instanceof ServerLevel sl) {
            ControladorBessemer.registrar(sl, getBlockPos());
            ControladorBessemer.solicitar(sl, getBlockPos());
            if (BessemerLogica.debeTickear(soplando, cargaPepitas, aceroPendientePepitas)) {
                ControladorBessemer.marcarActivo(sl, getBlockPos());
            }
        }
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel sl) {
            ControladorBessemer.quitar(sl, getBlockPos());
            ControladorBessemer.quitarActivo(sl, getBlockPos());
        }
        super.setRemoved();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!tieneDatosActivos()) {
            // Convertidor detenido: sin datos activos.
            tag.remove("Bessemer");
            return;
        }
        CompoundTag b = new CompoundTag();
        b.putBoolean("Soplando", soplando);
        b.putInt("CargaPepitas", cargaPepitas);
        b.putDouble("TempC", tempC);
        b.putDouble("TempBaseC", tempBaseC);
        b.putInt("TicksSoplado", ticksSoplado);
        b.putInt("PuffsEmitidos", puffsEmitidos);
        b.putInt("AceroPendientePepitas", aceroPendientePepitas);
        if (estadoAcero != null && !estadoAcero.isEmpty()) b.putString("EstadoAcero", estadoAcero);
        b.putInt("EscoriaItems", escoriaItemsPendientes);
        b.putInt("MetalPerdidoPepitas", metalPerdidoPepitas);
        b.putInt("UsadosRevestimiento", usadosRevestimiento);
        tag.put("Bessemer", b);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        soplando = false; cargaPepitas = 0; tempC = ModeloTemperatura.AMBIENTE_C; tempBaseC = ModeloTemperatura.AMBIENTE_C;
        ticksSoplado = 0; puffsEmitidos = 0; aceroPendientePepitas = 0; estadoAcero = "";
        escoriaItemsPendientes = 0; metalPerdidoPepitas = 0; usadosRevestimiento = 0; llamaActual = 0;
        if (tag.contains("Bessemer")) {
            CompoundTag b = tag.getCompound("Bessemer");
            soplando = b.getBoolean("Soplando");
            if (b.contains("CargaPepitas")) {
                cargaPepitas = Math.max(0, b.getInt("CargaPepitas"));
            } else if (b.contains("CargaMb")) {
                cargaPepitas = Math.max(0, MetalPepitas.pepitasDesdeMb(b.getDouble("CargaMb"), "bessemer"));
            }
            tempC = b.contains("TempC") ? b.getDouble("TempC") : ModeloTemperatura.AMBIENTE_C;
            tempBaseC = b.contains("TempBaseC") ? b.getDouble("TempBaseC") : tempC;
            ticksSoplado = b.getInt("TicksSoplado");
            puffsEmitidos = b.getInt("PuffsEmitidos");
            if (b.contains("AceroPendientePepitas")) {
                aceroPendientePepitas = Math.max(0, b.getInt("AceroPendientePepitas"));
            } else if (b.contains("AceroPendienteMb")) {
                aceroPendientePepitas = Math.max(0,
                        MetalPepitas.pepitasDesdeMb(b.getDouble("AceroPendienteMb"), "bessemer"));
            }
            estadoAcero = b.contains("EstadoAcero") ? b.getString("EstadoAcero") : "";
            escoriaItemsPendientes = b.getInt("EscoriaItems");
            if (b.contains("MetalPerdidoPepitas")) {
                metalPerdidoPepitas = Math.max(0, b.getInt("MetalPerdidoPepitas"));
            } else if (b.contains("MetalPerdidoMb")) {
                metalPerdidoPepitas = Math.max(0,
                        MetalPepitas.pepitasDesdeMb(b.getDouble("MetalPerdidoMb"), "bessemer"));
            }
            usadosRevestimiento = b.getInt("UsadosRevestimiento");
            llamaActual = soplando ? BessemerLogica.llama(ticksSoplado, true) : 0;
        }
        if (tag.contains("AnimTicks")) animTicks = tag.getInt("AnimTicks");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        saveAdditional(tag);
        tag.putInt("AnimTicks", animTicks);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
