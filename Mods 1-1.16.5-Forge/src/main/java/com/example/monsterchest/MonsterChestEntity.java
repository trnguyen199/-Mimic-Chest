package com.example.monsterchest;

import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntitySize;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.Pose;
import net.minecraft.entity.ai.attributes.AttributeModifierMap;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.HurtByTargetGoal;
import net.minecraft.entity.ai.goal.LookAtGoal;
import net.minecraft.entity.ai.goal.NearestAttackableTargetGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.monster.MonsterEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.IPacket;
import net.minecraft.pathfinding.PathNavigator;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.util.DamageSource;
import net.minecraft.util.Direction;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.network.NetworkHooks;

/** A persistent, ground-navigating mimic, with a server-timed bite. */
public class MonsterChestEntity extends MonsterEntity {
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
        xpReward = 5;
        maxUpStep = 1.0f;
    }

    @Override
    public IPacket<?> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntitySize dimensions) {
        return 0.85f;
    }

    @Override
    protected PathNavigator createNavigation(World world) {
        return new MimicNavigation(this, world);
    }

    public static AttributeModifierMap.MutableAttribute createMimicAttributes() {
        return MonsterEntity.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24)
                .add(Attributes.MOVEMENT_SPEED, 0.54)
                .add(Attributes.ATTACK_DAMAGE, 8)
                .add(Attributes.ATTACK_KNOCKBACK, 0.25)
                .add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new SwimGoal(this));
        goalSelector.addGoal(1, new ReturnHomeGoal());
        goalSelector.addGoal(2, new PursuitGoal());
        goalSelector.addGoal(4, new LookAtGoal(this, PlayerEntity.class, 10));
        targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return !returningHome && lockedTargetUuid == null && super.canUse();
            }
        });
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<PlayerEntity>(this, PlayerEntity.class, 1, true, false, null) {
            @Override
            public boolean canUse() {
                return !returningHome && lockedTargetUuid == null && super.canUse();
            }
        });
    }

    public boolean isWithinMeleeAttackRange(LivingEntity target) {
        AxisAlignedBB box = getBoundingBox();
        Entity vehicle = getVehicle();
        if (vehicle != null) {
            AxisAlignedBB mount = vehicle.getBoundingBox();
            box = new AxisAlignedBB(Math.min(box.minX, mount.minX), box.minY,
                    Math.min(box.minZ, mount.minZ), Math.max(box.maxX, mount.maxX), box.maxY,
                    Math.max(box.maxZ, mount.maxZ));
        }
        return box.inflate(Math.sqrt(2.04f) - 0.6f, 0, Math.sqrt(2.04f) - 0.6f).intersects(target.getBoundingBox());
    }

    private void beginBite(LivingEntity target) {
        if (biteTicks > 0 || level.isClientSide) {
            return;
        }
        biteTicks = BITE_DURATION;
        biteTarget = target;
        level.broadcastEntityEvent(this, BITE_STATUS);
        playSound(SoundEvents.CHEST_CLOSE, 0.8f, 0.6f);
    }

    @Override
    public void tick() {
        super.tick();
        if (biteTicks > 0) {
            --biteTicks;
            if (!level.isClientSide && biteTicks == BITE_DURATION / 2 && isAlive()
                    && biteTarget != null && biteTarget.isAlive()
                    && isWithinMeleeAttackRange(biteTarget) && canSee(biteTarget)) {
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
            if (lockedTarget == null || lockedTarget.removed || lockedTarget.level != level) {
                lockedTarget = level.getPlayerByUUID(lockedTargetUuid);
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
                if (position().distanceToSqr(Vector3d.atBottomCenterOf(homePos)) <= 0.75 * 0.75
                        || returnTicks >= RETURN_TIMEOUT_TICKS) {
                    restoreChest();
                }
                return;
            }
            if (pursuedTarget != null && !pursuedTarget.isAlive()) {
                beginReturnHome();
                return;
            }
            LivingEntity currentTarget = getTarget();
            if (currentTarget != null) {
                pursuedTarget = currentTarget;
            }
            if (currentTarget != null && currentTarget.isAlive() && !currentTarget.removed
                    && currentTarget.level == level && canSee(currentTarget)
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
        if (target != null && target.isAlive() && isOnGround() && !isInWater()
                && !getNavigation().isDone() && distanceToSqr(target) > 16 && hopCooldown == 0
                && Math.abs(MathHelper.wrapDegrees(yawTo(target) - yRot)) < 35) {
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
        float elapsed = MathHelper.clamp(BITE_DURATION - biteTicks + tickDelta, 0, BITE_DURATION);
        return MathHelper.sin((float) Math.PI * elapsed / BITE_DURATION);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (level.isClientSide || returningHome || !(target instanceof LivingEntity) || !target.isAlive()) {
            return false;
        }
        LivingEntity victim = (LivingEntity) target;
        if (victim instanceof PlayerEntity && (((PlayerEntity) victim).isCreative() || victim.isSpectator())) {
            return false;
        }
        DamageSource bite = new MimicBiteDamageSource(this);
        int previousRegen = victim.invulnerableTime;
        victim.invulnerableTime = 0;
        boolean hit = victim.hurt(bite, victim.getMaxHealth() * BITE_HEALTH_FRACTION);
        if (!hit) {
            victim.invulnerableTime = previousRegen;
        }
        if (hit && victim.isAlive()) {
            victim.addEffect(new EffectInstance(Effects.POISON, POISON_DURATION_TICKS, 1));
        }
        if (hit && victim instanceof PlayerEntity && !victim.isAlive()) {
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
        return target != null && target.isAlive() && !target.removed && target.level == level
                && (!(target instanceof PlayerEntity) || (!((PlayerEntity) target).isCreative() && !target.isSpectator()));
    }

    private boolean canPursue(LivingEntity target) {
        double range = getAttributeValue(Attributes.FOLLOW_RANGE);
        return !returningHome && isEligibleTarget(target) && distanceToSqr(target) <= range * range;
    }

    private float yawTo(LivingEntity target) {
        return (float) (MathHelper.atan2(target.getZ() - getZ(), target.getX() - getX()) * 180 / Math.PI) - 90;
    }

    public void lockTarget(PlayerEntity player) {
        if (returningHome || !isEligibleTarget(player)) {
            return;
        }
        lockedTargetUuid = player.getUUID();
        lockedTarget = player;
        pursuedTarget = player;
        unseenTicks = 0;
        super.setTarget(player);
        float yaw = yawTo(player);
        this.yRot = yaw;
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        getLookControl().setLookAt(player, 60, 60);
    }

    public void startPursuit() {
        LivingEntity target = getTarget();
        if (!isOnGround() && !level.noCollision(this, getBoundingBox().move(0, -0.05, 0))) {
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
        BlockState existing = level.getBlockState(homePos);
        if (existing.is(MonsterChestMod.MONSTER_CHEST.get())) {
            remove();
        } else if (existing.isAir()) {
            if (level.setBlock(homePos, MonsterChestMod.MONSTER_CHEST.get().defaultBlockState()
                    .setValue(MonsterChestBlock.FACING, homeFacing), 3)) {
                level.playSound(null, homePos, SoundEvents.CHEST_CLOSE,
                        SoundCategory.HOSTILE, 0.8f, 0.8f);
                remove();
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundNBT nbt) {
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
    public void readAdditionalSaveData(CompoundNBT nbt) {
        super.readAdditionalSaveData(nbt);
        if (nbt.contains("MimicHome", 4)) {
            setHome(BlockPos.of(nbt.getLong("MimicHome")),
                    Direction.from3DDataValue(nbt.getInt("MimicHomeFacing")));
            returningHome = nbt.getBoolean("MimicReturning");
            returnTicks = MathHelper.clamp(nbt.getInt("MimicReturnTicks"), 0, RETURN_TIMEOUT_TICKS);
        }
        if (!returningHome && nbt.hasUUID("MimicTarget")) {
            lockedTargetUuid = nbt.getUUID("MimicTarget");
            lockedTarget = level.getPlayerByUUID(lockedTargetUuid);
        }
    }

    private class PursuitGoal extends Goal {
        private int repathTicks;
        private int attackCooldown;
        private int lastPathAge;
        private int stuckTicks;
        private Vector3d lastPathTarget;
        private Vector3d progressPos;

        PursuitGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return canPursue(getTarget());
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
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
            if (isWithinMeleeAttackRange(target) && canSee(target)) {
                getNavigation().stop();
                setDeltaMovement(getDeltaMovement().multiply(0.35, 1, 0.35));
                if (attackCooldown == 0 && biteTicks == 0) {
                    beginBite(target);
                    attackCooldown = 20;
                }
                return;
            }

            if (Math.pow(getX() - progressPos.x, 2) + Math.pow(getZ() - progressPos.z, 2) >= 0.04) {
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
