package com.angel.erosionflow.fluid;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.fluids.FluidType;

import java.util.function.Consumer;

/**
 * Vapor de alta presión (producto de la caldera). Como el agua sucia:
 * solo vive en tanques y pipes, sin bloque ni cubo. Texturas de agua
 * vanilla con tinte pálido; gaseoso (densidad negativa).
 */
public class SteamType extends FluidType {
    public SteamType() {
        super(Properties.create().density(-100).viscosity(100));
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
                return 0xFFDCE8F0;
            }
        });
    }
}
