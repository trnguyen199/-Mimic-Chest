package com.example.monsterchest;

import net.minecraft.entity.Entity;
import net.minecraft.util.EntityDamageSource;

/** 1.16.5 equivalent of the armor/effect-bypassing damage type. */
final class MimicBiteDamageSource extends EntityDamageSource {
    MimicBiteDamageSource(Entity attacker) {
        super("monster_chest.mimic_bite", attacker);
        bypassArmor();
        bypassInvul();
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
