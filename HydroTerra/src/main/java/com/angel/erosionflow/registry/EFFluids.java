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
