package com.example.monsterchest;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;

/** Ground navigation that can refresh its route during a short hop. */
public class MimicNavigation extends GroundPathNavigation {
    public MimicNavigation(Mob entity, Level world) {
        super(entity, world);
    }

    @Override
    protected boolean canUpdatePath() {
        if (super.canUpdatePath()) {
            return true;
        }
        // LandPathNodeMaker projects an airborne start onto the ground beneath it.
        // Keep that option for low hops, without treating a long fall as grounded.
        for (int depth = 1; depth <= 2; depth++) {
            BlockPos below = mob.blockPosition().below(depth);
            if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
