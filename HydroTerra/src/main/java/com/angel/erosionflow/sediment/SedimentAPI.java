package com.angel.erosionflow.sediment;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

public final class SedimentAPI {
    public static final String MODID = "erosionflow";
    public static final TagKey<Fluid> ACIDIC_FLUIDS = TagKey.create(Registries.FLUID, new ResourceLocation(MODID, "acidic_fluids"));
    public static final TagKey<Fluid> CEMENTING_FLUIDS = TagKey.create(Registries.FLUID, new ResourceLocation(MODID, "cementing_fluids"));

    private SedimentAPI() {}

    public static boolean isAcidic(Holder<Fluid> fluid) {
        return fluid.is(ACIDIC_FLUIDS);
    }

    public static boolean isCementing(Holder<Fluid> fluid) {
        return fluid.is(CEMENTING_FLUIDS);
    }

    public static boolean isAcidic(FluidState fluidState) {
        return fluidState.is(ACIDIC_FLUIDS);
    }

    public static boolean isCementing(FluidState fluidState) {
        return fluidState.is(CEMENTING_FLUIDS);
    }
}
