package com.angel.erosionflow.compat.jade;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.blocks.GasConcentrationBlock;
import com.angel.erosionflow.blocks.SmogLayerBlock;
import net.minecraft.world.level.block.CampfireBlock;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * Plugin de Jade (descubierto por anotación; esta clase solo se carga si
 * Jade está instalado, así el mod funciona sin él).
 */
@WailaPlugin(ErosionFlow.MODID)
public class ErosionFlowJadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        // Dato del servidor por clase de BlockEntity (sin esto el tag llega vacío).
        registration.registerBlockDataProvider(MachineTooltip.INSTANCE,
                com.angel.erosionflow.multiblock.ScaffoldControllerBlockEntity.class);
        registration.registerBlockDataProvider(MachineTooltip.INSTANCE,
                com.angel.erosionflow.multiblock.ScaffoldCrusherBlockEntity.class);
        registration.registerBlockDataProvider(MachineTooltip.INSTANCE,
                com.angel.erosionflow.multiblock.ScaffoldSmelterBlockEntity.class);
        registration.registerBlockDataProvider(MachineTooltip.INSTANCE,
                com.angel.erosionflow.multiblock.ScaffoldWasherBlockEntity.class);
        registration.registerBlockDataProvider(MachineTooltip.INSTANCE,
                com.angel.erosionflow.multiblock.ScaffoldCentrifugeBlockEntity.class);
        registration.registerBlockDataProvider(MachineTooltip.INSTANCE,
                com.angel.erosionflow.multiblock.ScaffoldCokeOvenBlockEntity.class);
        registration.registerBlockDataProvider(MachineTooltip.INSTANCE,
                com.angel.erosionflow.multiblock.ScaffoldCompactorBlockEntity.class);
        registration.registerBlockDataProvider(MachineTooltip.INSTANCE,
                com.angel.erosionflow.multiblock.ScaffoldBoilerBlockEntity.class);
        registration.registerBlockDataProvider(MachineTooltip.INSTANCE,
                com.angel.erosionflow.multiblock.AirPumpBlockEntity.class);
        registration.registerBlockDataProvider(MachineTooltip.INSTANCE,
                com.angel.erosionflow.multiblock.ScaffoldFluidPortBlockEntity.class);
        registration.registerBlockDataProvider(MachineTooltip.INSTANCE,
                com.angel.erosionflow.multiblock.BasicFluidTankBlockEntity.class);
        registration.registerBlockDataProvider(MachineTooltip.INSTANCE,
                com.angel.erosionflow.multiblock.FluidPumpBlockEntity.class);
        // H3-F2: temperatura de bloques, BlockEntities y fluidos en tanques.
        for (Class<? extends net.minecraft.world.level.block.entity.BlockEntity> cls : new Class[]{
                com.angel.erosionflow.multiblock.BasicFluidTankBlockEntity.class,
                com.angel.erosionflow.multiblock.FluidPumpBlockEntity.class,
                com.angel.erosionflow.multiblock.ScaffoldFluidPortBlockEntity.class,
                com.angel.erosionflow.multiblock.ScaffoldControllerBlockEntity.class,
                com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity.class,
                com.angel.erosionflow.multiblock.ScaffoldCrusherBlockEntity.class,
                com.angel.erosionflow.multiblock.ScaffoldSmelterBlockEntity.class,
                com.angel.erosionflow.multiblock.ScaffoldWasherBlockEntity.class,
                com.angel.erosionflow.multiblock.ScaffoldCentrifugeBlockEntity.class,
                com.angel.erosionflow.multiblock.ScaffoldCokeOvenBlockEntity.class,
                com.angel.erosionflow.multiblock.ScaffoldCompactorBlockEntity.class,
                com.angel.erosionflow.multiblock.ScaffoldBoilerBlockEntity.class,
                com.angel.erosionflow.multiblock.AirPumpBlockEntity.class,
                com.angel.erosionflow.multiblock.ScaffoldFunnelBlockEntity.class,
                com.angel.erosionflow.multiblock.ScaffoldOutputFunnelBlockEntity.class,
                com.angel.erosionflow.multiblock.ClayKilnBlockEntity.class,
                com.angel.erosionflow.multiblock.MoltenMetalBlockEntity.class}) {
            registration.registerBlockDataProvider(TemperaturaJade.INSTANCE, cls);
        }
        // H6-F3: estado de los filtros (solo datos si capturaron algo).
        registration.registerBlockDataProvider(HumosJade.INSTANCE,
                com.angel.erosionflow.blocks.FiltroBlockEntity.class);
        // H18-F5: estado del controlador de marcos (validación estructural).
        registration.registerBlockDataProvider(EstructuraJade.INSTANCE,
                com.angel.erosionflow.multiblock.FrameControllerBlockEntity.class);
        // H3-F11: canal de colada.
        registration.registerBlockDataProvider(CanalColadaJade.INSTANCE,
                com.angel.erosionflow.multiblock.CanalColadaBlockEntity.class);
        // H12-F2: controlador Bessemer.
        registration.registerBlockDataProvider(BessemerJade.INSTANCE,
                com.angel.erosionflow.multiblock.BessemerControllerBlockEntity.class);
        // H6-F1: emisiones de emisores activos (hornos, calderas, crisoles, fogatas).
        for (Class<? extends net.minecraft.world.level.block.entity.BlockEntity> cls : new Class[]{
                net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity.class,
                net.minecraft.world.level.block.entity.CampfireBlockEntity.class,
                com.angel.erosionflow.multiblock.ScaffoldBoilerBlockEntity.class,
                com.angel.erosionflow.multiblock.ScaffoldSmelterBlockEntity.class,
                com.angel.erosionflow.multiblock.ScaffoldCokeOvenBlockEntity.class,
                com.angel.erosionflow.multiblock.CrucibleBlockEntity.class}) {
            registration.registerBlockDataProvider(EmisionesJade.INSTANCE, cls);
        }
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(EstructuraJade.INSTANCE,
                com.angel.erosionflow.blocks.FrameControllerBlock.class);
        registration.registerBlockComponent(CanalColadaJade.INSTANCE,
                com.angel.erosionflow.blocks.CanalColadaBlock.class);
        registration.registerBlockComponent(BessemerJade.INSTANCE,
                com.angel.erosionflow.blocks.BessemerControllerBlock.class);
        AirTooltip tooltip = new AirTooltip();
        registration.registerBlockComponent(tooltip, SmogLayerBlock.class);
        registration.registerBlockComponent(tooltip, GasConcentrationBlock.class);
        registration.registerBlockComponent(tooltip,
                com.angel.erosionflow.blocks.AcidPuddleBlock.class);
        // Estado de la máquina (formed/tier/running vía server-data).
        registration.registerBlockComponent(MachineTooltip.INSTANCE,
                com.angel.erosionflow.blocks.ScaffoldControllerBlock.class);
        registration.registerBlockComponent(MachineTooltip.INSTANCE,
                com.angel.erosionflow.blocks.ScaffoldCrusherBlock.class);
        registration.registerBlockComponent(MachineTooltip.INSTANCE,
                com.angel.erosionflow.blocks.ScaffoldSmelterBlock.class);
        registration.registerBlockComponent(MachineTooltip.INSTANCE,
                com.angel.erosionflow.blocks.ScaffoldWasherBlock.class);
        registration.registerBlockComponent(MachineTooltip.INSTANCE,
                com.angel.erosionflow.blocks.ScaffoldCentrifugeBlock.class);
        registration.registerBlockComponent(MachineTooltip.INSTANCE,
                com.angel.erosionflow.blocks.ScaffoldCokeOvenBlock.class);
        registration.registerBlockComponent(MachineTooltip.INSTANCE,
                com.angel.erosionflow.blocks.ScaffoldCompactorBlock.class);
        registration.registerBlockComponent(MachineTooltip.INSTANCE,
                com.angel.erosionflow.blocks.ScaffoldBoilerBlock.class);
        registration.registerBlockComponent(MachineTooltip.INSTANCE,
                com.angel.erosionflow.blocks.ScaffoldAirPumpBlock.class);
        // Un registro cubre entrada y salida (misma clase de bloque).
        registration.registerBlockComponent(MachineTooltip.INSTANCE,
                com.angel.erosionflow.blocks.ScaffoldFluidPortBlock.class);
        registration.registerBlockComponent(MachineTooltip.INSTANCE,
                com.angel.erosionflow.blocks.BasicFluidTankBlock.class);
        registration.registerBlockComponent(MachineTooltip.INSTANCE,
                com.angel.erosionflow.blocks.FluidPumpBlock.class);        // Hornos vainilla por clase concreta (no confiar en superclases).
        registration.registerBlockComponent(tooltip, net.minecraft.world.level.block.FurnaceBlock.class);
        registration.registerBlockComponent(tooltip, net.minecraft.world.level.block.SmokerBlock.class);
        registration.registerBlockComponent(tooltip, net.minecraft.world.level.block.BlastFurnaceBlock.class);
        registration.registerBlockComponent(tooltip, CampfireBlock.class);
        // Fuentes estáticas: magma, fuego y fuego de almas.
        registration.registerBlockComponent(tooltip, net.minecraft.world.level.block.MagmaBlock.class);
        registration.registerBlockComponent(tooltip, net.minecraft.world.level.block.BaseFireBlock.class);
        // H3-F2: temperatura en todos los bloques (la jerarquía cubre subclases).
        registration.registerBlockComponent(TemperaturaJade.INSTANCE,
                net.minecraft.world.level.block.Block.class);
        // H6-F3: chimeneas y filtros.
        registration.registerBlockComponent(HumosJade.INSTANCE,
                com.angel.erosionflow.blocks.ChimeneaBlock.class);
        registration.registerBlockComponent(HumosJade.INSTANCE,
                com.angel.erosionflow.blocks.FiltroBlock.class);
        // H6-F1: emisiones de emisores activos.
        for (Class<? extends net.minecraft.world.level.block.Block> cls : new Class[]{
                net.minecraft.world.level.block.FurnaceBlock.class,
                net.minecraft.world.level.block.BlastFurnaceBlock.class,
                net.minecraft.world.level.block.SmokerBlock.class,
                net.minecraft.world.level.block.CampfireBlock.class,
                com.angel.erosionflow.blocks.ScaffoldBoilerBlock.class,
                com.angel.erosionflow.blocks.ScaffoldSmelterBlock.class,
                com.angel.erosionflow.blocks.ScaffoldCokeOvenBlock.class,
                com.angel.erosionflow.blocks.CrucibleBlock.class}) {
            registration.registerBlockComponent(EmisionesJade.INSTANCE, cls);
        }
    }
}
