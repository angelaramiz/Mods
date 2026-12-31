package com.angel.erosionflow.gui;

import com.angel.erosionflow.multiblock.ScaffoldBoilerBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldControllerBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldFluidPortBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldFunnelBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

/**
 * Datos del panel de diagnóstico: el SERVIDOR los recoge (estado del
 * controlador + lo que el MÓDULO ve: puertos con contenido, buffer del
 * embudo y salida de abajo) y los mete en NBT; el cliente solo pinta.
 * Clase común (sin clases cliente): la pantalla vive aparte.
 */
public final class ControllerPanel {
    private ControllerPanel() {}

    public static CompoundTag buildData(Level level, ScaffoldControllerBlockEntity be) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Formed", be.isFormed());
        tag.putInt("Tier", be.getTier());
        tag.putInt("Size", be.getSize());
        if (be.getModule() != null) tag.putString("Module", be.getModule());
        if (be.getReason() != null) tag.putString("Reason", be.getReason());

        BlockPos modulePos = be.getModulePos();
        if (modulePos == null) return tag;

        ScaffoldModuleBlockEntity module =
                level.getBlockEntity(modulePos) instanceof ScaffoldModuleBlockEntity m ? m : null;
        if (module == null) return tag;
        tag.putLong("ModulePos", modulePos.asLong());
        int half = module.getSize() == 5 ? 2 : 1;

        // Cocción en curso de la primera lane activa (para verla en vivo).
        if (module.getJob() != null) {
            tag.putString("Job", module.getJob().toString());
            var jobInput = module.getJobInput();
            if (!jobInput.isEmpty()) tag.put("JobInput", jobInput.save(new CompoundTag()));
            tag.putInt("Progress", module.getProgress());
            int total = 20;
            for (var r : level.getRecipeManager().getAllRecipesFor(
                    com.angel.erosionflow.recipe.EFRecipes.SCAFFOLD_TYPE.get())) {
                if (r.getId().equals(module.getJob())) {
                    total = Math.max(20, r.getDuration() / Math.max(1, module.getTier()));
                    break;
                }
            }
            tag.putInt("JobTotal", total);
        } else if (module instanceof ScaffoldBoilerBlockEntity b && b.isBurning()) {
            // Caldera (sin job): segundos restantes del ciclo de vapor.
            tag.putInt("BurnTicks", b.getBurnTicks());
        }
        if (module.isWornOut()) {
            tag.putBoolean("Maintenance", true);
        }

        // Puertos de fluido LIGADOS al módulo (los mismos que usa al procesar).
        // Solo las secciones que el módulo usa: por receta o por lógica
        // propia (caldera: agua obligatoria; fundidora: creosota opcional).
        // Sin clave no hay sección; con lista vacía el aviso rojo sale solo
        // si el fluido es obligatorio.
        String moduleId = be.getModule();
        boolean recipeIn = false, recipeOut = false;
        if (moduleId != null) {
            for (var r : level.getRecipeManager().getAllRecipesFor(
                    com.angel.erosionflow.recipe.EFRecipes.SCAFFOLD_TYPE.get())) {
                if (moduleId.equals(r.getModule())) {
                    if (!r.getFluidInput().isEmpty()) recipeIn = true;
                    if (!r.getByproductFluid().isEmpty()) recipeOut = true;
                }
            }
        }
        if (recipeIn || module.usesFluidInput()) {
            ListTag ins = new ListTag();
            for (BlockPos p : ScaffoldFluidPortBlockEntity.boundPortPositions(level, modulePos, half, true)) {
                ins.add(portTag(level, p));
            }
            tag.put("FluidIn", ins);
            tag.putBoolean("FluidInReq", recipeIn || module.requiresFluidInput());
        }
        if (recipeOut || module.usesFluidOutput()) {
            ListTag outs = new ListTag();
            for (BlockPos p : ScaffoldFluidPortBlockEntity.boundPortPositions(level, modulePos, half, false)) {
                outs.add(portTag(level, p));
            }
            tag.put("FluidOut", outs);
        }
        // La caldera quema sin dejar nada: sin sección de salida de ítems.
        if (!module.hasItemOutput()) tag.putBoolean("HideOut", true);

        // Buffer del embudo de entrada (arriba del módulo).
        if (level.getBlockEntity(modulePos.above()) instanceof ScaffoldFunnelBlockEntity funnel) {
            var peek = funnel.peekBuffer();
            if (!peek.isEmpty()) tag.put("Buffer", peek.save(new CompoundTag()));
        }
        // Salida de abajo: hasta 5 stacks de la tolva/inventario.
        BlockEntity below = level.getBlockEntity(modulePos.below());
        if (below != null) {
            var handler = below.getCapability(
                    net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER,
                    net.minecraft.core.Direction.UP).orElse(null);
            if (handler != null) {
                ListTag outItems = new ListTag();
                for (int i = 0; i < handler.getSlots() && outItems.size() < 5; i++) {
                    var st = handler.getStackInSlot(i);
                    if (!st.isEmpty()) outItems.add(st.save(new CompoundTag()));
                }
                tag.put("OutItems", outItems);
            }
        }
        return tag;
    }

    private static CompoundTag portTag(Level level, BlockPos p) {
        CompoundTag t = new CompoundTag();
        t.putLong("Pos", p.asLong());
        if (level.getBlockEntity(p) instanceof ScaffoldFluidPortBlockEntity port) {
            var stored = port.stored();
            if (!stored.isEmpty()) {
                t.putString("Fluid", String.valueOf(
                        net.minecraftforge.registries.ForgeRegistries.FLUIDS.getKey(stored.getFluid())));
                t.putInt("Amount", stored.getAmount());
            }
        }
        return t;
    }
}
