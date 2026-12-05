package com.example.monsterchest;

import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.EntityDamageSource;

/** 1.19.2 equivalent of the original armor/effect-bypassing damage type. */
final class MimicBiteDamageSource extends EntityDamageSource {
    MimicBiteDamageSource(Entity attacker) {
        super("monster_chest.mimic_bite", attacker);
        setBypassesArmor();
        setBypassesProtection();
        setUnblockable();
    }

    @Override
    public boolean isScaledWithDifficulty() {
        return false;
    }

    @Override
    public float getExhaustion() {
        return 0.1f;
    }
}
