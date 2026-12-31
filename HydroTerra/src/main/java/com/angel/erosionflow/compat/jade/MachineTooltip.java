package com.angel.erosionflow.compat.jade;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.multiblock.ScaffoldControllerBlockEntity;
import com.angel.erosionflow.multiblock.ScaffoldModuleBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * Estado de la máquina en Jade. El dato vive en el servidor y viaja por
 * el canal de server-data de Jade.
 *
 * <p>El progreso de la cocción se pinta en el CONTROLADOR (cara exterior,
 * apuntable): él busca el módulo adyacente y copia su receta en curso +
 * progreso + resultado. En el módulo (inaccesible, encerrado en el
 * centro) se pinta lo mismo por si se accede en creativo. Sin tag no se
 * pinta nada.</p>
 */
public class MachineTooltip implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    public static final MachineTooltip INSTANCE = new MachineTooltip();

    private MachineTooltip() {}

    @Override
    public ResourceLocation getUid() {
        return new ResourceLocation(ErosionFlow.MODID, "machine_status");
    }

    @Override
    public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
        BlockEntity be = accessor.getBlockEntity();
        if (be instanceof ScaffoldControllerBlockEntity c) {
            tag.putBoolean("Formed", c.isFormed());
            tag.putInt("Tier", c.getTier());
            tag.putInt("Size", c.getSize());
            if (c.getModule() != null) tag.putString("Module", c.getModule());
            if (!c.isFormed() && c.getReason() != null) tag.putString("Reason", c.getReason());
            // El módulo está encerrado: el controlador expone su progreso.
            ScaffoldModuleBlockEntity module = adjacentModule(be);
            if (module != null && module.getJob() != null) {
                putModuleStatus(tag, module, be.getLevel());
            } else if (module instanceof com.angel.erosionflow.multiblock.ScaffoldBoilerBlockEntity b
                    && b.isBurning()) {
                tag.putInt("BurnTicks", b.getBurnTicks());
            }
            if (module != null && module.isWornOut()) {
                tag.putBoolean("Maintenance", true);
            }
        } else if (be instanceof ScaffoldModuleBlockEntity module) {
            tag.putBoolean("Running", module.isRunning());
            tag.putString("Module", module.moduleId());
            if (module.getJob() != null) {
                putModuleStatus(tag, module, be.getLevel());
            } else if (module instanceof com.angel.erosionflow.multiblock.ScaffoldBoilerBlockEntity b
                    && b.isBurning()) {
                tag.putInt("BurnTicks", b.getBurnTicks());
            }
            if (module.isWornOut()) {
                tag.putBoolean("Maintenance", true);
            }
        } else if (be instanceof com.angel.erosionflow.multiblock.ScrubStatus s) {
            // Bomba de aire standalone: siempre identifica, con o sin gas.
            tag.putBoolean("Pump", true);
            if (s.getScrubGas() != null) {
                putScrubStatus(tag, s);
            }
            if (be instanceof com.angel.erosionflow.multiblock.AirPumpBlockEntity pump
                    && pump.isWornOut()) {
                tag.putBoolean("Maintenance", true);
            }
        } else if (be instanceof com.angel.erosionflow.fluid.BucketTank tank) {
            net.minecraftforge.fluids.FluidStack stored = tank.stored();
            if (!stored.isEmpty()) {
                tag.putString("Fluid", String.valueOf(
                        net.minecraftforge.registries.ForgeRegistries.FLUIDS.getKey(stored.getFluid())));
            }
            tag.putInt("FluidAmount", stored.getAmount());
            tag.putInt("FluidCapacity", tank.capacity());
            if (be instanceof com.angel.erosionflow.multiblock.Rustable r && r.isRusted()) {
                tag.putBoolean("Rusted", true);
            }
        }
    }

    /** Módulo al centro del cubo: a distancia 1 (basic) o 2 (mid). */
    private static ScaffoldModuleBlockEntity adjacentModule(BlockEntity be) {
        Level level = be.getLevel();
        if (level == null) return null;
        BlockPos pos = be.getBlockPos();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (int d = 1; d <= 2; d++) {
                if (level.getBlockEntity(pos.relative(dir, d)) instanceof ScaffoldModuleBlockEntity module) {
                    return module;
                }
            }
        }
        return null;
    }

    /** Gas en limpieza + nivel restante (bomba de aire, sin job). */
    private static void putScrubStatus(CompoundTag tag,
                                       com.angel.erosionflow.multiblock.ScrubStatus status) {
        tag.putString("ScrubGas", status.getScrubGas().name());
        tag.putInt("ScrubLevel", status.getScrubLevel());
    }

    /** Receta en curso + progreso + resultado para el tooltip. */
    private static void putModuleStatus(CompoundTag tag, ScaffoldModuleBlockEntity module, Level level) {
        if (level == null) return;
        level.getRecipeManager()
                .getAllRecipesFor(com.angel.erosionflow.recipe.EFRecipes.SCAFFOLD_TYPE.get()).stream()
                .filter(r -> r.getId().equals(module.getJob()))
                .findFirst()
                .ifPresent(r -> {
                    int total = Math.max(20, r.getDuration() / Math.max(1, module.getTier()));
                    tag.putInt("Progress", module.getProgress());
                    tag.putInt("Total", total);
                    tag.put("Result", r.getResultItem(level.registryAccess()).save(new CompoundTag()));
                    // Se muestra el INPUT (siempre cierto con multi-yield),
                    // no el resultado (que es una de varias tiradas).
                    net.minecraft.world.item.ItemStack input = module.getJobInput();
                    if (!input.isEmpty()) {
                        tag.put("Subject", input.save(new CompoundTag()));
                    }
                });
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag tag = accessor.getServerData();
        if (tag.isEmpty()) return;
        if (tag.contains("Tier")) {
            tooltip.add(JadeText.machineStatus(tag.getBoolean("Formed"), tag.getInt("Tier")));
            if (tag.getBoolean("Formed")) {
                if (tag.contains("Module")) {
                    tooltip.add(JadeText.moduleName(new ResourceLocation(tag.getString("Module")).getPath()));
                }
                Component level = JadeText.machineLevel(tag.getInt("Size"));
                if (level != null) tooltip.add(level);
            } else if (tag.contains("Reason")) {
                tooltip.add(JadeText.notFormedReason(tag.getString("Reason")));
            }
            addProgressIfPresent(tooltip, tag);
            addScrubIfPresent(tooltip, tag);
            addBurningIfPresent(tooltip, tag);
            if (tag.getBoolean("Maintenance")) {
                tooltip.add(JadeText.maintenance());
            }
        } else if (tag.getBoolean("Maintenance")) {
            tooltip.add(JadeText.maintenance());
        } else if (tag.getBoolean("Running") && !addProgressIfPresent(tooltip, tag)) {
            tooltip.add(JadeText.working());
        } else if (addScrubIfPresent(tooltip, tag)) {
        } else if (addBurningIfPresent(tooltip, tag)) {
        } else if (tag.getBoolean("Pump")) {
            tooltip.add(tag.getBoolean("Maintenance")
                    ? JadeText.maintenanceHand()
                    : JadeText.airClean());
        } else if (tag.contains("FluidCapacity")) {
            int amount = tag.getInt("FluidAmount");
            if (tag.contains("Fluid")) {
                var fluid = net.minecraftforge.registries.ForgeRegistries.FLUIDS
                        .getValue(new ResourceLocation(tag.getString("Fluid")));
                if (fluid != null) {
                    tooltip.add(JadeText.tankLine(fluid.getFluidType().getDescription(),
                            amount, tag.getInt("FluidCapacity")));
                }
            } else {
                tooltip.add(JadeText.tankEmpty(tag.getInt("FluidCapacity")));
            }
            if (tag.getBoolean("Rusted")) {
                tooltip.add(JadeText.rusted());
            }
        }
    }

    /** Pinta "verbo del módulo: <sujeto> (<%>)" si hay receta en curso. Devuelve si pintó. */
    private static boolean addProgressIfPresent(ITooltip tooltip, CompoundTag tag) {
        if (!tag.contains("Module")) return false;
        String modulePath = new ResourceLocation(tag.getString("Module")).getPath();
        // Sujeto = input en curso (multi-yield: el resultado varía por tirada).
        net.minecraft.world.item.ItemStack subject = tag.contains("Subject")
                ? net.minecraft.world.item.ItemStack.of(tag.getCompound("Subject"))
                : tag.contains("Result")
                        ? net.minecraft.world.item.ItemStack.of(tag.getCompound("Result"))
                        : net.minecraft.world.item.ItemStack.EMPTY;
        if (subject.isEmpty()) return false;
        int total = Math.max(1, tag.getInt("Total"));
        int pct = Math.min(100, Math.max(0, tag.getInt("Progress") * 100 / total));
        tooltip.add(JadeText.moduleProgress(modulePath, subject.getHoverName(), pct));
        return true;
    }

    /** Pinta "Ardiendo (quedan Xs)" si la caldera está en ciclo. */
    private static boolean addBurningIfPresent(ITooltip tooltip, CompoundTag tag) {
        if (!tag.contains("BurnTicks")) return false;
        tooltip.add(JadeText.burning(tag.getInt("BurnTicks") / 20));
        return true;
    }

    /** Pinta "Limpiando: <gas> (<nivel>)" si la bomba está succionando. */
    private static boolean addScrubIfPresent(ITooltip tooltip, CompoundTag tag) {
        if (!tag.contains("ScrubGas")) return false;
        com.angel.erosionflow.atmos.AtmosGas gas;
        try {
            gas = com.angel.erosionflow.atmos.AtmosGas.valueOf(tag.getString("ScrubGas"));
        } catch (IllegalArgumentException bad) {
            return false;
        }
        tooltip.add(JadeText.scrubLine(JadeText.gasName(gas), tag.getInt("ScrubLevel")));
        return true;
    }
}
