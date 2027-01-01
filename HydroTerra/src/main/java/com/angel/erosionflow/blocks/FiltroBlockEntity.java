package com.angel.erosionflow.blocks;

import com.angel.erosionflow.atmos.Emisiones;
import com.angel.erosionflow.atmos.Filtros;
import com.angel.erosionflow.registry.EFBlockEntities;
import com.angel.erosionflow.registry.EFItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Datos de un filtro (H6-F3): solo guarda algo cuando ha capturado
 * contaminantes. Al llenarse deja de capturar hasta que el jugador retira
 * los subproductos con clic derecho.
 */
public class FiltroBlockEntity extends BlockEntity {
    private static final String TAG_CARGA = "Carga";
    private static final String TAG_POLVO = "Polvo";
    private static final String TAG_SO2 = "SO2";
    private static final String TAG_CO = "CO";

    private int carga;
    private int capturadoPolvo;
    private int capturadoSO2;
    private int capturadoCO;

    public FiltroBlockEntity(BlockPos pos, BlockState state) {
        super(EFBlockEntities.FILTRO.get(), pos, state);
    }

    public Filtros.TipoFiltro tipo() {
        return getBlockState().getBlock() instanceof FiltroBlock f
                ? f.tipo() : Filtros.TipoFiltro.CENIZA;
    }

    public int carga() { return carga; }
    public int capturadoPolvo() { return capturadoPolvo; }
    public int capturadoSO2() { return capturadoSO2; }
    public int capturadoCO() { return capturadoCO; }
    public int capacidad() { return tipo().capacidad; }
    public boolean lleno() { return carga >= capacidad(); }
    public boolean tieneDatos() { return carga > 0 || capturadoPolvo > 0 || capturadoSO2 > 0 || capturadoCO > 0; }

    /** Captura una parte de las emisiones que pasan por el filtro y devuelve el resto. */
    public Emisiones.Tasa capturar(Emisiones.Tasa entrada) {
        if (entrada == null || entrada.vacia()) return entrada == null ? Emisiones.Tasa.VACIA : entrada;
        Filtros.Captura c = Filtros.capturar(tipo(), entrada, carga, capturadoPolvo, capturadoSO2, capturadoCO);
        if (c.carga() != carga || c.polvo() != capturadoPolvo || c.so2() != capturadoSO2 || c.co() != capturadoCO) {
            carga = c.carga();
            capturadoPolvo = c.polvo();
            capturadoSO2 = c.so2();
            capturadoCO = c.co();
            setChanged();
        }
        return c.restante();
    }

    /** Retira los subproductos acumulados y reinicia el filtro. */
    public List<ItemStack> retirar() {
        List<ItemStack> out = new ArrayList<>();
        int escoria = Filtros.escoriaDe(capturadoPolvo);
        int azufre = Filtros.azufreDe(capturadoSO2);
        if (escoria > 0) out.add(new ItemStack(EFItems.SLAG.get(), escoria));
        if (azufre > 0) out.add(new ItemStack(EFItems.SULFUR_RESIDUE.get(), azufre));
        carga = 0;
        capturadoPolvo = 0;
        capturadoSO2 = 0;
        capturadoCO = 0;
        setChanged();
        return out;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        // Solo los filtros que capturan algo guardan datos.
        if (!tieneDatos()) return;
        tag.putInt(TAG_CARGA, carga);
        tag.putInt(TAG_POLVO, capturadoPolvo);
        tag.putInt(TAG_SO2, capturadoSO2);
        tag.putInt(TAG_CO, capturadoCO);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        carga = tag.getInt(TAG_CARGA);
        capturadoPolvo = tag.getInt(TAG_POLVO);
        capturadoSO2 = tag.getInt(TAG_SO2);
        capturadoCO = tag.getInt(TAG_CO);
    }
}
