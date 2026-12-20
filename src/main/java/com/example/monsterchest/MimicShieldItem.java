package com.example.monsterchest;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ShieldItem;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

/** Spiked shield crafted from Mimic Teeth that reflects damage and slows attackers when blocking. */
public class MimicShieldItem extends ShieldItem {
    public static final float REFLECT_DAMAGE = 2.5f;
    private static final int SLOWNESS_TICKS = 30;

    public MimicShieldItem(Settings settings) {
        super(settings);
    }

    @Override
    public boolean canRepair(ItemStack stack, ItemStack ingredient) {
        return ingredient.isOf(MonsterChestMod.MIMIC_TOOTH) || super.canRepair(stack, ingredient);
    }

    public static void onBlockedAttack(PlayerEntity defender, LivingEntity attacker) {
        if (defender.getWorld().isClient || attacker == null || !attacker.isAlive()) {
            return;
        }
        attacker.damage(defender.getWorld().getDamageSources().thorns(defender), REFLECT_DAMAGE);
        attacker.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, SLOWNESS_TICKS, 0), defender);
        defender.getWorld().playSound(null, defender.getBlockPos(),
                SoundEvents.ENTITY_EVOKER_FANGS_ATTACK, SoundCategory.PLAYERS, 0.7f, 1.3f);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("item.monster_chest.mimic_shield.tooltip").formatted(Formatting.DARK_PURPLE));
        super.appendTooltip(stack, context, tooltip, type);
    }
}
