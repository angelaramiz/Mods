package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.blocks.MoldBlock;
import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.registry.EFBlockEntities;
import com.angel.erosionflow.temperatura.DatosTermicos;
import com.angel.erosionflow.temperatura.MetalPepitas;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import com.angel.erosionflow.temperatura.Termica;
import com.angel.erosionflow.temperatura.TermicaBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Molde de lingote, lámina, barra o bloque (H3-F7 + H3-F15/F18). Cuenta en
 * pepitas enteras: lingote/lámina/barra exigen exactamente 9 pepitas y el
 * molde de bloque exactamente 81. Un molde vacío no guarda datos activos;
 * las partidas anteriores con "Mb" se migran a pepitas con aviso.
 */
public class MoldBlockEntity extends BlockEntity implements TermicaBlockEntity,
        com.angel.erosionflow.cobre.DestinoFundido {
    public static final String TAG_MATERIAL = "Material";
    public static final String TAG_PEPITAS = "Pepitas";
    public static final String TAG_MB = "Mb";
    public static final String TAG_TEMP = "TempC";

    private final DatosTermicos termica = new DatosTermicos();
    private String material = "";
    private int pepitas = 0;
    private double tempC = ModeloTemperatura.AMBIENTE_C;
    private ItemStack pieza = ItemStack.EMPTY;
    private String estadoAcero = "";
    /** H3-F20: oxidación del metal fundido mientras está caliente en el molde. */
    private double oxidacion = 0.0;

    public MoldBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.MOLD.get(), pos, state);
    }

    @Override
    public DatosTermicos datosTermicos() {
        return termica;
    }

    public String material() { return material; }
    public int pepitas() { return pepitas; }
    public double mB() { return MetalPepitas.mb(pepitas); }
    public double tempC() { return tempC; }
    public ItemStack pieza() { return pieza; }
    public boolean tienePieza() { return !pieza.isEmpty(); }
    public boolean tieneMetal() { return !material.isEmpty() && pepitas > 0; }
    public String estadoAcero() { return estadoAcero; }
    public double oxidacion() { return oxidacion; }

    public int capacidadPepitas() {
        return getBlockState().getBlock() instanceof MoldBlock m ? m.capacidadPepitas()
                : MetalPepitas.PEPITAS_MOLDE_LINGOTE;
    }

    public double capacidad() {
        return MetalPepitas.mb(capacidadPepitas());
    }

    private double tauMolde() {
        try {
            return Math.max(5.0, EFConfig.TAU_MOLDE_TICKS.get());
        } catch (RuntimeException | LinkageError e) {
            return 60.0;
        }
    }

    @Override
    public double espacioPara(String materialNuevo) {
        if (!pieza.isEmpty() || materialNuevo == null || materialNuevo.isEmpty()) return 0;
        if (!material.isEmpty() && !material.equals(materialNuevo)) return 0;
        return MetalPepitas.mb(Math.max(0, capacidadPepitas() - pepitas));
    }

    /**
     * Recibe metal de un canal de colada, conservando masa y temperatura
     * (media ponderada). El sobrante por encima de la capacidad no se acepta.
     */
    @Override
    public double recibirFundido(String materialNuevo, double mbNuevo, double tempNuevo,
                                 String estadoNuevo, long ahora) {
        int nuggetsNuevos = MetalPepitas.mbFloorAPepitas(mbNuevo);
        return MetalPepitas.mb(recibirFundidoPepitas(materialNuevo, nuggetsNuevos,
                tempNuevo, estadoNuevo, ahora));
    }

    /** H3-F18: recepción en pepitas enteras (el sobrante lo conserva el origen). */
    public int recibirFundidoPepitas(String materialNuevo, int pepitasNuevas, double tempNuevo,
                                     String estadoNuevo, long ahora) {
        if (!pieza.isEmpty() || materialNuevo == null || materialNuevo.isEmpty() || pepitasNuevas <= 0
                || !Double.isFinite(tempNuevo)) return 0;
        if (!material.isEmpty() && !material.equals(materialNuevo)) return 0;
        int espacio = Math.max(0, capacidadPepitas() - pepitas);
        int aceptado = Math.min(pepitasNuevas, espacio);
        if (aceptado <= 0) return 0;
        boolean vacio = pepitas <= 0 || material.isEmpty();
        if (vacio) {
            material = materialNuevo;
            tempC = tempNuevo;
            estadoAcero = estadoNuevo == null ? "" : estadoNuevo;
        } else {
            tempC = (pepitas * tempC + aceptado * tempNuevo) / (double) (pepitas + aceptado);
            if ((estadoAcero == null || estadoAcero.isEmpty()) && estadoNuevo != null && !estadoNuevo.isEmpty()) {
                estadoAcero = estadoNuevo;
            }
        }
        pepitas += aceptado;
        termica.fijar(tempC, ahora);
        setChanged();
        if (level instanceof ServerLevel sl) sync(sl, getBlockPos());
        return aceptado;
    }

    /**
     * H3-F18: verter desde el cucharón al molde. El molde acepta exactamente
     * hasta su capacidad (9 o 81 pepitas) y el sobrante queda en el cucharón.
     */
    public String verterDesdeCucharon(ServerLevel sl, BlockPos pos,
                                      net.minecraft.world.entity.player.Player player,
                                      ItemStack cucharon) {
        if (!pieza.isEmpty()) return "El molde ya tiene una pieza: recógela con clic derecho";
        if (!com.angel.erosionflow.items.CucharonColada.lleno(cucharon)) {
            return "El cucharón está vacío";
        }
        String mat = com.angel.erosionflow.items.CucharonColada.material(cucharon);
        int pepitasCuch = com.angel.erosionflow.items.CucharonColada.pepitas(cucharon);
        double temp = com.angel.erosionflow.items.CucharonColada.temperaturaC(cucharon);
        String estado = com.angel.erosionflow.items.CucharonColada.estadoAcero(cucharon);
        if (!material.isEmpty() && !material.equals(mat)) {
            return "El molde ya contiene otro metal";
        }
        int espacio = Math.max(0, capacidadPepitas() - pepitas);
        if (espacio <= 0) return "El molde ya está lleno";
        int pedidas = Math.min(pepitasCuch, espacio);
        int aceptadas = recibirFundidoPepitas(mat, pedidas, temp, estado, sl.getGameTime());
        if (aceptadas <= 0) return "No hay espacio en el molde";
        int resto = pepitasCuch - aceptadas;
        if (resto > 0) {
            com.angel.erosionflow.items.CucharonColada.setContenidoPepitas(cucharon, mat, resto, temp, estado);
        } else {
            com.angel.erosionflow.items.CucharonColada.vaciar(cucharon);
        }
        return "Vertido " + Math.round(MetalPepitas.mb(aceptadas)) + " mB ("
                + Math.round(mB()) + "/" + Math.round(capacidad()) + ")"
                + (resto > 0 ? " · sobrante en cucharón: " + Math.round(MetalPepitas.mb(resto)) + " mB" : "");
    }

    /** Vierte desde un crisol adyacente con metal fundido. */
    public String verterDesde(ServerLevel sl, BlockPos pos, long ahora) {
        if (!pieza.isEmpty()) return "El molde ya tiene una pieza: recógela con clic derecho";
        com.angel.erosionflow.cobre.FuenteFundido crisol = null;
        for (Direction d : Direction.values()) {
            if (sl.getBlockEntity(pos.relative(d)) instanceof com.angel.erosionflow.cobre.FuenteFundido c
                    && c.tieneFundido()) {
                crisol = c;
                break;
            }
        }
        if (crisol == null) return "Coloca un crisol o un horno de arcilla adyacente con metal fundido";
        int capP = capacidadPepitas();
        if (pepitas >= capP) return "El molde ya está lleno";
        String matCrisol = crisol.materialFundido();
        if (!material.isEmpty() && !material.equals(matCrisol)) {
            return "El molde ya contiene otro metal";
        }
        int faltaP = Math.max(0, capP - pepitas);
        FluidStack extraido = crisol.extraerFundido(matCrisol, MetalPepitas.mb(faltaP), ahora);
        if (extraido.isEmpty()) return "No hay metal fundido suficiente en el crisol";
        int pExtra = Math.min(faltaP, MetalPepitas.mbFloorAPepitas(extraido.getAmount()));
        if (pExtra <= 0) return "No hay metal fundido suficiente en el crisol";
        if (material.isEmpty()) material = matCrisol;
        double tEntrada = Termica.leerTemperaturaFluido(extraido, ahora);
        tempC = Math.max(tempC, tEntrada);
        pepitas += pExtra;
        termica.fijar(tempC, ahora);
        setChanged();
        sync(sl, pos);
        if (pepitas >= capP) {
            return "Molde lleno (" + Math.round(mB()) + " mB de " + material + "); enfriando";
        }
        return "Vertido " + Math.round(MetalPepitas.mb(pExtra)) + " mB ("
                + Math.round(mB()) + "/" + Math.round(capacidad()) + ")";
    }

    public boolean recoger(ServerLevel sl, BlockPos pos, net.minecraft.world.entity.player.Player player) {
        if (pieza.isEmpty()) return false;
        ItemStack copia = pieza.copy();
        if (!player.addItem(copia)) {
            Block.popResource(sl, pos, copia);
        }
        pieza = ItemStack.EMPTY;
        setChanged();
        sync(sl, pos);
        return true;
    }

    private void sync(ServerLevel sl, BlockPos pos) {
        BlockState st = sl.getBlockState(pos);
        sl.sendBlockUpdated(pos, st, st, 3);
        var paquete = ClientboundBlockEntityDataPacket.create(this);
        for (var jugador : sl.players()) {
            if (jugador.blockPosition().distSqr(pos) <= 96.0 * 96.0) {
                jugador.connection.send(paquete);
            }
        }
    }

    public void tick(ServerLevel sl, BlockPos pos, BlockState state, long ahora) {
        if (!tieneMetal() || !pieza.isEmpty()) return;
        Material mat = Materiales.tablaActiva().porId(material).orElse(null);
        if (mat == null) return;
        double vel = EFConfig.velocidadTermica();
        double tempAntes = tempC;
        tempC = ModeloTemperatura.enfriar(tempC, ModeloTemperatura.AMBIENTE_C, 1, tauMolde() / vel);
        termica.fijar(tempC, ahora);
        // H3-F20: el metal caliente en el molde abierto se oxida al aire.
        if (mat.oxidacion() != null && mat.oxidacion().configurada()
                && tempAntes > ModeloTemperatura.AMBIENTE_C + 0.5) {
            boolean aire = com.angel.erosionflow.oxidacion.OxidacionMundo.expuestoAireArriba(sl, pos);
            boolean agua = com.angel.erosionflow.oxidacion.OxidacionMundo.bajoAgua(sl, pos);
            double nueva = com.angel.erosionflow.oxidacion.Oxidacion.avanzar(oxidacion, mat,
                    (tempAntes + tempC) * 0.5, 1.0 / 20.0, aire, agua);
            if (nueva > oxidacion + 1e-9) {
                oxidacion = nueva;
                setChanged();
            }
        }
        int capP = capacidadPepitas();
        if (pepitas >= capP
                && com.angel.erosionflow.cobre.ColadaLogica.solidifica(tempC, mat.fusionC())) {
            String itemId = com.angel.erosionflow.cobre.ColadaLogica.itemResultante(
                    state.getBlock() instanceof MoldBlock m ? m.tipo() : MoldBlock.Tipo.LINGOTE, material);
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(itemId));
            if (item != null) {
                pieza = new ItemStack(item, 1);
                Termica.escribirTemperaturaItem(pieza, tempC, ahora);
                if (oxidacion > 0.0) {
                    com.angel.erosionflow.oxidacion.OxidacionNbt.escribirConPerdida(
                            pieza, oxidacion, 0,
                            com.angel.erosionflow.oxidacion.OxidacionTermica.perdidaMaxima());
                }
                if (estadoAcero != null && !estadoAcero.isEmpty()
                        && com.angel.erosionflow.cobre.EstadoAcero.esAcero(material)) {
                    com.angel.erosionflow.cobre.EstadoAcero.aplicar(pieza, estadoAcero);
                }
            }
            pepitas = 0;
            material = "";
            estadoAcero = "";
            oxidacion = 0.0;
            setChanged();
            sync(sl, pos);
        }
    }

    public void soltarContenido(ServerLevel sl, BlockPos pos) {
        if (!pieza.isEmpty()) {
            Block.popResource(sl, pos, pieza.copy());
            pieza = ItemStack.EMPTY;
        }
        if (!material.isEmpty() && pepitas > 0) {
            for (ItemStack stack : com.angel.erosionflow.temperatura.FundicionMetal
                    .crearPiezasConOxidacion(material, pepitas, tempC, sl.getGameTime(),
                            oxidacion, 0, 0)) {
                if (stack.isEmpty()) continue;
                if (estadoAcero != null && !estadoAcero.isEmpty()
                        && com.angel.erosionflow.cobre.EstadoAcero.esAcero(material)) {
                    com.angel.erosionflow.cobre.EstadoAcero.aplicar(stack, estadoAcero);
                }
                Block.popResource(sl, pos, stack);
            }
            pepitas = 0;
            material = "";
            estadoAcero = "";
            oxidacion = 0.0;
        }
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        termica.escribirNBT(tag);
        if (tieneMetal()) {
            tag.putString(TAG_MATERIAL, material);
            tag.putInt(TAG_PEPITAS, pepitas);
            tag.remove(TAG_MB);
            tag.putDouble(TAG_TEMP, tempC);
            if (estadoAcero != null && !estadoAcero.isEmpty()) tag.putString("EstadoAcero", estadoAcero);
            else tag.remove("EstadoAcero");
        } else {
            tag.remove(TAG_MATERIAL);
            tag.remove(TAG_PEPITAS);
            tag.remove(TAG_MB);
            tag.remove(TAG_TEMP);
            tag.remove("EstadoAcero");
        }
        if (oxidacion > 0.0) tag.putDouble("Oxidacion", oxidacion);
        else tag.remove("Oxidacion");
        if (!pieza.isEmpty()) tag.put("Pieza", pieza.save(new CompoundTag()));
        else tag.remove("Pieza");
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        termica.leerNBT(tag);
        material = tag.getString(TAG_MATERIAL);
        if (tag.contains(TAG_PEPITAS)) {
            pepitas = Math.max(0, Math.min(capacidadPepitas(), tag.getInt(TAG_PEPITAS)));
        } else if (tag.contains(TAG_MB)) {
            pepitas = Math.max(0, Math.min(capacidadPepitas(),
                    MetalPepitas.pepitasDesdeMb(tag.getDouble(TAG_MB), "molde")));
        } else {
            pepitas = 0;
        }
        tempC = tag.contains(TAG_TEMP) ? tag.getDouble(TAG_TEMP) : ModeloTemperatura.AMBIENTE_C;
        estadoAcero = tag.getString("EstadoAcero");
        pieza = tag.contains("Pieza") ? ItemStack.of(tag.getCompound("Pieza")) : ItemStack.EMPTY;
        oxidacion = tag.contains("Oxidacion") ? tag.getDouble("Oxidacion") : 0.0;
        if (!Double.isFinite(oxidacion)) oxidacion = 0.0;
        oxidacion = Math.max(0.0, Math.min(100.0, oxidacion));
        if (pepitas <= 0 || material.isEmpty()) {
            pepitas = 0;
            material = "";
            estadoAcero = "";
            if (pieza.isEmpty()) oxidacion = 0.0;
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
}
