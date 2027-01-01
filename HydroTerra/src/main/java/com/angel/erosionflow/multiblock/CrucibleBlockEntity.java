package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.blocks.CrucibleBlock;
import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.materiales.AsociacionMaterial;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.materiales.FormaMaterial;
import com.angel.erosionflow.registry.EFBlockEntities;
import com.angel.erosionflow.registry.EFFluids;
import com.angel.erosionflow.temperatura.AireForzado;
import com.angel.erosionflow.temperatura.CrisolLogica;
import com.angel.erosionflow.temperatura.DatosTermicos;
import com.angel.erosionflow.temperatura.FuentesCalor;
import com.angel.erosionflow.temperatura.MaquinaTermica;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import com.angel.erosionflow.temperatura.MotorCalor;
import com.angel.erosionflow.temperatura.TemperaturaLava;
import com.angel.erosionflow.temperatura.TemperaturaMundo;
import com.angel.erosionflow.temperatura.Termica;
import com.angel.erosionflow.temperatura.TermicaBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

public class CrucibleBlockEntity extends BlockEntity implements TermicaBlockEntity, MaquinaTermica,
        com.angel.erosionflow.cobre.FuenteFundido {
    public static final double CAPACIDAD_MB = 2592.0;

    public record Uso(boolean ok, int consumidos, String mensaje) {}

    private final DatosTermicos termica = new DatosTermicos();
    private double temperaturaC = ModeloTemperatura.AMBIENTE_C;
    private String cargaMaterial = "";
    private double cargaMb = 0;
    private String fundidoMaterial = "";
    private FluidStack fundido = FluidStack.EMPTY;
    private int combustibleRestante = 0;
    private String combustibleId = "";
    private double ultimoObjetivo = ModeloTemperatura.AMBIENTE_C;
    private double ultimoMaxC = 1100.0;

    public CrucibleBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.CRUCIBLE.get(), pos, state);
    }

    @Override
    public DatosTermicos datosTermicos() {
        return termica;
    }

    public double temperaturaC() {
        return temperaturaC;
    }

    public double contenidoMb() {
        return cargaMb + (fundido.isEmpty() ? 0 : fundido.getAmount());
    }

    public String materialContenido() {
        return !cargaMaterial.isEmpty() ? cargaMaterial : fundidoMaterial;
    }

    public boolean tieneFundido() {
        return !fundido.isEmpty() && fundido.getAmount() > 0;
    }

    public FluidStack fundido() {
        return fundido.copy();
    }

    public String combustibleId() {
        return combustibleId;
    }

    public String materialFundido() {
        return fundido.isEmpty() ? "" : fundidoMaterial;
    }

    public int combustibleRestante() {
        return combustibleRestante;
    }

    private boolean refractario() {
        return getBlockState().getBlock() instanceof CrucibleBlock c && c.esRefractario();
    }

    private double maxUso() {
        return refractario()
                ? Math.max(1200.0, EFConfig.velocidadTermica() >= 0
                    ? com.angel.erosionflow.config.EFConfig.CRISOL_REFRACTARIO_MAX_C.get() : 2000.0)
                : Math.max(200.0, com.angel.erosionflow.config.EFConfig.CRISOL_TERRACOTA_MAX_C.get());
    }

    @Override
    public double temperaturaMaximaC() {
        return ultimoMaxC;
    }

    @Override
    public double temperaturaObjetivoC() {
        return ultimoObjetivo;
    }

    private static int duracionCombustible() {
        try {
            return Math.max(20, EFConfig.COMBUSTIBLE_CRISOL_TICKS.get());
        } catch (RuntimeException | LinkageError e) {
            return 2400;
        }
    }

    private static double tauCrisol() {
        try {
            return Math.max(5.0, EFConfig.TAU_CRISOL_TICKS.get());
        } catch (RuntimeException | LinkageError e) {
            return 40.0;
        }
    }

    private FluidStack crearFluido(String materialId, double mB, double tempC, long ahora) {
        var fuente = EFFluids.fuenteFundida(materialId);
        if (fuente == null || fuente.get() == null) return FluidStack.EMPTY;
        FluidStack fs = new FluidStack(fuente.get(), (int) Math.round(mB));
        Termica.escribirTemperaturaFluido(fs, tempC, ahora);
        return fs;
    }

    public Uso cargarCombustible(String itemId, ItemStack stack) {
        if (FuentesCalor.tipoDeCombustible(itemId) == null) {
            return new Uso(false, 0, "Ese ítem no es combustible");
        }
        combustibleId = itemId;
        combustibleRestante = Math.min(24000, combustibleRestante + duracionCombustible());
        stack.shrink(1);
        if (getLevel() instanceof ServerLevel sl && getBlockPos() != null) {
            com.angel.erosionflow.atmos.RegistroEmisores.actualizar(sl, getBlockPos());
        }
        setChanged();
        return new Uso(true, 1, "Combustible cargado: " + itemId.replace("erosionflow:", "")
                .replace("minecraft:", ""));
    }

    public Uso agregarGota(String materialId, double mB, long ahora) {
        Material mat = Materiales.tablaActiva().porId(materialId).orElse(null);
        if (mat == null || !mat.esMetalElaborado()) {
            return new Uso(false, 0, "Gota de metal inválida");
        }
        if (contenidoMb() + mB > CAPACIDAD_MB + 1e-6) {
            return new Uso(false, 0, "El crisol está lleno (" + (int) CAPACIDAD_MB + " mB)");
        }
        String actual = materialContenido();
        if (!actual.isEmpty() && !actual.equals(materialId)) {
            return new Uso(false, 0, "Mezcla rechazada: no se pueden mezclar gotas de metales distintos sin proporción de aleación");
        }
        if (fundido.isEmpty()) {
            fundidoMaterial = materialId;
            fundido = crearFluido(materialId, mB, Math.max(temperaturaC, mat.fusionMaxC()), ahora);
        } else {
            FluidStack copia = fundido.copy();
            Termica.escribirTemperaturaFluido(copia, Math.max(temperaturaC, mat.fusionMaxC()), ahora);
            copia.setAmount((int) Math.round(fundido.getAmount() + mB));
            fundido = copia;
        }
        setChanged();
        return new Uso(true, 1, "Gota añadida: " + materialId + " (" + (int) mB + " mB)");
    }

    public Uso agregarMetal(String materialId, double masaItemMb, int cantidad, long ahora) {
        Material mat = Materiales.tablaActiva().porId(materialId).orElse(null);
        if (mat == null || !mat.esMetalElaborado()) {
            return new Uso(false, 0, "Ese material no es metal elaborado");
        }
        double libre = CAPACIDAD_MB - contenidoMb();
        int caben = (int) Math.floor(libre / masaItemMb + 1e-9);
        if (caben <= 0) return new Uso(false, 0, "El crisol está lleno");
        int n = Math.min(cantidad, caben);
        double mBNuevo = masaItemMb * n;
        String actual = materialContenido();
        double mBActual = contenidoMb();
        CrisolLogica.Mezcla mezcla = CrisolLogica.agregarMetal(actual, mBActual, materialId, mBNuevo);
        if (!mezcla.aceptada()) {
            return new Uso(false, 0, mezcla.detalle());
        }
        if (actual.isEmpty() || actual.equals(materialId)) {
            if (!fundido.isEmpty() && (fundidoMaterial.isEmpty() || fundidoMaterial.equals(materialId))) {
                FluidStack copia = fundido.copy();
                copia.setAmount((int) Math.round(fundido.getAmount() + mBNuevo));
                fundido = copia;
            } else {
                cargaMaterial = materialId;
                cargaMb += mBNuevo;
            }
            setChanged();
            return new Uso(true, n, "Metal cargado: " + materialId + " (" + (int) (contenidoMb()) + " mB)");
        }
        // mezcla válida -> aleación
        String resultado = mezcla.material();
        double total = mezcla.mB();
        if (!fundido.isEmpty()) {
            fundidoMaterial = resultado;
            cargaMaterial = "";
            cargaMb = 0;
            fundido = crearFluido(resultado, total, Math.max(temperaturaC, mat.fusionMaxC()), ahora);
        } else {
            cargaMaterial = resultado;
            cargaMb = total;
            fundidoMaterial = "";
            fundido = FluidStack.EMPTY;
        }
        setChanged();
        return new Uso(true, n, "Aleación formada: " + resultado + " (" + (int) total + " mB)");
    }

    public Uso verterBloque(ServerLevel sl, BlockPos pos) {
        if (!tieneFundido() || fundido.getAmount() < (int) ModeloTemperatura.MASA_BLOQUE_MB) {
            return new Uso(false, 0, "Se necesitan 1,296 mB para verter un bloque");
        }
        String mat = fundidoMaterial;
        FluidStack resto = fundido.copy();
        resto.setAmount(resto.getAmount() - (int) ModeloTemperatura.MASA_BLOQUE_MB);
        fundido = resto.getAmount() > 0 ? resto : FluidStack.EMPTY;
        if (fundido.isEmpty()) fundidoMaterial = "";
        setChanged();
        return new Uso(true, 1, "Vertido: 1,296 mB de " + mat);
    }

    /** Extrae hasta {@code maxMb} de fundido del mismo material para un molde. */
    public FluidStack extraerFundido(String material, double maxMb, long ahora) {
        if (!tieneFundido() || maxMb <= 0) return FluidStack.EMPTY;
        if (!material.isEmpty() && !material.equals(fundidoMaterial)) return FluidStack.EMPTY;
        int n = (int) Math.min(Math.round(maxMb), fundido.getAmount());
        if (n <= 0) return FluidStack.EMPTY;
        FluidStack copia = fundido.copy();
        copia.setAmount(n);
        Termica.escribirTemperaturaFluido(copia, Math.max(temperaturaC, Termica.temperaturaCrudaFluido(fundido)), ahora);
        FluidStack resto = fundido.copy();
        resto.setAmount(fundido.getAmount() - n);
        fundido = resto.getAmount() > 0 ? resto : FluidStack.EMPTY;
        if (fundido.isEmpty()) fundidoMaterial = "";
        setChanged();
        return copia;
    }

    public void soltarContenido(ServerLevel sl, BlockPos pos) {
        String mat = materialContenido();
        double total = contenidoMb();
        if (mat.isEmpty() || total <= 0) return;
        for (CrisolLogica.Pieza p : CrisolLogica.descomponer(mat, total)) {
            if (p.gota()) {
                Block.popResource(sl, pos, com.angel.erosionflow.items.ItemGotaFundida.crear(mat, p.masaGotaMb()));
            } else {
                Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(p.itemId()));
                if (item != null && item != Items.AIR) {
                    Block.popResource(sl, pos, new ItemStack(item, p.cantidad()));
                } else {
                    Block.popResource(sl, pos, com.angel.erosionflow.items.ItemGotaFundida.crear(mat, p.cantidad() * 144.0));
                }
            }
        }
        cargaMaterial = ""; cargaMb = 0; fundidoMaterial = ""; fundido = FluidStack.EMPTY;
        setChanged();
    }

    private double fuenteCalor(ServerLevel sl, BlockPos pos, long ahora) {
        double max = ModeloTemperatura.AMBIENTE_C;
        BlockPos abajo = pos.below();
        if (sl.isLoaded(abajo)) {
            BlockState b = sl.getBlockState(abajo);
            if (b.is(Blocks.CAMPFIRE) && b.hasProperty(CampfireBlock.LIT) && b.getValue(CampfireBlock.LIT)) {
                max = Math.max(max, FuentesCalor.maxFogata());
            } else if (b.is(Blocks.FIRE) || b.is(Blocks.SOUL_FIRE)) {
                max = Math.max(max, FuentesCalor.maxFogata());
            } else if (MotorCalor.esLava(b)) {
                max = Math.max(max, TemperaturaLava.temperatura(abajo.getY()));
            } else if (b.is(Blocks.MAGMA_BLOCK)) {
                max = Math.max(max, FuentesCalor.maxFogata());
            }
        }
        if (combustibleRestante > 0 && !combustibleId.isEmpty()) {
            boolean forzado = AireForzado.enVecindad(sl, pos, ahora);
            double f = FuentesCalor.maxParaCombustible(combustibleId, forzado);
            max = Math.max(max, f);
        }
        return max;
    }

    public void tick(ServerLevel sl, BlockPos pos, BlockState state, long ahora) {
        double ambiente = ModeloTemperatura.AMBIENTE_C;
        boolean teniaCombustible = combustibleRestante > 0;
        boolean activo = contenidoMb() > 0 || combustibleRestante > 0 || temperaturaC > ambiente + 0.5;
        if (!activo) return;
        ultimoMaxC = maxUso();
        double fuente = fuenteCalor(sl, pos, ahora);
        ultimoObjetivo = Math.min(fuente, ultimoMaxC);
        if (combustibleRestante > 0) combustibleRestante--;
        if (teniaCombustible != (combustibleRestante > 0)) {
            com.angel.erosionflow.atmos.RegistroEmisores.actualizar(sl, pos);
        } else if (combustibleRestante > 0 && sl.getGameTime() % 20 == 0) {
            // Refresco barato para crisoles cargados por NBT/comandos o migrados.
            com.angel.erosionflow.atmos.RegistroEmisores.actualizar(sl, pos);
        }
        double vel = EFConfig.velocidadTermica();
        double nuevaTemp = CrisolLogica.avanzarTemperatura(temperaturaC, fuente, ultimoMaxC, 1, tauCrisol(), vel);
        boolean cambio = Math.abs(nuevaTemp - temperaturaC) > 1e-4;
        temperaturaC = nuevaTemp;
        termica.fijar(temperaturaC, ahora);
        // fusión del metal cargado
        if (!cargaMaterial.isEmpty() && cargaMb > 0) {
            Material mat = Materiales.tablaActiva().porId(cargaMaterial).orElse(null);
            if (mat != null && CrisolLogica.fusionCompleta(temperaturaC, mat.fusionMaxC())) {
                if (fundido.isEmpty()) {
                    fundidoMaterial = cargaMaterial;
                    fundido = crearFluido(cargaMaterial, cargaMb, temperaturaC, ahora);
                } else if (fundidoMaterial.equals(cargaMaterial)) {
                    FluidStack copia = fundido.copy();
                    copia.setAmount((int) Math.round(fundido.getAmount() + cargaMb));
                    Termica.escribirTemperaturaFluido(copia, temperaturaC, ahora);
                    fundido = copia;
                }
                cargaMaterial = ""; cargaMb = 0;
                cambio = true;
            }
        }
        // actualizar temperatura del fundido / solidificar de vuelta a carga si enfría
        if (!fundido.isEmpty()) {
            Material mat = Materiales.tablaActiva().porId(fundidoMaterial).orElse(null);
            if (mat != null) {
                double tempFluido = Math.max(Termica.temperaturaCrudaFluido(fundido), temperaturaC);
                Termica.escribirTemperaturaFluido(fundido, temperaturaC, ahora);
                if (CrisolLogica.solidifica(temperaturaC, mat.fusionC()) && combustibleRestante <= 0
                        && fuente <= ambiente + 0.5) {
                    cargaMaterial = fundidoMaterial;
                    cargaMb = fundido.getAmount();
                    fundidoMaterial = "";
                    fundido = FluidStack.EMPTY;
                    cambio = true;
                }
            }
        }
        if (cambio || combustibleRestante > 0) setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        termica.escribirNBT(tag);
        tag.putDouble("TempC", temperaturaC);
        tag.putString("CargaMaterial", cargaMaterial);
        tag.putDouble("CargaMb", cargaMb);
        tag.putString("FundidoMaterial", fundidoMaterial);
        if (!fundido.isEmpty()) tag.put("Fundido", fundido.writeToNBT(new CompoundTag()));
        tag.putInt("CombustibleRestante", combustibleRestante);
        tag.putString("CombustibleId", combustibleId);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        termica.leerNBT(tag);
        temperaturaC = tag.contains("TempC") ? tag.getDouble("TempC")
                : (termica.presente() ? termica.temperaturaCruda() : ModeloTemperatura.AMBIENTE_C);
        cargaMaterial = tag.getString("CargaMaterial");
        cargaMb = tag.getDouble("CargaMb");
        fundidoMaterial = tag.getString("FundidoMaterial");
        fundido = tag.contains("Fundido")
                ? FluidStack.loadFluidStackFromNBT(tag.getCompound("Fundido")) : FluidStack.EMPTY;
        combustibleRestante = tag.getInt("CombustibleRestante");
        combustibleId = tag.getString("CombustibleId");
        ultimoObjetivo = temperaturaC;
        ultimoMaxC = maxUso();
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
