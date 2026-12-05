package com.example.monsterchest;

import net.minecraft.entity.ai.pathing.MobNavigation;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Ground navigation that can refresh its route during a short hop. */
public class MimicNavigation extends MobNavigation {
    public MimicNavigation(MobEntity entity, World world) {
        super(entity, world);
    }

    @Override
    protected boolean isAtValidPosition() {
        if (super.isAtValidPosition()) {
            return true;
        }
        // LandPathNodeMaker projects an airborne start onto the ground beneath it.
        // Keep that option for low hops, without treating a long fall as grounded.
        for (int depth = 1; depth <= 2; depth++) {
            BlockPos below = entity.getBlockPos().down(depth);
            if (!world.getBlockState(below).getCollisionShape(world, below).isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
