package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.blocks.MoldBlock;
import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.items.ItemGotaFundida;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.registry.EFBlockEntities;
import com.angel.erosionflow.temperatura.CrisolLogica;
import com.angel.erosionflow.temperatura.DatosTermicos;
import com.angel.erosionflow.temperatura.FormasMetal;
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

/** Molde de lingote, lámina o bloque (H3-F7). */
public class MoldBlockEntity extends BlockEntity implements TermicaBlockEntity,
        com.angel.erosionflow.cobre.DestinoFundido {
    private final DatosTermicos termica = new DatosTermicos();
    private String material = "";
    private double mB = 0;
    private double tempC = ModeloTemperatura.AMBIENTE_C;
    private ItemStack pieza = ItemStack.EMPTY;
    private String estadoAcero = "";

    public MoldBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.MOLD.get(), pos, state);
    }

    @Override
    public DatosTermicos datosTermicos() {
        return termica;
    }

    public String material() { return material; }
    public double mB() { return mB; }
    public double tempC() { return tempC; }
    public ItemStack pieza() { return pieza; }
    public boolean tienePieza() { return !pieza.isEmpty(); }
    public boolean tieneMetal() { return !material.isEmpty() && mB > 0; }
    public String estadoAcero() { return estadoAcero; }

    public double capacidad() {
        return getBlockState().getBlock() instanceof MoldBlock m ? m.capacidadMb() : 144.0;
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
        return Math.max(0, capacidad() - mB);
    }

    /**
     * H3-F11: recibe metal de un canal de colada, conservando mB y
     * temperatura (media ponderada con lo que ya hubiera en el molde).
     */
    @Override
    public double recibirFundido(String materialNuevo, double mbNuevo, double tempNuevo,
                                 String estadoNuevo, long ahora) {
        if (!pieza.isEmpty() || materialNuevo == null || materialNuevo.isEmpty() || mbNuevo <= 0
                || !Double.isFinite(tempNuevo)) return 0;
        if (!material.isEmpty() && !material.equals(materialNuevo)) return 0;
        double espacio = Math.max(0, capacidad() - mB);
        double aceptado = Math.min(mbNuevo, espacio);
        if (aceptado <= 1e-9) return 0;
        boolean vacio = mB <= 1e-9 || material.isEmpty();
        if (vacio) {
            material = materialNuevo;
            tempC = tempNuevo;
            estadoAcero = estadoNuevo == null ? "" : estadoNuevo;
        } else {
            tempC = (mB * tempC + aceptado * tempNuevo) / (mB + aceptado);
            if ((estadoAcero == null || estadoAcero.isEmpty()) && estadoNuevo != null && !estadoNuevo.isEmpty()) {
                estadoAcero = estadoNuevo;
            }
        }
        mB += aceptado;
        termica.fijar(tempC, ahora);
        setChanged();
        if (level instanceof ServerLevel sl) sync(sl, getBlockPos());
        return aceptado;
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
        double cap = capacidad();
        if (com.angel.erosionflow.cobre.ColadaLogica.lleno(mB, cap)) return "El molde ya está lleno";
        String matCrisol = crisol.materialFundido();
        if (!material.isEmpty() && !material.equals(matCrisol)) {
            return "El molde ya contiene otro metal";
        }
        double falta = com.angel.erosionflow.cobre.ColadaLogica.falta(mB, cap);
        FluidStack extraido = crisol.extraerFundido(matCrisol, falta, ahora);
        if (extraido.isEmpty()) return "No hay metal fundido suficiente en el crisol";
        if (material.isEmpty()) material = matCrisol;
        double tEntrada = Termica.leerTemperaturaFluido(extraido, ahora);
        tempC = Math.max(tempC, tEntrada);
        mB += extraido.getAmount();
        termica.fijar(tempC, ahora);
        setChanged();
        sync(sl, pos);
        if (mB >= cap - 1e-6) {
            return "Molde lleno (" + (int) Math.round(mB) + " mB de " + material + "); enfriando";
        }
        return "Vertido " + extraido.getAmount() + " mB (" + (int) Math.round(mB) + "/" + (int) cap + ")";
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
        tempC = ModeloTemperatura.enfriar(tempC, ModeloTemperatura.AMBIENTE_C, 1, tauMolde() / vel);
        termica.fijar(tempC, ahora);
        double cap = capacidad();
        if (com.angel.erosionflow.cobre.ColadaLogica.lleno(mB, cap)
                && com.angel.erosionflow.cobre.ColadaLogica.solidifica(tempC, mat.fusionC())) {
            String itemId = com.angel.erosionflow.cobre.ColadaLogica.itemResultante(
                    state.getBlock() instanceof MoldBlock m ? m.tipo() : MoldBlock.Tipo.LINGOTE, material);
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(itemId));
            if (item != null) {
                pieza = new ItemStack(item, 1);
                Termica.escribirTemperaturaItem(pieza, tempC, ahora);
                if (estadoAcero != null && !estadoAcero.isEmpty()
                        && com.angel.erosionflow.cobre.EstadoAcero.esAcero(material)) {
                    com.angel.erosionflow.cobre.EstadoAcero.aplicar(pieza, estadoAcero);
                }
            }
            mB = 0;
            estadoAcero = "";
            setChanged();
            sync(sl, pos);
        }
    }

    public void soltarContenido(ServerLevel sl, BlockPos pos) {
        if (!pieza.isEmpty()) {
            Block.popResource(sl, pos, pieza.copy());
            pieza = ItemStack.EMPTY;
        }
        if (!material.isEmpty() && mB > 0) {
            for (CrisolLogica.Pieza p : CrisolLogica.descomponer(material, mB)) {
                if (p.gota()) {
                    Block.popResource(sl, pos, ItemGotaFundida.crear(material, p.masaGotaMb()));
                } else {
                    Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(p.itemId()));
                    if (item != null) {
                        ItemStack stack = new ItemStack(item, p.cantidad());
                        if (estadoAcero != null && !estadoAcero.isEmpty()
                                && com.angel.erosionflow.cobre.EstadoAcero.esAcero(material)) {
                            com.angel.erosionflow.cobre.EstadoAcero.aplicar(stack, estadoAcero);
                        }
                        Block.popResource(sl, pos, stack);
                    }
                }
            }
            mB = 0;
            material = "";
            estadoAcero = "";
        }
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        termica.escribirNBT(tag);
        tag.putString("Material", material);
        tag.putDouble("Mb", mB);
        tag.putDouble("TempC", tempC);
        if (estadoAcero != null && !estadoAcero.isEmpty()) tag.putString("EstadoAcero", estadoAcero);
        if (!pieza.isEmpty()) tag.put("Pieza", pieza.save(new CompoundTag()));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        termica.leerNBT(tag);
        material = tag.getString("Material");
        mB = tag.getDouble("Mb");
        tempC = tag.contains("TempC") ? tag.getDouble("TempC") : ModeloTemperatura.AMBIENTE_C;
        estadoAcero = tag.getString("EstadoAcero");
        pieza = tag.contains("Pieza") ? ItemStack.of(tag.getCompound("Pieza")) : ItemStack.EMPTY;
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
