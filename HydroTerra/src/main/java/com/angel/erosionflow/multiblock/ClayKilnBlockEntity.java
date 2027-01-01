package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.atmos.ApiEmisiones;
import com.angel.erosionflow.blocks.ClayKilnBlock;
import com.angel.erosionflow.cobre.EmisionesH18;
import com.angel.erosionflow.cobre.FuenteFundido;
import com.angel.erosionflow.cobre.HornoArcillaLogica;
import com.angel.erosionflow.cobre.MineralesCobre;
import com.angel.erosionflow.cobre.RevestimientoHorno;
import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.edad.Era;
import com.angel.erosionflow.edad.ErasJugador;
import com.angel.erosionflow.items.ItemGotaFundida;
import com.angel.erosionflow.registry.EFBlockEntities;
import com.angel.erosionflow.registry.EFFluids;
import com.angel.erosionflow.temperatura.AireForzado;
import com.angel.erosionflow.temperatura.FuentesCalor;
import com.angel.erosionflow.temperatura.MaquinaTermica;
import com.angel.erosionflow.temperatura.MapaCalor;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import com.angel.erosionflow.temperatura.TemperaturaMundo;
import com.angel.erosionflow.temperatura.Termica;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;

/**
 * BlockEntity del horno de arcilla (H18-F1). Usa el motor térmico de H3
 * (avance analítico, aire forzado de {@link AireForzado} y tabla de
 * materiales H1 para el punto de fusión del cobre). Aire forzado = fuelle
 * manual colocado en la vecindad; sin fuelle no pasa de 900 °C y no funde.
 * El revestimiento se desgasta con ciclos reales de calor y se repara con
 * arcilla. La emisión sale por ApiEmisiones (H6), moderada y solo encendido.
 */
public class ClayKilnBlockEntity extends BlockEntity implements MaquinaTermica, FuenteFundido {
    public static final int MAX_ENTRADA = 8;
    public static final int MAX_REDUCTOR = 8;
    public static final String MATERIAL_COBRE = "copper";

    private double tempC = ModeloTemperatura.AMBIENTE_C;
    private long tempTick;
    private int combustible = 0;
    private String combustibleId = "";
    private ItemStack entrada = ItemStack.EMPTY;
    private int reductor = 0;
    private FluidStack fundido = FluidStack.EMPTY;
    private int progreso = 0;
    private int desgaste = 0;
    private boolean enCiclo = false;
    private boolean haProducidoCobre = false;
    private double ultimoObjetivo = ModeloTemperatura.AMBIENTE_C;

    public ClayKilnBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.CLAY_KILN.get(), pos, state);
    }

    // ---- configuración con respaldo seguro (tests sin config cargada) ----
    private static double cfgMaxCobre() {
        try { return EFConfig.HORNO_ARCILLA_MAX_COBRE_C.get(); }
        catch (RuntimeException | LinkageError e) { return HornoArcillaLogica.MAX_COBRE_C; }
    }
    private static double cfgTau() {
        try { return EFConfig.HORNO_ARCILLA_TAU_TICKS.get(); }
        catch (RuntimeException | LinkageError e) { return HornoArcillaLogica.TAU_DEFECTO_TICKS; }
    }
    private static double cfgAislamiento() {
        try { return EFConfig.HORNO_ARCILLA_AISLAMIENTO.get(); }
        catch (RuntimeException | LinkageError e) { return HornoArcillaLogica.FACTOR_AISLAMIENTO; }
    }
    private static int cfgCombustibleTicks() {
        try { return EFConfig.HORNO_ARCILLA_COMBUSTIBLE_TICKS.get(); }
        catch (RuntimeException | LinkageError e) { return HornoArcillaLogica.COMBUSTIBLE_DEFECTO_TICKS; }
    }
    private static int cfgFundicionTicks() {
        try { return EFConfig.HORNO_ARCILLA_FUNDICION_TICKS.get(); }
        catch (RuntimeException | LinkageError e) { return HornoArcillaLogica.FUNDICION_DEFECTO_TICKS; }
    }
    private static double cfgCapacidad() {
        try { return EFConfig.HORNO_ARCILLA_CAPACIDAD_MB.get(); }
        catch (RuntimeException | LinkageError e) { return HornoArcillaLogica.CAPACIDAD_DEFECTO_MB; }
    }
    public static int cfgMaxCiclos() {
        try { return EFConfig.REVESTIMIENTO_MAX_CICLOS.get(); }
        catch (RuntimeException | LinkageError e) { return RevestimientoHorno.CICLOS_MAX; }
    }
    private static double velocidad() {
        try { return EFConfig.velocidadTermica(); }
        catch (RuntimeException | LinkageError e) { return 1.0; }
    }

    // ---- lectura ----
    public double temperaturaActual(ServerLevel sl, long ahora) {
        boolean encendido = getBlockState().hasProperty(ClayKilnBlock.ENCENDIDO)
                && getBlockState().getValue(ClayKilnBlock.ENCENDIDO);
        if (encendido) return tempC;
        long dt = Math.max(0L, ahora - tempTick);
        return HornoArcillaLogica.enfriar(tempC,
                (int) Math.min(Integer.MAX_VALUE, dt), cfgTau(), cfgAislamiento(), velocidad());
    }

    public int combustibleRestante() { return combustible; }
    public String combustibleId() { return combustibleId; }
    public int cantidadEntrada() { return entrada.isEmpty() ? 0 : entrada.getCount(); }
    public String itemEntrada() { return entrada.isEmpty() ? "" : Termica.idItem(entrada); }
    public int reductor() { return reductor; }
    public double fundidoMb() { return fundido.isEmpty() ? 0 : fundido.getAmount(); }
    public String materialFundido() { return fundido.isEmpty() ? "" : MATERIAL_COBRE; }
    public int desgaste() { return desgaste; }
    public int progreso() { return progreso; }
    public boolean haProducidoCobre() { return haProducidoCobre; }
    public boolean encendido() {
        return getBlockState().hasProperty(ClayKilnBlock.ENCENDIDO)
                && getBlockState().getValue(ClayKilnBlock.ENCENDIDO);
    }

    @Override
    public double temperaturaMaximaC() {
        return cfgMaxCobre();
    }

    @Override
    public double temperaturaObjetivoC() {
        return ultimoObjetivo;
    }

    @Override
    public boolean tieneFundido() {
        return !fundido.isEmpty() && fundido.getAmount() > 0;
    }

    // ---- interacciones manuales ----
    public Component cargarMineral(String id, ItemStack stack, boolean creativo) {
        if (!MineralesCobre.esMineralDeCobre(id)) {
            return Component.translatable("mensaje.erosionflow.horno_no_acepta");
        }
        if (!entrada.isEmpty() && !Termica.idItem(entrada).equals(id)) {
            return Component.translatable("mensaje.erosionflow.horno_entrada_otra");
        }
        if (!entrada.isEmpty() && entrada.getCount() >= MAX_ENTRADA) {
            return Component.translatable("mensaje.erosionflow.horno_entrada_llena");
        }
        if (entrada.isEmpty()) entrada = new ItemStack(stack.getItem(), 1);
        else entrada.grow(1);
        if (!creativo) stack.shrink(1);
        setChanged();
        return Component.translatable("mensaje.erosionflow.horno_entrada", cantidadEntrada(), id);
    }

    public Component cargarReductor(ItemStack stack, boolean creativo) {
        if (reductor >= MAX_REDUCTOR) {
            return Component.translatable("mensaje.erosionflow.horno_reductor_lleno");
        }
        reductor++;
        if (!creativo) stack.shrink(1);
        setChanged();
        return Component.translatable("mensaje.erosionflow.horno_reductor", reductor);
    }

    public Component cargarCombustible(String id, ItemStack stack, ServerLevel sl, BlockPos pos,
                                       long ahora, boolean creativo) {
        tempC = Math.min(cfgMaxCobre(), temperaturaActual(sl, ahora));
        tempTick = ahora;
        int dur = cfgCombustibleTicks();
        if (combustible <= 0) combustibleId = id;
        else if (!combustibleId.equals(id)) combustibleId = id;
        combustible = Math.min(24000, combustible + dur);
        // Carbón reductor: se consume un carbón vegetal adicional por pieza de
        // malaquita. En el mismo clic, si hay malaquita y queda otro carbón.
        boolean reductorCargado = false;
        if (id.equals("minecraft:charcoal") && !entrada.isEmpty()
                && Termica.idItem(entrada).contains("malachite") && reductor < MAX_REDUCTOR
                && (creativo || stack.getCount() >= 2)) {
            reductor++;
            reductorCargado = true;
            if (!creativo) stack.shrink(1);
        }
        if (!creativo) stack.shrink(1);
        if (!encendido()) {
            sl.setBlock(pos, getBlockState().setValue(ClayKilnBlock.ENCENDIDO, true), 3);
        }
        setChanged();
        return Component.translatable("mensaje.erosionflow.horno_combustible",
                combustible, reductor, reductorCargado ? 1 : 0);
    }

    public void repararRevestimiento(int arcilla) {
        desgaste = RevestimientoHorno.reparar(desgaste, arcilla, cfgMaxCiclos());
        setChanged();
    }

    public void registrarCobreParaJugador(ServerPlayer player) {
        if (haProducidoCobre && player != null) {
            ErasJugador.registrarCobreDeHorno(player);
        }
    }

    /** Gate puro del ticker: solo los hornos encendidos hacen tick. */
    public static boolean debeTickear(boolean encendido) {
        return encendido;
    }

    /** {@code true} si el horno tiene datos que merecen guardarse (activo o campaña). */
    public static boolean tieneDatosActivos(int combustible, boolean hayEntrada, int reductor,
                                            boolean hayFundido, int desgaste, boolean produjoCobre) {
        return combustible > 0 || hayEntrada || reductor > 0 || hayFundido || desgaste > 0 || produjoCobre;
    }

    // ---- tick (solo encendido) ----
    public void tick(ServerLevel sl, BlockPos pos, BlockState state, long ahora) {
        if (combustible <= 0) {
            apagar(sl, pos, ahora);
            return;
        }
        boolean forzado = AireForzado.enVecindad(sl, pos, ahora);
        double fuente = FuentesCalor.maxParaCombustible(combustibleId, forzado);
        double maxUso = cfgMaxCobre();
        double objetivo = Math.min(fuente, maxUso);
        ultimoObjetivo = objetivo;
        double antes = tempC;
        tempC = HornoArcillaLogica.avanzarTemperatura(tempC, fuente, Era.COBRE, 1, cfgTau(), velocidad());
        tempC = Math.min(tempC, maxUso);
        tempTick = ahora;

        // Ciclos reales de calor -> desgaste del revestimiento.
        if (RevestimientoHorno.iniciaCiclo(enCiclo, tempC)) {
            enCiclo = true;
            desgaste = RevestimientoHorno.trasCiclo(desgaste, cfgMaxCiclos());
            setChanged();
        } else if (RevestimientoHorno.cicloTerminado(tempC)) {
            enCiclo = false;
        }
        actualizarEstadoBloque(sl, pos);

        // Humo visible de funcionamiento (el mismo proceso que emite a la atmósfera).
        if (ahora % 10L == 0L) {
            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    pos.getX() + 0.5, pos.getY() + 1.08, pos.getZ() + 0.5,
                    1, 0.06, 0.05, 0.06, 0.002);
        }
        // Emisión moderada por la API de H6 (no está en RegistroEmisores: no se duplica).
        if (ahora % 20L == 0L) {
            ApiEmisiones.emitirTasa(sl, pos, EmisionesH18.tasaHorno(tempC, forzado));
            if (desgaste > 0 && HornoArcillaLogica.grietasDe(desgaste, cfgMaxCiclos()) > 0) {
                sl.sendParticles(ParticleTypes.LARGE_SMOKE,
                        pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
                        2, 0.22, 0.08, 0.22, 0.01);
            }
        }
        // El motor térmico de H3 ve la temperatura del horno para conducir a vecinos.
        if (ahora % 5L == 0L) {
            TemperaturaMundo.setTemperatura(sl, pos, tempC, ahora);
        }

        // Fundición / reducción de una pieza.
        if (!entrada.isEmpty()) {
            String id = Termica.idItem(entrada);
            boolean hayCarbono = reductor > 0;
            HornoArcillaLogica.Resultado r = HornoArcillaLogica.evaluar(id, tempC, Era.COBRE, hayCarbono);
            double cap = cfgCapacidad();
            double actualMb = fundido.isEmpty() ? 0 : fundido.getAmount();
            if (r.aceptado() && actualMb + r.mB() <= cap + 1e-6) {
                progreso++;
                if (progreso >= cfgFundicionTicks()) {
                    completarFundicion(sl, r, ahora);
                    progreso = 0;
                }
                setChanged();
            } else if (!r.aceptado()) {
                if (progreso > 0) {
                    progreso = Math.max(0, progreso - 1);
                    setChanged();
                }
            }
        } else if (progreso > 0) {
            progreso = 0;
            setChanged();
        }

        // Consumir combustible al final del tick.
        combustible--;
        if (combustible <= 0) {
            apagar(sl, pos, ahora);
        } else {
            setChanged();
        }
        if (Math.abs(tempC - antes) > 1e-4) setChanged();
    }

    private void completarFundicion(ServerLevel sl, HornoArcillaLogica.Resultado r, long ahora) {
        int n = 1;
        if (entrada.getCount() <= n) entrada = ItemStack.EMPTY;
        else entrada.shrink(n);
        if (r.requiereCarbono() && reductor > 0) reductor--;
        int mB = (int) Math.round(r.mB());
        if (fundido.isEmpty()) {
            var fuente = EFFluids.fuenteFundida(MATERIAL_COBRE);
            if (fuente == null || fuente.get() == null) return;
            fundido = new FluidStack(fuente.get(), mB);
        } else {
            fundido.setAmount(fundido.getAmount() + mB);
        }
        Termica.escribirTemperaturaFluido(fundido, tempC, ahora);
        haProducidoCobre = true;
        setChanged();
    }

    private void apagar(ServerLevel sl, BlockPos pos, long ahora) {
        combustible = 0;
        combustibleId = "";
        tempTick = ahora;
        enCiclo = false;
        MapaCalor.get(sl).eliminar(pos);
        BlockState st = sl.getBlockState(pos);
        if (st.getBlock() instanceof ClayKilnBlock && st.getValue(ClayKilnBlock.ENCENDIDO)) {
            sl.setBlock(pos, st.setValue(ClayKilnBlock.ENCENDIDO, false), 3);
        }
        setChanged();
    }

    public void actualizarEstadoBloque(ServerLevel sl, BlockPos pos) {
        BlockState st = sl.getBlockState(pos);
        if (!(st.getBlock() instanceof ClayKilnBlock)) return;
        int grietas = HornoArcillaLogica.grietasDe(desgaste, cfgMaxCiclos());
        if (st.getValue(ClayKilnBlock.AGRIETADO) != grietas) {
            sl.setBlock(pos, st.setValue(ClayKilnBlock.AGRIETADO, grietas), 3);
        }
    }

    /** Punto de grietas a partir del desgaste (expuesto para pruebas/HUD). */
    public static int grietasDe(int desgaste, int max) {
        return RevestimientoHorno.grietas(desgaste, max);
    }

    // ---- FuenteFundido (verter a moldes abiertos) ----
    @Override
    public FluidStack extraerFundido(String material, double maxMb, long ahora) {
        if (fundido.isEmpty() || maxMb <= 0) return FluidStack.EMPTY;
        if (material != null && !material.isEmpty() && !material.equals(MATERIAL_COBRE)) return FluidStack.EMPTY;
        int n = (int) Math.min(Math.round(maxMb), fundido.getAmount());
        if (n <= 0) return FluidStack.EMPTY;
        FluidStack copia = fundido.copy();
        copia.setAmount(n);
        FluidStack resto = fundido.copy();
        resto.setAmount(fundido.getAmount() - n);
        fundido = resto.getAmount() > 0 ? resto : FluidStack.EMPTY;
        setChanged();
        return copia;
    }

    public void soltarContenido(ServerLevel sl, BlockPos pos) {
        if (!entrada.isEmpty()) {
            Block.popResource(sl, pos, entrada.copy());
            entrada = ItemStack.EMPTY;
        }
        if (!fundido.isEmpty() && fundido.getAmount() > 0) {
            Block.popResource(sl, pos, ItemGotaFundida.crear(MATERIAL_COBRE, fundido.getAmount()));
            fundido = FluidStack.EMPTY;
        }
        combustible = 0;
        reductor = 0;
        MapaCalor.get(sl).eliminar(pos);
        setChanged();
    }

    public void sync(ServerLevel sl) {
        sl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    // ---- NBT ----
    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        // Solo se escriben datos si el horno está activo o tiene campaña que recordar.
        boolean activo = tieneDatosActivos(combustible, !entrada.isEmpty(), reductor,
                !fundido.isEmpty(), desgaste, haProducidoCobre);
        if (!activo) return;
        if (tempC > ModeloTemperatura.AMBIENTE_C + 0.5) {
            tag.putDouble("TempC", tempC);
            tag.putLong("TempTick", tempTick);
        }
        if (combustible > 0) {
            tag.putInt("Combustible", combustible);
            tag.putString("CombustibleId", combustibleId);
        }
        if (!entrada.isEmpty()) tag.put("Entrada", entrada.save(new CompoundTag()));
        if (reductor > 0) tag.putInt("Reductor", reductor);
        if (!fundido.isEmpty()) tag.put("Fundido", fundido.writeToNBT(new CompoundTag()));
        if (progreso > 0) tag.putInt("Progreso", progreso);
        if (desgaste > 0) tag.putInt("Desgaste", desgaste);
        if (haProducidoCobre) tag.putBoolean("ProdujoCobre", true);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        tempC = tag.contains("TempC") ? tag.getDouble("TempC") : ModeloTemperatura.AMBIENTE_C;
        tempTick = tag.contains("TempTick") ? tag.getLong("TempTick") : 0L;
        combustible = tag.getInt("Combustible");
        combustibleId = tag.getString("CombustibleId");
        entrada = tag.contains("Entrada") ? ItemStack.of(tag.getCompound("Entrada")) : ItemStack.EMPTY;
        reductor = tag.getInt("Reductor");
        fundido = tag.contains("Fundido")
                ? FluidStack.loadFluidStackFromNBT(tag.getCompound("Fundido")) : FluidStack.EMPTY;
        progreso = tag.getInt("Progreso");
        desgaste = tag.getInt("Desgaste");
        haProducidoCobre = tag.getBoolean("ProdujoCobre");
        enCiclo = combustible > 0 && tempC >= RevestimientoHorno.UMBRAL_CICLO_C;
        ultimoObjetivo = tempC;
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
}
