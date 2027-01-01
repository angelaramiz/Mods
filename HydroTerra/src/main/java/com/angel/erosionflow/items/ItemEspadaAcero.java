package com.angel.erosionflow.items;

import com.angel.erosionflow.temperatura.TratamientoAcero;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Espada de acero cuyo tratamiento (templado/revenido) da daño extra (H3-F8). */
public class ItemEspadaAcero extends SwordItem {
    public ItemEspadaAcero(Tier tier, int attackDamage, float attackSpeed, Properties props) {
        super(tier, attackDamage, attackSpeed, props);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean ok = super.hurtEnemy(stack, target, attacker);
        var t = TratamientoAcero.leer(stack);
        double extra = TratamientoAcero.danioExtra(t);
        if (ok && extra > 0 && target.isAlive()) {
            target.hurt(attacker.damageSources().magic(), (float) extra);
        }
        return ok;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.erosionflow.espada_efecto"));
    }
}
