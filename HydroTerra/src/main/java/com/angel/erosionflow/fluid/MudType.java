package com.angel.erosionflow.fluid;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.fluids.FluidType;

import java.util.function.Consumer;

/**
 * Lodo ácido (etapa final del deslavado). Fluido de verdad: fluye
 * cuesta abajo, se acumula en hondonadas (lagunas) y corre en
 * pendiente (ríos). Espeso y corto de alcance. Como el resto: solo
 * vive en el mundo, tanques y pipes, sin cubo.
 */
public class MudType extends FluidType {
    public MudType() {
        super(Properties.create().density(1300).viscosity(3000));
    }

    @Override
    public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
        consumer.accept(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return new ResourceLocation("minecraft", "block/water_still");
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return new ResourceLocation("minecraft", "block/water_flow");
            }

            @Override
            public int getTintColor() {
                return 0xFF5A5E28;
            }
        });
    }
}
