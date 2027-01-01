package com.angel.erosionflow.fluid;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.fluids.FluidType;

import java.util.function.Consumer;

/** Tipo de fluido para un metal fundido (H3-F6): texturas propias 32x32 y tinte. */
public class MetalFundidoType extends FluidType {
    private final String metalId;
    private final int color;

    public MetalFundidoType(String metalId, int color) {
        super(Properties.create().density(2500).viscosity(3500).temperature(1800));
        this.metalId = metalId;
        this.color = color;
    }

    public String metalId() {
        return metalId;
    }

    public int color() {
        return color;
    }

    @Override
    public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
        consumer.accept(new IClientFluidTypeExtensions() {
            @Override
            public ResourceLocation getStillTexture() {
                return new ResourceLocation("erosionflow", "block/molten_" + metalId + "_still");
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return new ResourceLocation("erosionflow", "block/molten_" + metalId + "_flow");
            }

            @Override
            public int getTintColor() {
                return color;
            }
        });
    }
}
