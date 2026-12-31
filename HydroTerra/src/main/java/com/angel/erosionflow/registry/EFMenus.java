package com.angel.erosionflow.registry;

import com.angel.erosionflow.ErosionFlow;
import com.angel.erosionflow.gui.ControllerMenu;
import com.angel.erosionflow.gui.HatchMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Registro de menús (panel del controlador + hatches de ítems). */
public class EFMenus {
    private EFMenus() {}

    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, ErosionFlow.MODID);

    public static final RegistryObject<MenuType<ControllerMenu>> CONTROLLER =
            MENUS.register("controller", () -> IForgeMenuType.create(ControllerMenu::new));

    public static final RegistryObject<MenuType<HatchMenu>> HATCH =
            MENUS.register("hatch", () -> IForgeMenuType.create(HatchMenu::new));
}
