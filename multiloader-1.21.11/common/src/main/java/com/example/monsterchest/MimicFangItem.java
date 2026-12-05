package com.example.monsterchest;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;

public class MimicFangItem extends Item {
    public MimicFangItem(ResourceKey<Item> key) {
        super(new Item.Properties().sword(ToolMaterial.IRON, 3.0f, -2.1f).setId(key));
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker.level() instanceof ServerLevel serverLevel) {
            if (target.hasEffect(MobEffects.POISON)) {
                target.hurtServer(serverLevel, attacker.damageSources().magic(), 2.0f);
            }
            target.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0), attacker);
        }
        super.hurtEnemy(stack, target, attacker);
    }
}
