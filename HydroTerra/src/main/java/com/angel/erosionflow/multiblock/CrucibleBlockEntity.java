package com.angel.erosionflow.multiblock;

import com.angel.erosionflow.blocks.CrucibleBlock;
import com.angel.erosionflow.config.EFConfig;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.registry.EFBlockEntities;
import com.angel.erosionflow.registry.EFFluids;
import com.angel.erosionflow.temperatura.AireForzado;
import com.angel.erosionflow.temperatura.CrisolLogica;
import com.angel.erosionflow.temperatura.DatosTermicos;
import com.angel.erosionflow.temperatura.FuentesCalor;
import com.angel.erosionflow.temperatura.MaquinaTermica;
import com.angel.erosionflow.temperatura.MetalPepitas;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import com.angel.erosionflow.temperatura.MotorCalor;
import com.angel.erosionflow.temperatura.TemperaturaLava;
import com.angel.erosionflow.temperatura.Termica;
import com.angel.erosionflow.temperatura.TermicaBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;

/**
 * Crisol (H3-F7 + H3-F15/F18): capacidad 162 pepitas (2,592 mB), cuenta
 * interna entera de pepitas con migración de NBT antiguo en mB. Funde metal
 * cargado con fuentes de calor y valida aleaciones H1-F3.
 */
public class CrucibleBlockEntity extends BlockEntity implements TermicaBlockEntity, MaquinaTermica,
        com.angel.erosionflow.cobre.FuenteFundido {
    public static final int CAPACIDAD_PEPITAS = MetalPepitas.PEPITAS_CRISOL;
    public static final double CAPACIDAD_MB = MetalPepitas.MB_CRISOL;

    public record Uso(boolean ok, int consumidos, String mensaje) {}

    private final DatosTermicos termica = new DatosTermicos();
    private double temperaturaC = ModeloTemperatura.AMBIENTE_C;
    private String cargaMaterial = "";
    private int cargaPepitas = 0;
    private String fundidoMaterial = "";
    private int fundidoPepitas = 0;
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

    public int contenidoPepitas() {
        return cargaPepitas + fundidoPepitas;
    }

    public double contenidoMb() {
        return MetalPepitas.mb(contenidoPepitas());
    }

    public String materialContenido() {
        return !cargaMaterial.isEmpty() ? cargaMaterial : fundidoMaterial;
    }

    public boolean tieneFundido() {
        return fundidoPepitas > 0 && !fundidoMaterial.isEmpty();
    }

    public int fundidoPepitas() {
        return fundidoPepitas;
    }

    public FluidStack fundido() {
        if (!tieneFundido()) return FluidStack.EMPTY;
        var fuente = EFFluids.fuenteFundida(fundidoMaterial);
        if (fuente == null || fuente.get() == null) return FluidStack.EMPTY;
        return new FluidStack(fuente.get(), (int) Math.round(MetalPepitas.mb(fundidoPepitas)));
    }

    public String combustibleId() {
        return combustibleId;
    }

    public String materialFundido() {
        return tieneFundido() ? fundidoMaterial : "";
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
                    ? EFConfig.CRISOL_REFRACTARIO_MAX_C.get() : 2000.0)
                : Math.max(200.0, EFConfig.CRISOL_TERRACOTA_MAX_C.get());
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
        int p = MetalPepitas.pepitasDesdeMb(mB, "crisol");
        if (p <= 0) return new Uso(false, 0, "Gota de metal inválida");
        if (contenidoPepitas() + p > CAPACIDAD_PEPITAS) {
            return new Uso(false, 0, "El crisol está lleno (" + (int) CAPACIDAD_MB + " mB)");
        }
        String actual = materialContenido();
        if (!actual.isEmpty() && !actual.equals(materialId)) {
            return new Uso(false, 0, "Mezcla rechazada: no se pueden mezclar gotas de metales distintos sin proporción de aleación");
        }
        if (fundidoPepitas <= 0) {
            fundidoMaterial = materialId;
            fundidoPepitas = p;
        } else {
            fundidoPepitas += p;
        }
        setChanged();
        return new Uso(true, 1, "Gota añadida: " + materialId + " (" + Math.round(MetalPepitas.mb(p)) + " mB)");
    }

    public Uso agregarMetal(String materialId, double masaItemMb, int cantidad, long ahora) {
        Material mat = Materiales.tablaActiva().porId(materialId).orElse(null);
        if (mat == null || !mat.esMetalElaborado()) {
            return new Uso(false, 0, "Ese material no es metal elaborado");
        }
        int pepitasItem = Math.max(1, MetalPepitas.pepitasDesdeMb(masaItemMb, "crisol"));
        int libre = CAPACIDAD_PEPITAS - contenidoPepitas();
        int caben = libre / pepitasItem;
        if (caben <= 0) return new Uso(false, 0, "El crisol está lleno");
        int n = Math.min(cantidad, caben);
        int pepitasNuevas = pepitasItem * n;
        double mBNuevo = MetalPepitas.mb(pepitasNuevas);
        String actual = materialContenido();
        double mBActual = contenidoMb();
        CrisolLogica.Mezcla mezcla = CrisolLogica.agregarMetal(actual, mBActual, materialId, mBNuevo);
        if (!mezcla.aceptada()) {
            return new Uso(false, 0, mezcla.detalle());
        }
        if (actual.isEmpty() || actual.equals(materialId)) {
            if (fundidoPepitas > 0 && (fundidoMaterial.isEmpty() || fundidoMaterial.equals(materialId))) {
                fundidoPepitas += pepitasNuevas;
            } else {
                cargaMaterial = materialId;
                cargaPepitas += pepitasNuevas;
            }
            setChanged();
            return new Uso(true, n, "Metal cargado: " + materialId + " (" + (int) (contenidoMb()) + " mB)");
        }
        // mezcla válida -> aleación
        String resultado = mezcla.material();
        int totalPepitas = MetalPepitas.redondearPepitas(mezcla.mB());
        if (fundidoPepitas > 0) {
            fundidoMaterial = resultado;
            cargaMaterial = "";
            cargaPepitas = 0;
            fundidoPepitas = totalPepitas;
        } else {
            cargaMaterial = resultado;
            cargaPepitas = totalPepitas;
            fundidoMaterial = "";
            fundidoPepitas = 0;
        }
        setChanged();
        return new Uso(true, n, "Aleación formada: " + resultado + " (" + (int) mezcla.mB() + " mB)");
    }

    /** H3-F18: verter desde el cucharón al crisol conservando las pepitas. */
    public Uso recibirDelCucharon(ItemStack cucharon, long ahora) {
        if (!com.angel.erosionflow.items.CucharonColada.lleno(cucharon)) {
            return new Uso(false, 0, "El cucharón está vacío");
        }
        String mat = com.angel.erosionflow.items.CucharonColada.material(cucharon);
        int pep = com.angel.erosionflow.items.CucharonColada.pepitas(cucharon);
        double temp = com.angel.erosionflow.items.CucharonColada.temperaturaC(cucharon);
        String estado = com.angel.erosionflow.items.CucharonColada.estadoAcero(cucharon);
        String actual = materialContenido();
        if (!actual.isEmpty() && !actual.equals(mat)) {
            return new Uso(false, 0, "El crisol ya contiene otro metal");
        }
        int libre = CAPACIDAD_PEPITAS - contenidoPepitas();
        int mov = Math.min(pep, Math.max(0, libre));
        if (mov <= 0) return new Uso(false, 0, "El crisol está lleno");
        if (fundidoPepitas > 0) {
            double tNueva = (fundidoPepitas * temperaturaC + mov * temp) / (double) (fundidoPepitas + mov);
            temperaturaC = Math.max(temperaturaC, tNueva);
            fundidoPepitas += mov;
        } else if (cargaPepitas > 0 && cargaMaterial.equals(mat)) {
            cargaPepitas += mov;
        } else {
            fundidoMaterial = mat;
            fundidoPepitas = mov;
            temperaturaC = Math.max(temperaturaC, temp);
        }
        int resto = pep - mov;
        if (resto > 0) {
            com.angel.erosionflow.items.CucharonColada.setContenidoPepitas(
                    cucharon, mat, resto, temp, estado);
        } else {
            com.angel.erosionflow.items.CucharonColada.vaciar(cucharon);
        }
        termica.fijar(temperaturaC, ahora);
        setChanged();
        return new Uso(true, mov, "Cucharón vertido: " + Math.round(MetalPepitas.mb(mov)) + " mB");
    }

    /** H3-F18: llenar el cucharón con metal fundido del crisol. */
    public Uso llenarCucharon(ItemStack cucharon, long ahora) {
        if (!tieneFundido()) return new Uso(false, 0, "El crisol no tiene metal fundido");
        if (com.angel.erosionflow.items.CucharonColada.lleno(cucharon)) {
            return new Uso(false, 0, "El cucharón ya está lleno");
        }
        int mov = Math.min(fundidoPepitas, com.angel.erosionflow.items.CucharonColada.PEPITAS_CAPACIDAD);
        if (mov <= 0) return new Uso(false, 0, "El crisol no tiene metal fundido");
        Material mat = Materiales.tablaActiva().porId(fundidoMaterial).orElse(null);
        double t = Math.max(temperaturaC, mat == null ? temperaturaC : mat.fusionMaxC());
        com.angel.erosionflow.items.CucharonColada.setContenidoPepitas(
                cucharon, fundidoMaterial, mov, t, "");
        fundidoPepitas -= mov;
        if (fundidoPepitas <= 0) { fundidoPepitas = 0; fundidoMaterial = ""; }
        setChanged();
        return new Uso(true, mov, "Cucharón lleno: " + Math.round(MetalPepitas.mb(mov)) + " mB");
    }

    public Uso verterBloque(ServerLevel sl, BlockPos pos) {
        if (!tieneFundido() || fundidoPepitas < MetalPepitas.PEPITAS_BLOQUE) {
            return new Uso(false, 0, "Se necesitan 1,296 mB para verter un bloque");
        }
        String mat = fundidoMaterial;
        fundidoPepitas -= MetalPepitas.PEPITAS_BLOQUE;
        if (fundidoPepitas <= 0) {
            fundidoPepitas = 0;
            fundidoMaterial = "";
        }
        setChanged();
        return new Uso(true, 1, "Vertido: 1,296 mB de " + mat);
    }

    /** Extrae hasta {@code maxMb} de fundido del mismo material (redondeado a pepitas). */
    public FluidStack extraerFundido(String material, double maxMb, long ahora) {
        if (!tieneFundido() || maxMb <= 0) return FluidStack.EMPTY;
        if (!material.isEmpty() && !material.equals(fundidoMaterial)) return FluidStack.EMPTY;
        int pedidas = MetalPepitas.redondearPepitas(maxMb);
        int n = Math.min(fundidoPepitas, pedidas);
        if (n <= 0) return FluidStack.EMPTY;
        var fuente = EFFluids.fuenteFundida(fundidoMaterial);
        if (fuente == null || fuente.get() == null) return FluidStack.EMPTY;
        FluidStack copia = new FluidStack(fuente.get(), (int) Math.round(MetalPepitas.mb(n)));
        Material mat = Materiales.tablaActiva().porId(fundidoMaterial).orElse(null);
        double t = Math.max(temperaturaC, mat == null ? temperaturaC : mat.fusionMaxC());
        Termica.escribirTemperaturaFluido(copia, t, ahora);
        fundidoPepitas -= n;
        if (fundidoPepitas <= 0) {
            fundidoPepitas = 0;
            fundidoMaterial = "";
        }
        setChanged();
        return copia;
    }

    public void soltarContenido(ServerLevel sl, BlockPos pos) {
        String mat = materialContenido();
        int total = contenidoPepitas();
        if (mat.isEmpty() || total <= 0) return;
        for (ItemStack stack : com.angel.erosionflow.temperatura.FundicionMetal
                .crearPiezas(mat, total, temperaturaC, sl.getGameTime())) {
            if (!stack.isEmpty()) Block.popResource(sl, pos, stack);
        }
        cargaMaterial = ""; cargaPepitas = 0; fundidoMaterial = ""; fundidoPepitas = 0;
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
        boolean activo = contenidoPepitas() > 0 || combustibleRestante > 0 || temperaturaC > ambiente + 0.5;
        if (!activo) return;
        ultimoMaxC = maxUso();
        double fuente = fuenteCalor(sl, pos, ahora);
        ultimoObjetivo = Math.min(fuente, ultimoMaxC);
        if (combustibleRestante > 0) combustibleRestante--;
        if (teniaCombustible != (combustibleRestante > 0)) {
            com.angel.erosionflow.atmos.RegistroEmisores.actualizar(sl, pos);
        } else if (combustibleRestante > 0 && sl.getGameTime() % 20 == 0) {
            com.angel.erosionflow.atmos.RegistroEmisores.actualizar(sl, pos);
        }
        double vel = EFConfig.velocidadTermica();
        double nuevaTemp = CrisolLogica.avanzarTemperatura(temperaturaC, fuente, ultimoMaxC, 1, tauCrisol(), vel);
        boolean cambio = Math.abs(nuevaTemp - temperaturaC) > 1e-4;
        temperaturaC = nuevaTemp;
        termica.fijar(temperaturaC, ahora);
        // fusión del metal cargado
        if (!cargaMaterial.isEmpty() && cargaPepitas > 0) {
            Material mat = Materiales.tablaActiva().porId(cargaMaterial).orElse(null);
            if (mat != null && CrisolLogica.fusionCompleta(temperaturaC, mat.fusionMaxC())) {
                if (fundidoPepitas <= 0) {
                    fundidoMaterial = cargaMaterial;
                    fundidoPepitas = cargaPepitas;
                } else if (fundidoMaterial.equals(cargaMaterial)) {
                    fundidoPepitas += cargaPepitas;
                }
                cargaMaterial = ""; cargaPepitas = 0;
                cambio = true;
            }
        }
        // solidificar de vuelta a carga si enfría sin fuente ni combustible
        if (fundidoPepitas > 0) {
            Material mat = Materiales.tablaActiva().porId(fundidoMaterial).orElse(null);
            if (mat != null && CrisolLogica.solidifica(temperaturaC, mat.fusionC()) && combustibleRestante <= 0
                    && fuente <= ambiente + 0.5) {
                cargaMaterial = fundidoMaterial;
                cargaPepitas = fundidoPepitas;
                fundidoMaterial = "";
                fundidoPepitas = 0;
                cambio = true;
            }
        }
        if (cambio || combustibleRestante > 0) setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        termica.escribirNBT(tag);
        tag.putDouble("TempC", temperaturaC);
        if (cargaPepitas > 0 && !cargaMaterial.isEmpty()) {
            tag.putString("CargaMaterial", cargaMaterial);
            tag.putInt("CargaPepitas", cargaPepitas);
        } else {
            tag.remove("CargaMaterial");
            tag.remove("CargaPepitas");
        }
        tag.remove("CargaMb");
        if (fundidoPepitas > 0 && !fundidoMaterial.isEmpty()) {
            tag.putString("FundidoMaterial", fundidoMaterial);
            tag.putInt("FundidoPepitas", fundidoPepitas);
        } else {
            tag.remove("FundidoMaterial");
            tag.remove("FundidoPepitas");
        }
        tag.remove("Fundido");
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
        if (tag.contains("CargaPepitas")) {
            cargaPepitas = Math.max(0, tag.getInt("CargaPepitas"));
        } else if (tag.contains("CargaMb")) {
            cargaPepitas = Math.max(0, MetalPepitas.pepitasDesdeMb(tag.getDouble("CargaMb"), "crisol"));
        } else {
            cargaPepitas = 0;
        }
        fundidoMaterial = tag.getString("FundidoMaterial");
        if (tag.contains("FundidoPepitas")) {
            fundidoPepitas = Math.max(0, tag.getInt("FundidoPepitas"));
        } else if (tag.contains("Fundido")) {
            CompoundTag f = tag.getCompound("Fundido");
            double mbLegacy = f.getDouble("Amount");
            fundidoPepitas = Math.max(0, MetalPepitas.pepitasDesdeMb(mbLegacy, "crisol"));
            if (fundidoMaterial.isEmpty()) fundidoMaterial = f.getString("Fluid");
        } else {
            fundidoPepitas = 0;
        }
        if (cargaPepitas <= 0) { cargaPepitas = 0; cargaMaterial = ""; }
        if (fundidoPepitas <= 0) { fundidoPepitas = 0; fundidoMaterial = ""; }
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
