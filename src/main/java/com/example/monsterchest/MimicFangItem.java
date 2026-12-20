package com.example.monsterchest;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SwordItem;
import net.minecraft.item.ToolMaterials;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

/** Venomous dagger crafted from Mimic teeth that poisons targets and punishes poisoned foes. */
public class MimicFangItem extends SwordItem {
    private static final int POISON_TICKS = 60;
    private static final int SLOWNESS_TICKS = 40;
    private static final float POISONED_BONUS_DAMAGE = 2.0f;
    private static final float LIFESTEAL_AMOUNT = 1.5f;

    public MimicFangItem(Settings settings) {
        super(ToolMaterials.IRON, settings.attributeModifiers(
                SwordItem.createAttributeModifiers(ToolMaterials.IRON, 3, -2.1f)));
    }

    @Override
    public boolean canRepair(ItemStack stack, ItemStack ingredient) {
        return ingredient.isOf(MonsterChestMod.MIMIC_TOOTH) || super.canRepair(stack, ingredient);
    }

    @Override
    public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!attacker.getWorld().isClient) {
            if (target.hasStatusEffect(StatusEffects.POISON)) {
                target.damage(attacker.getWorld().getDamageSources().magic(), POISONED_BONUS_DAMAGE);
            }
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, POISON_TICKS, 0), attacker);
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, SLOWNESS_TICKS, 0), attacker);
            attacker.heal(LIFESTEAL_AMOUNT);
        }
        return super.postHit(stack, target, attacker);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("item.monster_chest.mimic_fang.tooltip").formatted(Formatting.DARK_PURPLE));
        super.appendTooltip(stack, context, tooltip, type);
    }
}
