package com.angel.erosionflow.compat.jade;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.client.ClientCalorCache;
import com.angel.erosionflow.materiales.Material;
import com.angel.erosionflow.materiales.Materiales;
import com.angel.erosionflow.temperatura.FormatoTemperatura;
import com.angel.erosionflow.temperatura.MaquinaTermica;
import com.angel.erosionflow.temperatura.ModeloTemperatura;
import com.angel.erosionflow.temperatura.TemperaturaLava;
import com.angel.erosionflow.temperatura.TemperaturaMundo;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * Temperatura en Jade (H3-F2): bloques, BlockEntities, lava y fluidos en
 * tanques. En máquinas que implementan {@link MaquinaTermica} muestra
 * también máxima y objetivo. Sin Jade instalado esta clase no se carga.
 */
public class TemperaturaJade implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    public static final TemperaturaJade INSTANCE = new TemperaturaJade();

    private TemperaturaJade() {}

    @Override
    public ResourceLocation getUid() {
        return new ResourceLocation(ErosionFlow.MODID, "temperatura");
    }

    private static boolean esLava(BlockState state) {
        return state.is(Blocks.LAVA)
                || state.getFluidState().is(net.minecraft.world.level.material.Fluids.LAVA);
    }

    @Override
    public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
        Level level = accessor.getLevel();
        if (!(level instanceof ServerLevel sl)) return;
        BlockPos pos = accessor.getPosition();
        long ahora = sl.getGameTime();
        BlockState state = accessor.getBlockState();
        double t = TemperaturaMundo.getTemperatura(sl, pos, ahora);
        boolean lava = esLava(state);
        if (lava) t = TemperaturaLava.temperatura(pos.getY());
        BlockEntity be = accessor.getBlockEntity();
        if (be instanceof com.angel.erosionflow.multiblock.ClayKilnBlockEntity horno) {
            t = horno.temperaturaActual(sl, ahora);
        }
        boolean interesante = t > ModeloTemperatura.AMBIENTE_C + 0.5 || lava
                || be instanceof com.angel.erosionflow.temperatura.TermicaBlockEntity
                || be instanceof MaquinaTermica
                || be instanceof com.angel.erosionflow.fluid.BucketTank;
        if (interesante) {
            tag.putDouble("TempC", t);
        }
        if (be instanceof com.angel.erosionflow.fluid.BucketTank tank) {
            FluidStack fs = tank.stored();
            if (fs != null && !fs.isEmpty()) {
                tag.put("Fluido", fs.writeToNBT(new CompoundTag()));
                tag.putDouble("FluidoTempC", com.angel.erosionflow.temperatura.Termica
                        .leerTemperaturaFluido(fs, ahora));
            }
        }
        if (be instanceof MaquinaTermica m) {
            tag.putDouble("MaxC", m.temperaturaMaximaC());
            tag.putDouble("ObjetivoC", m.temperaturaObjetivoC());
        }
        // H3-F20 fix ronda 1: la oxidación vive en OxidacionMundo, no en el
        // NBT del bloque. Se envía siempre (aunque la temperatura no sea
        // "interesante") para que un bloque oxidado frío también la muestre;
        // el helper solo escribe la clave si el valor es > 0.
        com.angel.erosionflow.oxidacion.OxidacionJade.escribirDesdeMundo(
                tag, com.angel.erosionflow.oxidacion.OxidacionMundo.get(sl), pos);
    }

    private static Material materialDeBloque(BlockState state) {
        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        if (key == null) return null;
        String id = key.toString();
        if (key.getPath().startsWith("molten_")) {
            String mat = key.getPath().substring("molten_".length());
            return com.angel.erosionflow.client.ClientMaterialCache.tabla().porId(mat).orElse(null);
        }
        return Materiales.asociacionDe(id)
                .map(a -> com.angel.erosionflow.client.ClientMaterialCache.tabla()
                        .porId(a.materialId()).orElse(null))
                .orElse(null);
    }

    private static boolean esMetalLiquido(BlockState state, BlockEntity be) {
        ResourceLocation key = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        if (key != null && key.getPath().startsWith("molten_")) return true;
        if (be instanceof com.angel.erosionflow.multiblock.MoldBlockEntity m && m.tieneMetal()) return true;
        if (be instanceof com.angel.erosionflow.multiblock.CrucibleBlockEntity c && c.tieneFundido()) return true;
        return false;
    }

    private static Material materialDinamico(BlockState state, BlockEntity be) {
        if (be instanceof com.angel.erosionflow.multiblock.MoldBlockEntity m && m.tieneMetal()) {
            return com.angel.erosionflow.client.ClientMaterialCache.tabla().porId(m.material()).orElse(null);
        }
        if (be instanceof com.angel.erosionflow.multiblock.CrucibleBlockEntity c && c.tieneFundido()) {
            return com.angel.erosionflow.client.ClientMaterialCache.tabla().porId(c.materialFundido()).orElse(null);
        }
        return materialDeBloque(state);
    }

    private static net.minecraft.network.chat.Component lineaSegunEstado(double t, BlockState state, BlockEntity be) {
        Material mat = materialDinamico(state, be);
        return esMetalLiquido(state, be)
                ? FormatoTemperatura.lineaFundida(t, mat)
                : FormatoTemperatura.linea(t, mat);
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag tag = accessor.getServerData();
        BlockState state = accessor.getBlockState();
        BlockPos pos = accessor.getPosition();
        boolean mostrado = false;

        if (tag.contains("TempC")) {
            double t = tag.getDouble("TempC");
            if (esLava(state)) tooltip.add(FormatoTemperatura.linea(t, null));
            else tooltip.add(lineaSegunEstado(t, state, accessor.getBlockEntity()));
            mostrado = true;
        } else if (esLava(state)) {
            tooltip.add(FormatoTemperatura.linea(TemperaturaLava.temperatura(pos.getY()), null));
            mostrado = true;
        } else {
            ResourceLocation key = ForgeRegistries.BLOCKS.getKey(state.getBlock());
            boolean erosionflow = key != null && key.getNamespace().equals(ErosionFlow.MODID);
            boolean asociado = key != null && Materiales.asociacionDe(key.toString()).isPresent();
            if (erosionflow || asociado) {
                double t = ClientCalorCache.temperatura(pos);
                tooltip.add(lineaSegunEstado(t, state, accessor.getBlockEntity()));
                mostrado = true;
            }
        }

        if (tag.contains("Fluido")) {
            FluidStack fs = FluidStack.loadFluidStackFromNBT(tag.getCompound("Fluido"));
            if (fs != null && !fs.isEmpty()) {
                double t = tag.contains("FluidoTempC")
                        ? tag.getDouble("FluidoTempC") : ModeloTemperatura.AMBIENTE_C;
                Material mat = com.angel.erosionflow.temperatura.Termica.materialDeFluido(fs);
                tooltip.add(FormatoTemperatura.lineaFluido(t, mat));
            }
        }
        if (tag.contains("MaxC") || tag.contains("ObjetivoC")) {
            tooltip.add(FormatoTemperatura.lineaMaquina(tag.getDouble("MaxC"),
                    tag.getDouble("ObjetivoC")));
        }
        {
            // H3-F20 fix ronda 1: usa el tag del servidor (BlockEntities) o,
            // en bloques sin BlockEntity donde Jade no llama al proveedor
            // servidor, el caché cliente sincronizado. Nunca muestra 0/oro.
            double ox = com.angel.erosionflow.oxidacion.OxidacionJade.oxidacionParaTooltip(
                    tag, com.angel.erosionflow.client.ClientOxidacionCache.oxidacion(pos));
            if (ox > 0.0) tooltip.add(com.angel.erosionflow.temperatura.FormatoOxidacion.linea(ox));
        }
        if (state.getBlock() instanceof com.angel.erosionflow.blocks.CopperFrameBlock) {
            tooltip.add(net.minecraft.network.chat.Component.translatable("jade.erosionflow.marco_limites",
                    com.angel.erosionflow.cobre.MarcoCobreLogica.alturaMaxima(),
                    com.angel.erosionflow.cobre.MarcoCobreLogica.cargaMaxima(),
                    com.angel.erosionflow.cobre.ControladoresMarco.fmt(
                            com.angel.erosionflow.cobre.MarcoCobreLogica.limiteTemperatura()))
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }
}
