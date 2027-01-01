package com.angel.erosionflow.canales;

import com.angel.erosionflow.temperatura.ModeloTemperatura;
import net.minecraft.nbt.CompoundTag;

/**
 * Datos por bloque de un canal de colada (H3-F11): material, mB, temperatura,
 * estado del acero y tapón solidificado. Solo hay datos activos mientras el
 * canal contiene metal o un tapón; al vaciarse se eliminan también del NBT.
 */
public final class CanalColadaDatos {
    public static final String K_MATERIAL = "CanalMaterial";
    public static final String K_MB = "CanalMb";
    public static final String K_TEMP = "CanalTempC";
    public static final String K_TAPON = "CanalTapon";
    public static final String K_ESTADO = "CanalEstadoAcero";

    private String material = "";
    private double mb = 0;
    private double tempC = ModeloTemperatura.AMBIENTE_C;
    private boolean tapon = false;
    private String estadoAcero = "";

    public String material() { return material; }
    public double mb() { return mb; }
    public double tempC() { return tempC; }
    public boolean tapon() { return tapon; }
    public String estadoAcero() { return estadoAcero; }

    public void fijar(String materialNuevo, double mbNuevo, double tempNuevo, String estadoNuevo) {
        if (materialNuevo == null || materialNuevo.isEmpty() || mbNuevo <= 1e-9) {
            limpiar();
            return;
        }
        this.material = materialNuevo;
        this.mb = mbNuevo;
        this.tempC = Double.isFinite(tempNuevo) ? tempNuevo : ModeloTemperatura.AMBIENTE_C;
        this.estadoAcero = estadoNuevo == null ? "" : estadoNuevo;
        this.tapon = false;
    }

    public void fijarTemperatura(double tempNueva) {
        if (Double.isFinite(tempNueva)) this.tempC = tempNueva;
    }

    /** Solidifica el metal dentro del canal: se convierte en tapón que lo bloquea. */
    public void solidificar() {
        if (material == null || material.isEmpty() || mb <= 1e-9) return;
        this.tapon = true;
    }

    public void limpiar() {
        material = "";
        mb = 0;
        tempC = ModeloTemperatura.AMBIENTE_C;
        tapon = false;
        estadoAcero = "";
    }

    public boolean tieneMetalLiquido() {
        return !tapon && material != null && !material.isEmpty() && mb > 1e-9;
    }

    /** Datos activos = metal líquido o tapón solidificado recuperable. */
    public boolean tieneDatosActivos() {
        return (material != null && !material.isEmpty() && mb > 1e-9);
    }

    public FlujoCanales.Celda aCelda() {
        FlujoCanales.Celda c = new FlujoCanales.Celda(FlujoCanales.CANAL, CanalColadaLogica.capacidad());
        c.material = material;
        c.mb = mb;
        c.tempC = tempC;
        c.tapon = tapon;
        c.estadoAcero = estadoAcero;
        return c;
    }

    public void desdeCelda(FlujoCanales.Celda c) {
        if (c == null || !FlujoCanales.CANAL.equals(c.tipo)) {
            limpiar();
            return;
        }
        if (c.material == null || c.material.isEmpty() || c.mb <= 1e-9) {
            limpiar();
            return;
        }
        this.material = c.material;
        this.mb = c.mb;
        this.tempC = c.tempC;
        this.tapon = c.tapon;
        this.estadoAcero = c.estadoAcero == null ? "" : c.estadoAcero;
    }

    /** Escribe solo si hay datos activos; si está vacío elimina sus claves del tag. */
    public void escribirNBT(CompoundTag tag) {
        if (tag == null) return;
        if (!tieneDatosActivos()) {
            limpiarNBT(tag);
            return;
        }
        tag.putString(K_MATERIAL, material);
        tag.putDouble(K_MB, mb);
        tag.putDouble(K_TEMP, tempC);
        if (estadoAcero != null && !estadoAcero.isEmpty()) tag.putString(K_ESTADO, estadoAcero);
        else tag.remove(K_ESTADO);
        if (tapon) tag.putBoolean(K_TAPON, true);
        else tag.remove(K_TAPON);
    }

    public static void limpiarNBT(CompoundTag tag) {
        if (tag == null) return;
        tag.remove(K_MATERIAL);
        tag.remove(K_MB);
        tag.remove(K_TEMP);
        tag.remove(K_TAPON);
        tag.remove(K_ESTADO);
    }

    public void leerNBT(CompoundTag tag) {
        limpiar();
        if (tag == null || !tag.contains(K_MATERIAL)) return;
        String mat = tag.getString(K_MATERIAL);
        double m = tag.getDouble(K_MB);
        if (mat.isEmpty() || m <= 1e-9 || !Double.isFinite(m)) {
            limpiar();
            return;
        }
        material = mat;
        mb = m;
        tempC = tag.contains(K_TEMP) ? tag.getDouble(K_TEMP) : ModeloTemperatura.AMBIENTE_C;
        if (!Double.isFinite(tempC)) tempC = ModeloTemperatura.AMBIENTE_C;
        tapon = tag.getBoolean(K_TAPON);
        estadoAcero = tag.getString(K_ESTADO);
    }

    public static CanalColadaDatos deNBT(CompoundTag tag) {
        CanalColadaDatos d = new CanalColadaDatos();
        d.leerNBT(tag);
        return d;
    }
}
