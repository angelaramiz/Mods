package com.angel.erosionflow.fluid;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.fluids.FluidType;

import java.util.function.Consumer;

/**
 * Agua sucia (subproducto líquido del lavado). Solo vive en tanques y
 * pipes: sin bloque en el mundo ni cubo. Texturas de agua vanilla con
 * tinte marrón. La referencia a clases cliente solo se toca dentro de
 * {@code initializeClient} (Forge solo la llama en cliente).
 */
public class DirtyWaterType extends FluidType {
    public DirtyWaterType() {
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
                return 0xFF7A5230;
            }
        });
    }
}
