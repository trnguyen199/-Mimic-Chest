package com.example.monsterchest;

import net.minecraft.entity.MobEntity;
import net.minecraft.pathfinding.GroundPathNavigator;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Ground navigation that can refresh its route during a short hop. */
public class MimicNavigation extends GroundPathNavigator {
    public MimicNavigation(MobEntity entity, World world) {
        super(entity, world);
    }

    @Override
    protected boolean canUpdatePath() {
        if (super.canUpdatePath()) {
            return true;
        }
        // Keep low hops able to repath without treating a long fall as grounded.
        for (int depth = 1; depth <= 2; depth++) {
            BlockPos below = mob.blockPosition().below(depth);
            if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
