package com.example.monsterchest;

import net.minecraft.world.damagesource.EntityDamageSource;
import net.minecraft.world.entity.Entity;

/** 1.19.2 equivalent of the original armor/effect-bypassing damage type. */
final class MimicBiteDamageSource extends EntityDamageSource {
    MimicBiteDamageSource(Entity attacker) {
        super("monster_chest.mimic_bite", attacker);
        bypassArmor();
        bypassEnchantments();
        bypassMagic();
    }

    @Override
    public boolean scalesWithDifficulty() {
        return false;
    }

    @Override
    public float getFoodExhaustion() {
        return 0.1f;
    }
}
