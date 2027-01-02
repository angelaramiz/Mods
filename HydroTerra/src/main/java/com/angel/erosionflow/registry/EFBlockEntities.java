package com.angel.erosionflow.registry;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.EFBlocks;
import com.angel.erosionflow.multiblock.ScaffoldControllerBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldCrusherBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldFunnelBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldFluidPortBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldOutputFunnelBlockEntity;
import com.angel.erosionflow.multiblock.BasicFluidTankBlockEntity;
import com.angel.erosionflow.multiblock.FluidPumpBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldCentrifugeBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldCokeOvenBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldCompactorBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldBoilerBlockEntity;
import com.angel.erosionflow.multiblock.AirPumpBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldSmelterBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldWasherBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** BlockEntities del mod (Forge puro, sin dependencias). */
public class EFBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ErosionFlow.MODID);

    public static final RegistryObject<BlockEntityType<ScaffoldControllerBlockEntity>> SCAFFOLD_CONTROLLER =
            BLOCK_ENTITIES.register("scaffold_controller",
                    () -> BlockEntityType.Builder
                            .of(ScaffoldControllerBlockEntity::new, EFBlocks.SCAFFOLD_CONTROLLER.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<ScaffoldCrusherBlockEntity>> SCAFFOLD_CRUSHER =
            BLOCK_ENTITIES.register("scaffold_crusher",
                    () -> BlockEntityType.Builder
                            .of(ScaffoldCrusherBlockEntity::new, EFBlocks.SCAFFOLD_CRUSHER.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<ScaffoldSmelterBlockEntity>> SCAFFOLD_SMELTER =
            BLOCK_ENTITIES.register("scaffold_smelter",
                    () -> BlockEntityType.Builder
                            .of(ScaffoldSmelterBlockEntity::new, EFBlocks.SCAFFOLD_SMELTER.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<ScaffoldFunnelBlockEntity>> SCAFFOLD_FUNNEL =
            BLOCK_ENTITIES.register("scaffold_funnel",
                    () -> BlockEntityType.Builder
                            .of(ScaffoldFunnelBlockEntity::new, EFBlocks.SCAFFOLD_FUNNEL.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<ScaffoldOutputFunnelBlockEntity>> SCAFFOLD_OUTPUT_FUNNEL =
            BLOCK_ENTITIES.register("scaffold_output_funnel",
                    () -> BlockEntityType.Builder
                            .of(ScaffoldOutputFunnelBlockEntity::new, EFBlocks.SCAFFOLD_OUTPUT_FUNNEL.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<ScaffoldFluidPortBlockEntity>> SCAFFOLD_FLUID_PORT =
            BLOCK_ENTITIES.register("scaffold_fluid_port",
                    () -> BlockEntityType.Builder
                            .of(ScaffoldFluidPortBlockEntity::new, EFBlocks.SCAFFOLD_FLUID_INPUT.get(),
                                    EFBlocks.SCAFFOLD_FLUID_OUTPUT.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<ScaffoldWasherBlockEntity>> SCAFFOLD_WASHER =
            BLOCK_ENTITIES.register("scaffold_washer",
                    () -> BlockEntityType.Builder
                            .of(ScaffoldWasherBlockEntity::new, EFBlocks.SCAFFOLD_WASHER.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<ScaffoldCentrifugeBlockEntity>> SCAFFOLD_CENTRIFUGE =
            BLOCK_ENTITIES.register("scaffold_centrifuge",
                    () -> BlockEntityType.Builder
                            .of(ScaffoldCentrifugeBlockEntity::new, EFBlocks.SCAFFOLD_CENTRIFUGE.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<BasicFluidTankBlockEntity>> BASIC_FLUID_TANK =
            BLOCK_ENTITIES.register("basic_fluid_tank",
                    () -> BlockEntityType.Builder
                            .of(BasicFluidTankBlockEntity::new, EFBlocks.BASIC_FLUID_TANK.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<FluidPumpBlockEntity>> FLUID_PUMP =
            BLOCK_ENTITIES.register("fluid_pump",
                    () -> BlockEntityType.Builder
                            .of(FluidPumpBlockEntity::new, EFBlocks.FLUID_PUMP.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<ScaffoldCokeOvenBlockEntity>> SCAFFOLD_COKE_OVEN =
            BLOCK_ENTITIES.register("scaffold_coke_oven",
                    () -> BlockEntityType.Builder
                            .of(ScaffoldCokeOvenBlockEntity::new, EFBlocks.SCAFFOLD_COKE_OVEN.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<ScaffoldCompactorBlockEntity>> SCAFFOLD_COMPACTOR =
            BLOCK_ENTITIES.register("scaffold_compactor",
                    () -> BlockEntityType.Builder
                            .of(ScaffoldCompactorBlockEntity::new, EFBlocks.SCAFFOLD_COMPACTOR.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<ScaffoldBoilerBlockEntity>> SCAFFOLD_BOILER =
            BLOCK_ENTITIES.register("scaffold_boiler",
                    () -> BlockEntityType.Builder
                            .of(ScaffoldBoilerBlockEntity::new, EFBlocks.SCAFFOLD_BOILER.get())
                            .build(null));

    public static final RegistryObject<BlockEntityType<AirPumpBlockEntity>> SCAFFOLD_AIR_PUMP =
            BLOCK_ENTITIES.register("scaffold_air_pump",
                    () -> BlockEntityType.Builder
                            .of(AirPumpBlockEntity::new, EFBlocks.SCAFFOLD_AIR_PUMP.get())
                            .build(null));
    // H3-F7: crisol y moldes.
    public static final RegistryObject<BlockEntityType<com.angel.erosionflow.multiblock.CrucibleBlockEntity>> CRUCIBLE =
            BLOCK_ENTITIES.register("crucible",
                    () -> BlockEntityType.Builder
                            .of(com.angel.erosionflow.multiblock.CrucibleBlockEntity::new,
                                    EFBlocks.CRUCIBLE.get(), EFBlocks.REFRACTORY_CRUCIBLE.get())
                            .build(null));
    public static final RegistryObject<BlockEntityType<com.angel.erosionflow.blocks.FiltroBlockEntity>> FILTRO =
            BLOCK_ENTITIES.register("filtro",
                    () -> BlockEntityType.Builder
                            .of(com.angel.erosionflow.blocks.FiltroBlockEntity::new,
                                    EFBlocks.FILTER_ASH.get(), EFBlocks.FILTER_SULFUR.get())
                            .build(null));
    // H18-F1: pila de carbonización y horno de arcilla.
    public static final RegistryObject<BlockEntityType<com.angel.erosionflow.blocks.CarbonizationPileBlockEntity>> CARBONIZATION_PILE =
            BLOCK_ENTITIES.register("carbonization_pile",
                    () -> BlockEntityType.Builder
                            .of(com.angel.erosionflow.blocks.CarbonizationPileBlockEntity::new,
                                    EFBlocks.CARBONIZATION_PILE.get())
                            .build(null));
    public static final RegistryObject<BlockEntityType<com.angel.erosionflow.multiblock.ClayKilnBlockEntity>> CLAY_KILN =
            BLOCK_ENTITIES.register("clay_kiln",
                    () -> BlockEntityType.Builder
                            .of(com.angel.erosionflow.multiblock.ClayKilnBlockEntity::new,
                                    EFBlocks.CLAY_KILN.get())
                            .build(null));
    // H18-F5: controlador mínimo de estructuras de marco.
    public static final RegistryObject<BlockEntityType<com.angel.erosionflow.multiblock.FrameControllerBlockEntity>> FRAME_CONTROLLER =
            BLOCK_ENTITIES.register("frame_controller",
                    () -> BlockEntityType.Builder
                            .of(com.angel.erosionflow.multiblock.FrameControllerBlockEntity::new,
                                    EFBlocks.FRAME_CONTROLLER.get())
                            .build(null));
    // H3-F11: canal de colada.
    public static final RegistryObject<BlockEntityType<com.angel.erosionflow.multiblock.CanalColadaBlockEntity>> CASTING_CHANNEL =
            BLOCK_ENTITIES.register("casting_channel",
                    () -> BlockEntityType.Builder
                            .of(com.angel.erosionflow.multiblock.CanalColadaBlockEntity::new,
                                    EFBlocks.CASTING_CHANNEL.get())
                            .build(null));
    // H12-F2: convertidor Bessemer (controlador, boca, válvula) y soplador a vapor.
    public static final RegistryObject<BlockEntityType<com.angel.erosionflow.multiblock.BessemerControllerBlockEntity>> BESSEMER_CONTROLLER =
            BLOCK_ENTITIES.register("bessemer_controller",
                    () -> BlockEntityType.Builder
                            .of(com.angel.erosionflow.multiblock.BessemerControllerBlockEntity::new,
                                    EFBlocks.BESSEMER_CONTROLLER.get())
                            .build(null));
    public static final RegistryObject<BlockEntityType<com.angel.erosionflow.multiblock.BessemerMouthBlockEntity>> BESSEMER_MOUTH =
            BLOCK_ENTITIES.register("bessemer_mouth",
                    () -> BlockEntityType.Builder
                            .of(com.angel.erosionflow.multiblock.BessemerMouthBlockEntity::new,
                                    EFBlocks.BESSEMER_MOUTH.get())
                            .build(null));
    public static final RegistryObject<BlockEntityType<com.angel.erosionflow.multiblock.BessemerValveBlockEntity>> BESSEMER_VALVE =
            BLOCK_ENTITIES.register("bessemer_valve",
                    () -> BlockEntityType.Builder
                            .of(com.angel.erosionflow.multiblock.BessemerValveBlockEntity::new,
                                    EFBlocks.BESSEMER_VALVE.get())
                            .build(null));
    public static final RegistryObject<BlockEntityType<com.angel.erosionflow.multiblock.SteamBlowerBlockEntity>> STEAM_BLOWER =
            BLOCK_ENTITIES.register("steam_blower",
                    () -> BlockEntityType.Builder
                            .of(com.angel.erosionflow.multiblock.SteamBlowerBlockEntity::new,
                                    EFBlocks.STEAM_BLOWER.get())
                            .build(null));
    public static final RegistryObject<BlockEntityType<com.angel.erosionflow.multiblock.MoldBlockEntity>> MOLD =
            BLOCK_ENTITIES.register("mold",
                    () -> BlockEntityType.Builder
                            .of(com.angel.erosionflow.multiblock.MoldBlockEntity::new,
                                    EFBlocks.MOLD_INGOT.get(), EFBlocks.MOLD_PLATE.get(), EFBlocks.MOLD_BLOCK.get(),
                                    EFBlocks.MOLD_BAR.get())
                            .build(null));
    // H3-F15: datos de celda activa de metal fundido (pepitas + temperatura).
    public static final RegistryObject<BlockEntityType<com.angel.erosionflow.multiblock.MoltenMetalBlockEntity>> MOLTEN_METAL =
            BLOCK_ENTITIES.register("molten_metal",
                    () -> BlockEntityType.Builder
                            .of(com.angel.erosionflow.multiblock.MoltenMetalBlockEntity::new,
                                    EFFluids.todosBloquesFundidos())
                            .build(null));
}
