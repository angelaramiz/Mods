package com.angel.erosionflow.registry;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.fluid.DirtyWaterType;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Fluidos del mod. El agua sucia, la creosota y el vapor solo existen
 * como FluidStack en tanques y pipes (sin bloque ni cubo).
 */
public class EFFluids {
    private EFFluids() {}

    public static final DeferredRegister<FluidType> TYPES =
            DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, ErosionFlow.MODID);
    public static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(ForgeRegistries.Keys.FLUIDS, ErosionFlow.MODID);
    /** Bloques de metal fundido (fluidos en el mundo, H3-F6/F7). */
    public static final DeferredRegister<Block> MOLTEN_BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ErosionFlow.MODID);

    private static final Map<String, RegistryObject<? extends net.minecraft.world.level.material.FlowingFluid>> MOLTEN_SOURCE = new LinkedHashMap<>();
    private static final Map<String, RegistryObject<LiquidBlock>> MOLTEN_BLOCK = new LinkedHashMap<>();

    private static void registrarMetalFundido(String id, int color) {
        final RegistryObject<?>[] fuente = new RegistryObject<?>[1];
        final RegistryObject<?>[] flujo = new RegistryObject<?>[1];
        final RegistryObject<?>[] bloque = new RegistryObject<?>[1];
        final ForgeFlowingFluid.Properties[] props = new ForgeFlowingFluid.Properties[1];
        RegistryObject<FluidType> tipo = TYPES.register("molten_" + id,
                () -> new com.angel.erosionflow.fluid.MetalFundidoType(id, color));
        RegistryObject<net.minecraft.world.level.material.FlowingFluid> src = FLUIDS.register("molten_" + id,
                () -> new com.angel.erosionflow.fluid.MetalFundidoFluido.Fuente(props[0]));
        RegistryObject<net.minecraft.world.level.material.FlowingFluid> flow = FLUIDS.register("molten_" + id + "_flowing",
                () -> new com.angel.erosionflow.fluid.MetalFundidoFluido.Flujo(props[0]));
        fuente[0] = src; flujo[0] = flow;
        props[0] = new ForgeFlowingFluid.Properties(tipo,
                () -> (net.minecraft.world.level.material.FlowingFluid) fuente[0].get(),
                () -> (net.minecraft.world.level.material.FlowingFluid) flujo[0].get())
                .block(() -> (LiquidBlock) bloque[0].get())
                .slopeFindDistance(2).levelDecreasePerBlock(2).tickRate(10);
        RegistryObject<LiquidBlock> blk = MOLTEN_BLOCKS.register("molten_" + id,
                () -> new com.angel.erosionflow.blocks.MoltenMetalBlock(id,
                        () -> (net.minecraft.world.level.material.FlowingFluid) src.get()));
        bloque[0] = blk;
        MOLTEN_SOURCE.put(id, src);
        MOLTEN_BLOCK.put(id, blk);
    }

    static {
        registrarMetalFundido("copper", 0xFFD1742E);
        registrarMetalFundido("tin", 0xFFB0BCC4);
        registrarMetalFundido("lead", 0xFF667080);
        registrarMetalFundido("zinc", 0xFF96A8B6);
        registrarMetalFundido("silver", 0xFFD6DCE4);
        registrarMetalFundido("gold", 0xFFE6BE46);
        registrarMetalFundido("iron", 0xFF96563A);
        registrarMetalFundido("aluminum", 0xFFC4CCD2);
        registrarMetalFundido("bronze", 0xFFBE743A);
        registrarMetalFundido("brass", 0xFFD2AC42);
        registrarMetalFundido("steel", 0xFF74808E);
    }

    /** Bloque de fluido fundido para un material (null si no es metal fundible). */
    public static LiquidBlock bloqueFundido(String materialId) {
        if (materialId == null) return null;
        RegistryObject<LiquidBlock> r = MOLTEN_BLOCK.get(materialId);
        return r == null ? null : r.get();
    }

    public static RegistryObject<? extends net.minecraft.world.level.material.FlowingFluid> fuenteFundida(String materialId) {
        return MOLTEN_SOURCE.get(materialId);
    }

    /** Todos los bloques de metal fundido registrados (para el BlockEntity común). */
    public static Block[] todosBloquesFundidos() {
        return MOLTEN_BLOCK.values().stream().map(RegistryObject::get).toArray(Block[]::new);
    }

    public static final RegistryObject<FluidType> DIRTY_WATER_TYPE =
            TYPES.register("dirty_water", DirtyWaterType::new);

    private static ForgeFlowingFluid.Properties props() {
        return new ForgeFlowingFluid.Properties(DIRTY_WATER_TYPE, DIRTY_WATER, DIRTY_WATER_FLOWING);
    }

    public static final RegistryObject<FlowingFluid> DIRTY_WATER =
            FLUIDS.register("dirty_water", () -> new ForgeFlowingFluid.Source(props()));
    public static final RegistryObject<FlowingFluid> DIRTY_WATER_FLOWING =
            FLUIDS.register("dirty_water_flowing", () -> new ForgeFlowingFluid.Flowing(props()));

    public static final RegistryObject<FluidType> CREOSOTE_OIL_TYPE =
            TYPES.register("creosote_oil", com.angel.erosionflow.fluid.CreosoteOilType::new);

    private static ForgeFlowingFluid.Properties creosoteProps() {
        return new ForgeFlowingFluid.Properties(CREOSOTE_OIL_TYPE, CREOSOTE_OIL, CREOSOTE_OIL_FLOWING);
    }

    public static final RegistryObject<FlowingFluid> CREOSOTE_OIL =
            FLUIDS.register("creosote_oil", () -> new ForgeFlowingFluid.Source(creosoteProps()));
    public static final RegistryObject<FlowingFluid> CREOSOTE_OIL_FLOWING =
            FLUIDS.register("creosote_oil_flowing", () -> new ForgeFlowingFluid.Flowing(creosoteProps()));

    public static final RegistryObject<FluidType> STEAM_TYPE =
            TYPES.register("steam", com.angel.erosionflow.fluid.SteamType::new);

    private static ForgeFlowingFluid.Properties steamProps() {
        return new ForgeFlowingFluid.Properties(STEAM_TYPE, STEAM, STEAM_FLOWING);
    }

    public static final RegistryObject<FlowingFluid> STEAM =
            FLUIDS.register("steam", () -> new ForgeFlowingFluid.Source(steamProps()));
    public static final RegistryObject<FlowingFluid> STEAM_FLOWING =
            FLUIDS.register("steam_flowing", () -> new ForgeFlowingFluid.Flowing(steamProps()));

    // H12-F2: arrabio líquido (sustituto mínimo de H9/H12; sin bloque en el mundo).
    public static final RegistryObject<FluidType> PIG_IRON_TYPE =
            TYPES.register("molten_pig_iron",
                    () -> new com.angel.erosionflow.fluid.MetalFundidoType("pig_iron", 0xFFA06A48));
    private static ForgeFlowingFluid.Properties pigIronProps() {
        return new ForgeFlowingFluid.Properties(PIG_IRON_TYPE, PIG_IRON, PIG_IRON_FLOWING);
    }
    public static final RegistryObject<FlowingFluid> PIG_IRON =
            FLUIDS.register("molten_pig_iron", () -> new ForgeFlowingFluid.Source(pigIronProps()));
    public static final RegistryObject<FlowingFluid> PIG_IRON_FLOWING =
            FLUIDS.register("molten_pig_iron_flowing", () -> new ForgeFlowingFluid.Flowing(pigIronProps()));

    public static final RegistryObject<FluidType> ACID_MUD_TYPE =
            TYPES.register("acid_mud", com.angel.erosionflow.fluid.MudType::new);

    private static ForgeFlowingFluid.Properties mudProps() {
        return new ForgeFlowingFluid.Properties(ACID_MUD_TYPE, ACID_MUD, ACID_MUD_FLOWING)
                .block(() -> (net.minecraft.world.level.block.LiquidBlock)
                        com.angel.erosionflow.blocks.EFBlocks.ACID_MUD.get())
                .tickRate(15).slopeFindDistance(3);
    }

    public static final RegistryObject<FlowingFluid> ACID_MUD =
            FLUIDS.register("acid_mud",
                    () -> new com.angel.erosionflow.fluid.MudFluid.Source(mudProps()));
    public static final RegistryObject<FlowingFluid> ACID_MUD_FLOWING =
            FLUIDS.register("acid_mud_flowing",
                    () -> new com.angel.erosionflow.fluid.MudFluid.Flowing(mudProps()));

    public static final RegistryObject<FluidType> ACID_WATER_TYPE =
            TYPES.register("acid_water", com.angel.erosionflow.fluid.AcidWaterType::new);

    private static ForgeFlowingFluid.Properties acidWaterProps() {
        return new ForgeFlowingFluid.Properties(ACID_WATER_TYPE, ACID_WATER, ACID_WATER_FLOWING)
                .block(() -> (net.minecraft.world.level.block.LiquidBlock)
                        com.angel.erosionflow.blocks.EFBlocks.ACID_WATER.get())
                .tickRate(5).slopeFindDistance(4);
    }

    public static final RegistryObject<FlowingFluid> ACID_WATER =
            FLUIDS.register("acid_water",
                    () -> new com.angel.erosionflow.fluid.AcidWaterFluid.Source(acidWaterProps()));
    public static final RegistryObject<FlowingFluid> ACID_WATER_FLOWING =
            FLUIDS.register("acid_water_flowing",
                    () -> new com.angel.erosionflow.fluid.AcidWaterFluid.Flowing(acidWaterProps()));
}
