package com.angel.erosionflow.items;

import com.angel.erosionflow.cobre.AtributosHerramientas;
import com.angel.erosionflow.cobre.AtributosHerramientas.Metal;
import com.angel.erosionflow.cobre.AtributosHerramientas.Tipo;
import com.angel.erosionflow.cobre.FiloHerramienta;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Locale;

/**
 * Herramientas de cobre y bronce de H18-F2. Los atributos salen de
 * {@link AtributosHerramientas} (cobre más blando que bronce) y la velocidad
 * de minado se multiplica por el filo de {@link FiloHerramienta}.
 */
public final class HerramientasCobre {
    private HerramientasCobre() {}

    public static Tier tier(Metal metal) {
        return new TierBase(metal);
    }

    public static final Tier COBRE = tier(Metal.COBRE);
    public static final Tier BRONCE = tier(Metal.BRONCE);

    private static final class TierBase implements Tier {
        private final Metal metal;
        TierBase(Metal metal) { this.metal = metal; }
        @Override public int getUses() { return AtributosHerramientas.de(metal, Tipo.PICO).durabilidad(); }
        @Override public float getSpeed() { return AtributosHerramientas.de(metal, Tipo.PICO).velocidad(); }
        @Override public float getAttackDamageBonus() { return AtributosHerramientas.de(metal, Tipo.PICO).danio(); }
        @Override public int getLevel() { return AtributosHerramientas.de(metal, Tipo.PICO).nivel(); }
        @Override public int getEnchantmentValue() { return AtributosHerramientas.de(metal, Tipo.PICO).encantamiento(); }
        @Override public Ingredient getRepairIngredient() {
            return Ingredient.of(metal == Metal.COBRE ? net.minecraft.world.item.Items.COPPER_INGOT
                    : com.angel.erosionflow.registry.EFItems.BRONZE_INGOT.get());
        }
    }

    public interface ConFilo {
        Metal metal();
        Tipo tipo();
    }

    private static void agregarTooltip(List<Component> tooltip, Metal metal, Tipo tipo, ItemStack stack) {
        AtributosHerramientas.Atributos a = AtributosHerramientas.de(metal, tipo);
        tooltip.add(Component.translatable("tooltip.erosionflow.herramienta",
                        a.durabilidad(), String.format(Locale.ROOT, "%.1f", a.velocidad()),
                        FiloHerramienta.porcentaje(FiloHerramienta.leer(stack)))
                .withStyle(ChatFormatting.GRAY));
    }

    private static float velocidad(ConFilo h, ItemStack stack) {
        return AtributosHerramientas.de(h.metal(), h.tipo()).velocidad() * FiloHerramienta.multiplicadorVelocidad(stack);
    }

    public static class Pico extends PickaxeItem implements ConFilo {
        private final Metal metal;
        public Pico(Metal metal, Properties props) {
            super(tier(metal), (int) AtributosHerramientas.cobre(Tipo.PICO).danio(),
                    AtributosHerramientas.cobre(Tipo.PICO).velocidadAtaque(), props);
            this.metal = metal;
        }
        @Override public Metal metal() { return metal; }
        @Override public Tipo tipo() { return Tipo.PICO; }
        @Override public float getDestroySpeed(ItemStack stack, BlockState state) {
            float base = super.getDestroySpeed(stack, state);
            if (base <= 1.0f) return base;
            return velocidad(this, stack);
        }
        @Override public void appendHoverText(ItemStack s, Level l, List<Component> t, TooltipFlag f) {
            super.appendHoverText(s, l, t, f);
            agregarTooltip(t, metal, Tipo.PICO, s);
        }
    }

    public static class Hacha extends AxeItem implements ConFilo {
        private final Metal metal;
        public Hacha(Metal metal, Properties props) {
            super(tier(metal), AtributosHerramientas.cobre(Tipo.HACHA).danio(),
                    AtributosHerramientas.cobre(Tipo.HACHA).velocidadAtaque(), props);
            this.metal = metal;
        }
        @Override public Metal metal() { return metal; }
        @Override public Tipo tipo() { return Tipo.HACHA; }
        @Override public float getDestroySpeed(ItemStack stack, BlockState state) {
            float base = super.getDestroySpeed(stack, state);
            if (base <= 1.0f) return base;
            return velocidad(this, stack);
        }
        @Override public void appendHoverText(ItemStack s, Level l, List<Component> t, TooltipFlag f) {
            super.appendHoverText(s, l, t, f);
            agregarTooltip(t, metal, Tipo.HACHA, s);
        }
    }

    public static class Pala extends ShovelItem implements ConFilo {
        private final Metal metal;
        public Pala(Metal metal, Properties props) {
            super(tier(metal), AtributosHerramientas.cobre(Tipo.PALA).danio(),
                    AtributosHerramientas.cobre(Tipo.PALA).velocidadAtaque(), props);
            this.metal = metal;
        }
        @Override public Metal metal() { return metal; }
        @Override public Tipo tipo() { return Tipo.PALA; }
        @Override public float getDestroySpeed(ItemStack stack, BlockState state) {
            float base = super.getDestroySpeed(stack, state);
            if (base <= 1.0f) return base;
            return velocidad(this, stack);
        }
        @Override public void appendHoverText(ItemStack s, Level l, List<Component> t, TooltipFlag f) {
            super.appendHoverText(s, l, t, f);
            agregarTooltip(t, metal, Tipo.PALA, s);
        }
    }

    public static class Azada extends HoeItem implements ConFilo {
        private final Metal metal;
        public Azada(Metal metal, Properties props) {
            super(tier(metal), (int) AtributosHerramientas.cobre(Tipo.AZADA).danio(),
                    AtributosHerramientas.cobre(Tipo.AZADA).velocidadAtaque(), props);
            this.metal = metal;
        }
        @Override public Metal metal() { return metal; }
        @Override public Tipo tipo() { return Tipo.AZADA; }
        @Override public float getDestroySpeed(ItemStack stack, BlockState state) {
            float base = super.getDestroySpeed(stack, state);
            if (base <= 1.0f) return base;
            return velocidad(this, stack);
        }
        @Override public void appendHoverText(ItemStack s, Level l, List<Component> t, TooltipFlag f) {
            super.appendHoverText(s, l, t, f);
            agregarTooltip(t, metal, Tipo.AZADA, s);
        }
    }

    /** Martillo (de cobre o bronce): sirve para forjar y remachar; no pica bloques. */
    public static class Martillo extends Item implements ConFilo {
        private final Metal metal;
        public Martillo(Metal metal, Properties props) {
            super(props.durability(AtributosHerramientas.de(metal, Tipo.MARTILLO).durabilidad()));
            this.metal = metal;
        }
        @Override public Metal metal() { return metal; }
        @Override public Tipo tipo() { return Tipo.MARTILLO; }
        @Override public void appendHoverText(ItemStack s, Level l, List<Component> t, TooltipFlag f) {
            super.appendHoverText(s, l, t, f);
            agregarTooltip(t, metal, Tipo.MARTILLO, s);
            t.add(Component.translatable("tooltip.erosionflow.martillo_cobre").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
