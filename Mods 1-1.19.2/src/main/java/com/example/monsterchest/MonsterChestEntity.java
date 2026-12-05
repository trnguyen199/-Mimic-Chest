package com.example.monsterchest;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.ai.pathing.EntityNavigation;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.block.Block;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.EnumSet;
import java.util.UUID;

/** A persistent, ground-navigating mimic, with a server-timed bite. */
public class MonsterChestEntity extends HostileEntity {
    private static final byte BITE_STATUS = 100;
    private static final int BITE_DURATION = 12;
    private static final float BITE_HEALTH_FRACTION = 0.40f;
    private static final int POISON_DURATION_TICKS = 200;
    private static final int LOST_TARGET_TICKS = 100;
    private static final int RETURN_TIMEOUT_TICKS = 200;
    private int biteTicks;
    private int hopCooldown;
    private LivingEntity biteTarget;
    private BlockPos homePos;
    private Direction homeFacing = Direction.NORTH;
    private LivingEntity pursuedTarget;
    private boolean returningHome;
    private int unseenTicks;
    private int returnTicks;
    private UUID lockedTargetUuid;
    private PlayerEntity lockedTarget;

    public MonsterChestEntity(EntityType<? extends MonsterChestEntity> type, World world) {
        super(type, world);
        experiencePoints = 5;
        stepHeight = 1.0f;
    }

    @Override
    protected float getActiveEyeHeight(EntityPose pose, EntityDimensions dimensions) {
        return 0.85f;
    }

    @Override
    protected EntityNavigation createNavigation(World world) {
        return new MimicNavigation(this, world);
    }

    public static DefaultAttributeContainer.Builder createMimicAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 24)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.54)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 8)
                .add(EntityAttributes.GENERIC_ATTACK_KNOCKBACK, 0.25)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 32);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new ReturnHomeGoal());
        goalSelector.add(2, new PursuitGoal());
        goalSelector.add(4, new LookAtEntityGoal(this, PlayerEntity.class, 10));
        targetSelector.add(1, new RevengeGoal(this) {
            @Override
            public boolean canStart() {
                return !returningHome && lockedTargetUuid == null && super.canStart();
            }
        });
        targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, 1, true, false, null) {
            @Override
            public boolean canStart() {
                return !returningHome && lockedTargetUuid == null && super.canStart();
            }
        });
    }

    // Port of the 1.21.1 melee attack box, including the horizontal mount bounds.
    public boolean isInAttackRange(LivingEntity target) {
        var box = getBoundingBox();
        Entity vehicle = getVehicle();
        if (vehicle != null) {
            var mount = vehicle.getBoundingBox();
            box = new net.minecraft.util.math.Box(Math.min(box.minX, mount.minX), box.minY,
                    Math.min(box.minZ, mount.minZ), Math.max(box.maxX, mount.maxX), box.maxY,
                    Math.max(box.maxZ, mount.maxZ));
        }
        return box.expand(Math.sqrt(2.04f) - 0.6f, 0, Math.sqrt(2.04f) - 0.6f).intersects(target.getBoundingBox());
    }

    private void beginBite(LivingEntity target) {
        if (biteTicks > 0 || getEntityWorld().isClient) {
            return;
        }
        biteTicks = BITE_DURATION;
        biteTarget = target;
        getEntityWorld().sendEntityStatus(this, BITE_STATUS);
        playSound(SoundEvents.BLOCK_CHEST_CLOSE, 0.8f, 0.6f);
    }

    @Override
    public void tick() {
        super.tick();
        if (biteTicks > 0) {
            --biteTicks;
            // The jaw reaches its closed position halfway through the animation.
            if (!getEntityWorld().isClient && biteTicks == BITE_DURATION / 2 && isAlive()
                    && biteTarget != null && biteTarget.isAlive()
                    && isInAttackRange(biteTarget) && canSee(biteTarget)) {
                tryAttack(biteTarget);
                playSound(SoundEvents.ENTITY_EVOKER_FANGS_ATTACK, 0.65f, 1.15f);
            }
            if (biteTicks == 0) {
                biteTarget = null;
            }
        }
    }

    @Override
    protected void mobTick() {
        super.mobTick();
        if (!returningHome && lockedTargetUuid != null) {
            if (lockedTarget == null || lockedTarget.isRemoved() || lockedTarget.getEntityWorld() != getEntityWorld()) {
                lockedTarget = getEntityWorld().getPlayerByUuid(lockedTargetUuid);
            }
            if (isEligibleTarget(lockedTarget)) {
                super.setTarget(lockedTarget);
            } else {
                super.setTarget(null);
            }
        }
        if (homePos != null) {
            if (returningHome) {
                ++returnTicks;
                if (getPos().squaredDistanceTo(Vec3d.ofBottomCenter(homePos)) <= 0.75 * 0.75
                        || returnTicks >= RETURN_TIMEOUT_TICKS) {
                    restoreChest();
                }
                return;
            }
            // Keep the previous target long enough to notice death after vanilla AI clears it.
            if (pursuedTarget != null && !pursuedTarget.isAlive()) {
                beginReturnHome();
                return;
            }
            LivingEntity currentTarget = getTarget();
            if (currentTarget != null) {
                pursuedTarget = currentTarget;
            }
            if (currentTarget != null && currentTarget.isAlive() && !currentTarget.isRemoved()
                    && currentTarget.getEntityWorld() == getEntityWorld() && canSee(currentTarget)
                    && squaredDistanceTo(currentTarget) <= Math.pow(getAttributeValue(EntityAttributes.GENERIC_FOLLOW_RANGE), 2)) {
                unseenTicks = 0;
            } else if (++unseenTicks >= LOST_TARGET_TICKS) {
                beginReturnHome();
                return;
            }
        }
        if (hopCooldown > 0) {
            --hopCooldown;
        }
        LivingEntity target = getTarget();
        // Hop only on a straight, distant approach; let navigation handle close turns and obstacles.
        if (target != null && target.isAlive() && isOnGround() && !isTouchingWater()
                && !getNavigation().isIdle() && squaredDistanceTo(target) > 16 && hopCooldown == 0
                && Math.abs(MathHelper.wrapDegrees(yawTo(target) - getYaw())) < 35) {
            getJumpControl().setActive();
            hopCooldown = 22 + random.nextInt(5);
        }
    }

    @Override
    public void handleStatus(byte status) {
        if (status == BITE_STATUS) {
            biteTicks = BITE_DURATION;
        } else {
            super.handleStatus(status);
        }
    }

    public float getBiteProgress(float tickDelta) {
        if (biteTicks <= 0) {
            return 0;
        }
        float elapsed = MathHelper.clamp(BITE_DURATION - biteTicks + tickDelta, 0, BITE_DURATION);
        return MathHelper.sin((float) Math.PI * elapsed / BITE_DURATION);
    }

    @Override
    public boolean tryAttack(Entity target) {
        if (getEntityWorld().isClient || returningHome || !(target instanceof LivingEntity victim) || !victim.isAlive()) {
            return false;
        }
        // Percentage damage bypasses armor and protection; game-mode immunity stays explicit.
        if (victim instanceof PlayerEntity player && (player.isCreative() || player.isSpectator())) {
            return false;
        }
        DamageSource bite = new MimicBiteDamageSource(this);
        // 1.19.2 has no bypasses_cooldown damage tag. Preserve the bite through hurt cooldown.
        int previousRegen = victim.timeUntilRegen;
        victim.timeUntilRegen = 0;
        boolean hit = victim.damage(bite, victim.getMaxHealth() * BITE_HEALTH_FRACTION);
        if (!hit) {
            victim.timeUntilRegen = previousRegen;
        }
        if (hit && victim.isAlive()) {
            victim.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, POISON_DURATION_TICKS, 1), this);
        }
        if (hit && victim instanceof PlayerEntity && !victim.isAlive()) {
            beginReturnHome();
        }
        return hit;
    }

    public void setHome(BlockPos pos, Direction facing) {
        homePos = pos.toImmutable();
        homeFacing = facing.getAxis().isHorizontal() ? facing : Direction.NORTH;
        returningHome = false;
        unseenTicks = 0;
        returnTicks = 0;
    }

    public BlockPos getHomePos() {
        return homePos;
    }

    public Direction getHomeFacing() {
        return homeFacing;
    }

    public boolean isReturningHome() {
        return returningHome;
    }

    private boolean isEligibleTarget(LivingEntity target) {
        return target != null && target.isAlive() && !target.isRemoved() && target.getEntityWorld() == getEntityWorld()
                && (!(target instanceof PlayerEntity player) || (!player.isCreative() && !player.isSpectator()));
    }

    private boolean canPursue(LivingEntity target) {
        double range = getAttributeValue(EntityAttributes.GENERIC_FOLLOW_RANGE);
        return !returningHome && isEligibleTarget(target) && squaredDistanceTo(target) <= range * range;
    }

    private float yawTo(LivingEntity target) {
        return (float) (MathHelper.atan2(target.getZ() - getZ(), target.getX() - getX()) * 180 / Math.PI) - 90;
    }

    public void lockTarget(PlayerEntity player) {
        if (returningHome || !isEligibleTarget(player)) {
            return;
        }
        lockedTargetUuid = player.getUuid();
        lockedTarget = player;
        pursuedTarget = player;
        unseenTicks = 0;
        super.setTarget(player);
        float yaw = yawTo(player);
        setYaw(yaw);
        setBodyYaw(yaw);
        setHeadYaw(yaw);
        getLookControl().lookAt(player, 60, 60);
    }

    public void startPursuit() {
        LivingEntity target = getTarget();
        // A freshly spawned mob has not had its first physics tick yet.
        if (!isOnGround() && !getEntityWorld().isSpaceEmpty(this, getBoundingBox().offset(0, -0.05, 0))) {
            setOnGround(true);
        }
        if (canPursue(target)) {
            getNavigation().startMovingTo(target, 1.1);
        }
    }

    @Override
    public void setTarget(LivingEntity target) {
        if (returningHome && target != null) {
            return;
        }
        if (lockedTargetUuid != null) {
            if (target != null && !lockedTargetUuid.equals(target.getUuid())) {
                return;
            }
            if (target == null && canPursue(lockedTarget)) {
                return;
            }
        }
        super.setTarget(target);
    }

    private void beginReturnHome() {
        if (homePos == null || returningHome) {
            return;
        }
        returningHome = true;
        returnTicks = 0;
        biteTicks = 0;
        biteTarget = null;
        pursuedTarget = null;
        lockedTargetUuid = null;
        lockedTarget = null;
        setTarget(null);
        getNavigation().stop();
    }

    private void restoreChest() {
        var existing = getEntityWorld().getBlockState(homePos);
        if (existing.isOf(MonsterChestMod.MONSTER_CHEST)) {
            discard();
        } else if (existing.isAir()) {
            // Return by path first; this also recovers safely if terrain blocks the path.
            if (getEntityWorld().setBlockState(homePos, MonsterChestMod.MONSTER_CHEST.getDefaultState()
                    .with(MonsterChestBlock.FACING, homeFacing), Block.NOTIFY_ALL)) {
                getEntityWorld().playSound(null, homePos, SoundEvents.BLOCK_CHEST_CLOSE,
                        SoundCategory.HOSTILE, 0.8f, 0.8f);
                discard();
            }
        }
        // An occupied home is left intact; restoration is retried when it becomes free.
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        if (homePos != null) {
            nbt.putLong("MimicHome", homePos.asLong());
            nbt.putInt("MimicHomeFacing", homeFacing.getId());
            nbt.putBoolean("MimicReturning", returningHome);
            nbt.putInt("MimicReturnTicks", returnTicks);
        }
        if (lockedTargetUuid != null) {
            nbt.putUuid("MimicTarget", lockedTargetUuid);
        }
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("MimicHome", NbtElement.LONG_TYPE)) {
            setHome(BlockPos.fromLong(nbt.getLong("MimicHome")),
                    Direction.byId(nbt.getInt("MimicHomeFacing")));
            returningHome = nbt.getBoolean("MimicReturning");
            returnTicks = MathHelper.clamp(nbt.getInt("MimicReturnTicks"), 0, RETURN_TIMEOUT_TICKS);
        }
        if (!returningHome && nbt.containsUuid("MimicTarget")) {
            lockedTargetUuid = nbt.getUuid("MimicTarget");
            lockedTarget = getEntityWorld().getPlayerByUuid(lockedTargetUuid);
        }
    }

    private class PursuitGoal extends Goal {
        private int repathTicks;
        private int attackCooldown;
        private int lastPathAge;
        private int stuckTicks;
        private Vec3d lastPathTarget;
        private Vec3d progressPos;

        PursuitGoal() {
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override
        public boolean canStart() {
            // A failed initial path must not hand control to idle movement.
            return canPursue(getTarget());
        }

        @Override
        public boolean shouldContinue() {
            return canStart();
        }

        @Override
        public boolean shouldRunEveryTick() {
            return true;
        }

        @Override
        public void start() {
            repathTicks = 0;
            attackCooldown = 0;
            lastPathTarget = null;
            progressPos = getPos();
            stuckTicks = 0;
        }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (!canPursue(target)) {
                return;
            }
            getLookControl().lookAt(target, 60, 60);
            if (attackCooldown > 0) {
                --attackCooldown;
            }
            if (isInAttackRange(target) && canSee(target)) {
                getNavigation().stop();
                setVelocity(getVelocity().multiply(0.35, 1, 0.35));
                if (attackCooldown == 0 && biteTicks == 0) {
                    beginBite(target);
                    attackCooldown = 20;
                }
                return;
            }

            if (getPos().subtract(progressPos).horizontalLengthSquared() >= 0.04) {
                progressPos = getPos();
                stuckTicks = 0;
            } else {
                ++stuckTicks;
            }
            if (repathTicks > 0) {
                --repathTicks;
            }
            if (repathTicks == 0 && (getNavigation().isIdle() || lastPathTarget == null
                    || target.getPos().squaredDistanceTo(lastPathTarget) > 0.25
                    || horizontalCollision || stuckTicks >= 10 || age - lastPathAge >= 20)) {
                getNavigation().startMovingTo(target, 1.1);
                lastPathTarget = target.getPos();
                lastPathAge = age;
                repathTicks = 4;
            }
            if (stuckTicks >= 12 && horizontalCollision && isOnGround()) {
                getJumpControl().setActive();
                repathTicks = 0;
                stuckTicks = 0;
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }

    private class ReturnHomeGoal extends Goal {
        private int repathTicks;

        ReturnHomeGoal() {
            setControls(EnumSet.of(Control.MOVE, Control.LOOK));
        }

        @Override
        public boolean canStart() {
            return returningHome && homePos != null;
        }

        @Override
        public boolean shouldContinue() {
            return canStart();
        }

        @Override
        public void start() {
            repathTicks = 0;
        }

        @Override
        public boolean shouldRunEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (--repathTicks <= 0) {
                getNavigation().startMovingTo(homePos.getX() + 0.5, homePos.getY(), homePos.getZ() + 0.5, 1.1);
                repathTicks = 20;
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.BLOCK_WOOD_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BLOCK_WOOD_BREAK;
    }
}
