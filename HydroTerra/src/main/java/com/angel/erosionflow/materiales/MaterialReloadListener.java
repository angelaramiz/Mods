package com.angel.erosionflow.materiales;

import com.angel.erosionflow.ErosionFlow;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.Map;
import java.util.TreeMap;

/**
 * Recargador de Forge para {@code data/<namespace>/materiales/*.json}
 * (H1-F4). Se ejecuta en cada carga de datapacks y en {@code /reload}; deja
 * la nueva tabla activa de forma atómica y registra cada error con claridad,
 * sin tumbar el servidor.
 */
public class MaterialReloadListener extends SimpleJsonResourceReloadListener {

    /** Carpeta del datapack que contiene un JSON por material. */
    public static final String CARPETA = "materiales";

    public MaterialReloadListener() {
        super(new Gson(), CARPETA);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> objetos,
                         ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<String, String> recursos = new TreeMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> e : objetos.entrySet()) {
            recursos.put(e.getKey().toString(), e.getValue().toString());
        }
        CargadorMateriales.Resultado resultado =
                CargadorMateriales.cargar(Materiales.tablaPorDefecto(), recursos);
        Materiales.reemplazarActiva(resultado.tabla());
        for (String error : resultado.errores()) {
            ErosionFlow.LOGGER.error("ErosionFlow materiales: {}", error);
        }
        ErosionFlow.LOGGER.info(
                "ErosionFlow: tabla de materiales cargada desde datapack ({} recursos, {} aplicados, {} rechazados, {} materiales activos)",
                resultado.totalRecursos(), resultado.aplicados(), resultado.rechazados(),
                resultado.tabla().tamano());
    }
}
