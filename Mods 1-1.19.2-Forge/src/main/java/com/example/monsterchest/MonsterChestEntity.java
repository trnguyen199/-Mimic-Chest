package com.example.monsterchest;

import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraftforge.network.NetworkHooks;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/** A persistent, ground-navigating mimic, with a server-timed bite. */
public class MonsterChestEntity extends Monster {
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
    private Player lockedTarget;

    public MonsterChestEntity(EntityType<? extends MonsterChestEntity> type, Level world) {
        super(type, world);
        xpReward = 5;
        maxUpStep = 1.0f;
    }

    @Override
    public Packet<?> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) {
        return 0.85f;
    }

    @Override
    protected PathNavigation createNavigation(Level world) {
        return new MimicNavigation(this, world);
    }

    public static AttributeSupplier.Builder createMimicAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24)
                .add(Attributes.MOVEMENT_SPEED, 0.54)
                .add(Attributes.ATTACK_DAMAGE, 8)
                .add(Attributes.ATTACK_KNOCKBACK, 0.25)
                .add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new ReturnHomeGoal());
        goalSelector.addGoal(2, new PursuitGoal());
        goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 10));
        targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return !returningHome && lockedTargetUuid == null && super.canUse();
            }
        });
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 1, true, false, null) {
            @Override
            public boolean canUse() {
                return !returningHome && lockedTargetUuid == null && super.canUse();
            }
        });
    }

    // Port of the 1.21.1 melee attack box, including the horizontal mount bounds.
    public boolean isWithinMeleeAttackRange(LivingEntity target) {
        var box = getBoundingBox();
        Entity vehicle = getVehicle();
        if (vehicle != null) {
            var mount = vehicle.getBoundingBox();
            box = new net.minecraft.world.phys.AABB(Math.min(box.minX, mount.minX), box.minY,
                    Math.min(box.minZ, mount.minZ), Math.max(box.maxX, mount.maxX), box.maxY,
                    Math.max(box.maxZ, mount.maxZ));
        }
        return box.inflate(Math.sqrt(2.04f) - 0.6f, 0, Math.sqrt(2.04f) - 0.6f).intersects(target.getBoundingBox());
    }

    private void beginBite(LivingEntity target) {
        if (biteTicks > 0 || getCommandSenderWorld().isClientSide) {
            return;
        }
        biteTicks = BITE_DURATION;
        biteTarget = target;
        getCommandSenderWorld().broadcastEntityEvent(this, BITE_STATUS);
        playSound(SoundEvents.CHEST_CLOSE, 0.8f, 0.6f);
    }

    @Override
    public void tick() {
        super.tick();
        if (biteTicks > 0) {
            --biteTicks;
            // The jaw reaches its closed position halfway through the animation.
            if (!getCommandSenderWorld().isClientSide && biteTicks == BITE_DURATION / 2 && isAlive()
                    && biteTarget != null && biteTarget.isAlive()
                    && isWithinMeleeAttackRange(biteTarget) && hasLineOfSight(biteTarget)) {
                doHurtTarget(biteTarget);
                playSound(SoundEvents.EVOKER_FANGS_ATTACK, 0.65f, 1.15f);
            }
            if (biteTicks == 0) {
                biteTarget = null;
            }
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!returningHome && lockedTargetUuid != null) {
            if (lockedTarget == null || lockedTarget.isRemoved() || lockedTarget.getCommandSenderWorld() != getCommandSenderWorld()) {
                lockedTarget = getCommandSenderWorld().getPlayerByUUID(lockedTargetUuid);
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
                if (position().distanceToSqr(Vec3.atBottomCenterOf(homePos)) <= 0.75 * 0.75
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
                    && currentTarget.getCommandSenderWorld() == getCommandSenderWorld() && hasLineOfSight(currentTarget)
                    && distanceToSqr(currentTarget) <= Math.pow(getAttributeValue(Attributes.FOLLOW_RANGE), 2)) {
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
        if (target != null && target.isAlive() && isOnGround() && !isInWater()
                && !getNavigation().isDone() && distanceToSqr(target) > 16 && hopCooldown == 0
                && Math.abs(Mth.wrapDegrees(yawTo(target) - getYRot())) < 35) {
            getJumpControl().jump();
            hopCooldown = 22 + random.nextInt(5);
        }
    }

    @Override
    public void handleEntityEvent(byte status) {
        if (status == BITE_STATUS) {
            biteTicks = BITE_DURATION;
        } else {
            super.handleEntityEvent(status);
        }
    }

    public float getBiteProgress(float tickDelta) {
        if (biteTicks <= 0) {
            return 0;
        }
        float elapsed = Mth.clamp(BITE_DURATION - biteTicks + tickDelta, 0, BITE_DURATION);
        return Mth.sin((float) Math.PI * elapsed / BITE_DURATION);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (getCommandSenderWorld().isClientSide || returningHome || !(target instanceof LivingEntity victim) || !victim.isAlive()) {
            return false;
        }
        // Percentage damage bypasses armor and protection; game-mode immunity stays explicit.
        if (victim instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return false;
        }
        DamageSource bite = new MimicBiteDamageSource(this);
        // 1.19.2 has no bypasses_cooldown damage tag. Preserve the bite through hurt cooldown.
        int previousRegen = victim.invulnerableTime;
        victim.invulnerableTime = 0;
        boolean hit = victim.hurt(bite, victim.getMaxHealth() * BITE_HEALTH_FRACTION);
        if (!hit) {
            victim.invulnerableTime = previousRegen;
        }
        if (hit && victim.isAlive()) {
            victim.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_DURATION_TICKS, 1), this);
        }
        if (hit && victim instanceof Player && !victim.isAlive()) {
            beginReturnHome();
        }
        return hit;
    }

    public void setHome(BlockPos pos, Direction facing) {
        homePos = pos.immutable();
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
        return target != null && target.isAlive() && !target.isRemoved() && target.getCommandSenderWorld() == getCommandSenderWorld()
                && (!(target instanceof Player player) || (!player.isCreative() && !player.isSpectator()));
    }

    private boolean canPursue(LivingEntity target) {
        double range = getAttributeValue(Attributes.FOLLOW_RANGE);
        return !returningHome && isEligibleTarget(target) && distanceToSqr(target) <= range * range;
    }

    private float yawTo(LivingEntity target) {
        return (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * 180 / Math.PI) - 90;
    }

    public void lockTarget(Player player) {
        if (returningHome || !isEligibleTarget(player)) {
            return;
        }
        lockedTargetUuid = player.getUUID();
        lockedTarget = player;
        pursuedTarget = player;
        unseenTicks = 0;
        super.setTarget(player);
        float yaw = yawTo(player);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        getLookControl().setLookAt(player, 60, 60);
    }

    public void startPursuit() {
        LivingEntity target = getTarget();
        // A freshly spawned mob has not had its first physics tick yet.
        if (!isOnGround() && !getCommandSenderWorld().noCollision(this, getBoundingBox().move(0, -0.05, 0))) {
            setOnGround(true);
        }
        if (canPursue(target)) {
            getNavigation().moveTo(target, 1.1);
        }
    }

    @Override
    public void setTarget(LivingEntity target) {
        if (returningHome && target != null) {
            return;
        }
        if (lockedTargetUuid != null) {
            if (target != null && !lockedTargetUuid.equals(target.getUUID())) {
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
        var existing = getCommandSenderWorld().getBlockState(homePos);
        if (existing.is(MonsterChestMod.MONSTER_CHEST.get())) {
            discard();
        } else if (existing.isAir()) {
            // Return by path first; this also recovers safely if terrain blocks the path.
            if (getCommandSenderWorld().setBlock(homePos, MonsterChestMod.MONSTER_CHEST.get().defaultBlockState()
                    .setValue(MonsterChestBlock.FACING, homeFacing), Block.UPDATE_ALL)) {
                getCommandSenderWorld().playSound(null, homePos, SoundEvents.CHEST_CLOSE,
                        SoundSource.HOSTILE, 0.8f, 0.8f);
                discard();
            }
        }
        // An occupied home is left intact; restoration is retried when it becomes free.
    }

    @Override
    public void addAdditionalSaveData(CompoundTag nbt) {
        super.addAdditionalSaveData(nbt);
        if (homePos != null) {
            nbt.putLong("MimicHome", homePos.asLong());
            nbt.putInt("MimicHomeFacing", homeFacing.get3DDataValue());
            nbt.putBoolean("MimicReturning", returningHome);
            nbt.putInt("MimicReturnTicks", returnTicks);
        }
        if (lockedTargetUuid != null) {
            nbt.putUUID("MimicTarget", lockedTargetUuid);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag nbt) {
        super.readAdditionalSaveData(nbt);
        if (nbt.contains("MimicHome", Tag.TAG_LONG)) {
            setHome(BlockPos.of(nbt.getLong("MimicHome")),
                    Direction.from3DDataValue(nbt.getInt("MimicHomeFacing")));
            returningHome = nbt.getBoolean("MimicReturning");
            returnTicks = Mth.clamp(nbt.getInt("MimicReturnTicks"), 0, RETURN_TIMEOUT_TICKS);
        }
        if (!returningHome && nbt.hasUUID("MimicTarget")) {
            lockedTargetUuid = nbt.getUUID("MimicTarget");
            lockedTarget = getCommandSenderWorld().getPlayerByUUID(lockedTargetUuid);
        }
    }

    private class PursuitGoal extends Goal {
        private int repathTicks;
        private int attackCooldown;
        private int lastPathAge;
        private int stuckTicks;
        private Vec3 lastPathTarget;
        private Vec3 progressPos;

        PursuitGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            // A failed initial path must not hand control to idle movement.
            return canPursue(getTarget());
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            repathTicks = 0;
            attackCooldown = 0;
            lastPathTarget = null;
            progressPos = position();
            stuckTicks = 0;
        }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (!canPursue(target)) {
                return;
            }
            getLookControl().setLookAt(target, 60, 60);
            if (attackCooldown > 0) {
                --attackCooldown;
            }
            if (isWithinMeleeAttackRange(target) && hasLineOfSight(target)) {
                getNavigation().stop();
                setDeltaMovement(getDeltaMovement().multiply(0.35, 1, 0.35));
                if (attackCooldown == 0 && biteTicks == 0) {
                    beginBite(target);
                    attackCooldown = 20;
                }
                return;
            }

            if (position().subtract(progressPos).horizontalDistanceSqr() >= 0.04) {
                progressPos = position();
                stuckTicks = 0;
            } else {
                ++stuckTicks;
            }
            if (repathTicks > 0) {
                --repathTicks;
            }
            if (repathTicks == 0 && (getNavigation().isDone() || lastPathTarget == null
                    || target.position().distanceToSqr(lastPathTarget) > 0.25
                    || horizontalCollision || stuckTicks >= 10 || tickCount - lastPathAge >= 20)) {
                getNavigation().moveTo(target, 1.1);
                lastPathTarget = target.position();
                lastPathAge = tickCount;
                repathTicks = 4;
            }
            if (stuckTicks >= 12 && horizontalCollision && isOnGround()) {
                getJumpControl().jump();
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
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return returningHome && homePos != null;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            repathTicks = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (--repathTicks <= 0) {
                getNavigation().moveTo(homePos.getX() + 0.5, homePos.getY(), homePos.getZ() + 0.5, 1.1);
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
        return SoundEvents.WOOD_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WOOD_BREAK;
    }
}
