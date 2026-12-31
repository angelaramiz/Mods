package com.angel.erosionflow.fluid;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.fluids.FluidType;

import java.util.function.Consumer;

/**
 * Agua ácida (lluvia + escorrentía): fluido de verdad con física
 * vainilla (niveles, caídas, remansos). Como el agua (densidad y
 * viscosidad 1000), pero sin fuente infinita 2x2 (eso lo corta
 * {@code AcidWaterFluid}). Texturas de agua vanilla con tinte verde.
 * La referencia a clases cliente solo se toca dentro de
 * {@code initializeClient} (Forge solo la llama en cliente).
 */
public class AcidWaterType extends FluidType {
    public AcidWaterType() {
        super(Properties.create().density(1000).viscosity(1000));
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
                return 0xFF5AC843;
            }
        });
    }
}
