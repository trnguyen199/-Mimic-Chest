package com.example.monsterchest;

import net.minecraft.block.Block;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.pathing.EntityNavigation;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;

/** A persistent, ground-navigating mimic with bite, tongue grapple, lunge dash, and ambush repacking. */
public class MonsterChestEntity extends HostileEntity {
    private static final byte BITE_STATUS = 100;
    private static final byte TONGUE_STATUS = 101;
    private static final byte LUNGE_STATUS = 102;

    private static final int BITE_DURATION = 12;
    private static final int TONGUE_DURATION = 10;
    private static final int TONGUE_COOLDOWN_TICKS = 90;
    private static final double TONGUE_MIN_DIST_SQ = 16.0;
    private static final double TONGUE_MAX_DIST_SQ = 42.25;
    private static final int TONGUE_SLOWNESS_TICKS = 40;

    private static final int LUNGE_WINDUP_TICKS = 6;
    private static final int LUNGE_DASH_TICKS = 8;
    private static final int LUNGE_TOTAL_DURATION = LUNGE_WINDUP_TICKS + LUNGE_DASH_TICKS;
    private static final int LUNGE_COOLDOWN_TICKS = 110;
    private static final double LUNGE_MIN_DIST_SQ = 42.25;
    private static final double LUNGE_MAX_DIST_SQ = 144.0;

    private static final int LOST_TARGET_TICKS = 100;
    private static final int RETURN_TIMEOUT_TICKS = 200;
    private static final int BLOCKED_ORIGIN_GRACE_TICKS = 100;

    private static final RegistryKey<DamageType> BITE_DAMAGE = RegistryKey.of(
            RegistryKeys.DAMAGE_TYPE, Identifier.of(MonsterChestMod.MOD_ID, "mimic_bite"));

    private int biteTicks;
    private int tongueTicks;
    private int tongueCooldown;
    private int lungeTicks;
    private int lungeCooldown;
    private int hopCooldown;
    private LivingEntity biteTarget;
    private LivingEntity lungeTarget;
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
        applyConfiguredStats();
        tongueCooldown = 12;
        lungeCooldown = 12;
    }

    public void applyConfiguredStats() {
        applyConfiguredStats(MimicConfig.get());
    }

    void applyConfiguredStats(MimicConfig config) {
        experiencePoints = config.mimicExperienceReward;
        var maxHealthAttr = getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH);
        if (maxHealthAttr != null) {
            maxHealthAttr.setBaseValue(config.mimicMaxHealth);
        }
        setHealth((float) config.mimicMaxHealth);
    }

    @Override
    protected EntityNavigation createNavigation(World world) {
        return new MimicNavigation(this, world);
    }

    public static DefaultAttributeContainer.Builder createMimicAttributes() {
        MimicConfig config = MimicConfig.get();
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, config.mimicMaxHealth)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.54)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, config.biteFlatDamage)
                .add(EntityAttributes.GENERIC_ATTACK_KNOCKBACK, 0.25)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 32)
                .add(EntityAttributes.GENERIC_STEP_HEIGHT, 1.0);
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

    private void beginBite(LivingEntity target) {
        if (biteTicks > 0 || getWorld().isClient) {
            return;
        }
        biteTicks = BITE_DURATION;
        biteTarget = target;
        getWorld().sendEntityStatus(this, BITE_STATUS);
        playSound(SoundEvents.BLOCK_CHEST_CLOSE, 0.8f, 0.6f);
    }

    private void performTongueGrapple(LivingEntity target) {
        if (getWorld().isClient || tongueTicks > 0 || tongueCooldown > 0) {
            return;
        }
        tongueTicks = TONGUE_DURATION;
        tongueCooldown = TONGUE_COOLDOWN_TICKS;
        getWorld().sendEntityStatus(this, TONGUE_STATUS);
        playSound(SoundEvents.ENTITY_FISHING_BOBBER_THROW, 0.9f, 0.7f);
        playSound(SoundEvents.ENTITY_SLIME_ATTACK, 0.7f, 0.8f);

        Vec3d toMimic = getPos().subtract(target.getPos());
        double horizontalLen = Math.hypot(toMimic.x, toMimic.z);
        if (horizontalLen > 0.05) {
            double nx = toMimic.x / horizontalLen;
            double nz = toMimic.z / horizontalLen;
            target.addVelocity(nx * 0.72, 0.24, nz * 0.72);
            target.velocityModified = true;
        }

        if (!(target instanceof PlayerEntity player && (player.isCreative() || player.isSpectator()))) {
            float tongueDmg = MimicConfig.get().tongueDamage;
            if (tongueDmg > 0.0f) {
                target.damage(getWorld().getDamageSources().mobAttack(this), tongueDmg);
            }
            if (target.isAlive()) {
                target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, TONGUE_SLOWNESS_TICKS, 1), this);
            }
        }

        if (getWorld() instanceof ServerWorld serverWorld) {
            Vec3d start = getPos().add(0, 0.65, 0);
            Vec3d end = target.getPos().add(0, target.getHeight() * 0.5, 0);
            for (int i = 1; i <= 8; i++) {
                Vec3d p = start.lerp(end, i / 8.0);
                serverWorld.spawnParticles(ParticleTypes.WITCH, p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0.0);
            }
        }
    }

    private void beginLunge(LivingEntity target) {
        if (getWorld().isClient || lungeTicks > 0 || lungeCooldown > 0) {
            return;
        }
        lungeTicks = LUNGE_TOTAL_DURATION;
        lungeCooldown = LUNGE_COOLDOWN_TICKS;
        lungeTarget = target;
        getWorld().sendEntityStatus(this, LUNGE_STATUS);
        playSound(SoundEvents.ENTITY_WOLF_GROWL, 0.9f, 0.55f);
        if (getWorld() instanceof ServerWorld serverWorld) {
            serverWorld.spawnParticles(ParticleTypes.CLOUD, getX(), getY() + 0.2, getZ(), 6, 0.25, 0.05, 0.25, 0.03);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient) {
            if (biteTicks > 0) {
                --biteTicks;
            }
            if (tongueTicks > 0) {
                --tongueTicks;
            }
            if (lungeTicks > 0) {
                --lungeTicks;
            }
            return;
        }
        if (biteTicks > 0) {
            --biteTicks;
            // The jaw reaches its closed position halfway through the animation.
            if (biteTicks == BITE_DURATION / 2 && isAlive()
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
        if (tongueTicks > 0) {
            --tongueTicks;
        }
        if (lungeTicks > 0) {
            --lungeTicks;
            if (isAlive()) {
                if (lungeTicks == LUNGE_DASH_TICKS) {
                    LivingEntity aim = lungeTarget != null && lungeTarget.isAlive() ? lungeTarget : getTarget();
                    if (aim != null) {
                        Vec3d delta = aim.getPos().subtract(getPos());
                        double hLen = Math.hypot(delta.x, delta.z);
                        if (hLen > 0.05) {
                            setOnGround(false);
                            setVelocity(delta.x / hLen * 0.95, 0.42, delta.z / hLen * 0.95);
                            velocityDirty = true;
                        }
                    }
                    playSound(SoundEvents.BLOCK_CHEST_OPEN, 0.9f, 0.8f);
                } else if (lungeTicks > 0 && lungeTicks < LUNGE_DASH_TICKS) {
                    LivingEntity aim = lungeTarget != null && lungeTarget.isAlive() ? lungeTarget : getTarget();
                    if (aim != null && isInAttackRange(aim) && canSee(aim)) {
                        lungeTicks = 0;
                        lungeTarget = null;
                        beginBite(aim);
                    }
                }
            }
            if (lungeTicks == 0) {
                lungeTarget = null;
            }
        }
        if (tongueCooldown > 0) {
            --tongueCooldown;
        }
        if (lungeCooldown > 0) {
            --lungeCooldown;
        }
        if (hopCooldown > 0) {
            --hopCooldown;
        }

        if (!returningHome && lockedTargetUuid != null) {
            if (lockedTarget == null || lockedTarget.isRemoved() || lockedTarget.getWorld() != getWorld()) {
                lockedTarget = getWorld().getPlayerByUuid(lockedTargetUuid);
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
                if (getPos().squaredDistanceTo(Vec3d.ofBottomCenter(homePos)) <= 0.75 * 0.75) {
                    restoreChest();
                    return;
                }
                if (returnTicks >= RETURN_TIMEOUT_TICKS) {
                    boolean farFromHome = getPos().squaredDistanceTo(Vec3d.ofBottomCenter(homePos)) > 9.0;
                    if (MimicConfig.get().ambushRepackInPlace
                            && (farFromHome || returnTicks >= RETURN_TIMEOUT_TICKS + BLOCKED_ORIGIN_GRACE_TICKS)) {
                        if (!repackInPlace()) {
                            restoreChest();
                        }
                    } else {
                        restoreChest();
                    }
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
                    && currentTarget.getWorld() == getWorld() && canSee(currentTarget)
                    && squaredDistanceTo(currentTarget) <= Math.pow(getAttributeValue(EntityAttributes.GENERIC_FOLLOW_RANGE), 2)) {
                unseenTicks = 0;
            } else if (++unseenTicks >= LOST_TARGET_TICKS) {
                beginReturnHome();
                return;
            }
        } else {
            LivingEntity currentTarget = getTarget();
            if (currentTarget != null && currentTarget.isAlive() && !currentTarget.isRemoved()
                    && currentTarget.getWorld() == getWorld() && canSee(currentTarget)) {
                unseenTicks = 0;
            } else if (MimicConfig.get().ambushRepackInPlace && ++unseenTicks >= LOST_TARGET_TICKS) {
                if (repackInPlace()) {
                    return;
                }
            }
        }

        LivingEntity target = getTarget();
        // Hop only on a straight, distant approach when not lunging or using tongue.
        if (target != null && target.isAlive() && isOnGround() && !isTouchingWater()
                && lungeTicks == 0 && tongueTicks == 0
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
        } else if (status == TONGUE_STATUS) {
            tongueTicks = TONGUE_DURATION;
        } else if (status == LUNGE_STATUS) {
            lungeTicks = LUNGE_TOTAL_DURATION;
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

    public float getTongueProgress(float tickDelta) {
        if (tongueTicks <= 0) {
            return 0;
        }
        float elapsed = MathHelper.clamp(TONGUE_DURATION - tongueTicks + tickDelta, 0, TONGUE_DURATION);
        return MathHelper.sin((float) Math.PI * elapsed / TONGUE_DURATION);
    }

    public float getLungeWindupProgress(float tickDelta) {
        if (lungeTicks <= LUNGE_DASH_TICKS) {
            return 0;
        }
        float remaining = lungeTicks - LUNGE_DASH_TICKS - tickDelta;
        return MathHelper.clamp(1.0f - remaining / LUNGE_WINDUP_TICKS, 0, 1);
    }

    public boolean isLunging() {
        return lungeTicks > 0 && lungeTicks <= LUNGE_DASH_TICKS;
    }

    public int getTongueCooldown() {
        return tongueCooldown;
    }

    public int getLungeCooldown() {
        return lungeCooldown;
    }

    @Override
    public boolean tryAttack(Entity target) {
        return tryAttack(target, MimicConfig.get());
    }

    boolean tryAttack(Entity target, MimicConfig config) {
        if (getWorld().isClient || returningHome || !(target instanceof LivingEntity victim) || !victim.isAlive()) {
            return false;
        }
        // Percentage damage bypasses armor and protection; game-mode immunity stays explicit.
        if (victim instanceof PlayerEntity player && (player.isCreative() || player.isSpectator())) {
            return false;
        }
        DamageSource bite = new DamageSource(
                getWorld().getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(BITE_DAMAGE), this);
        float damageAmount = config.biteUsePercentDamage
                ? victim.getMaxHealth() * config.biteHealthFraction
                : config.biteFlatDamage;
        boolean hit = victim.damage(bite, damageAmount);
        if (hit && victim.isAlive() && config.bitePoisonDurationTicks > 0) {
            victim.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.POISON, config.bitePoisonDurationTicks, config.bitePoisonAmplifier), this);
        }
        if (hit && victim instanceof PlayerEntity && !victim.isAlive()) {
            beginReturnHome();
        }
        return hit;
    }

    @Override
    protected void dropLoot(DamageSource source, boolean causedByPlayer) {
        super.dropLoot(source, causedByPlayer);
        dropRareLoot(source, MimicConfig.get());
    }

    void dropRareLoot(DamageSource source, MimicConfig config) {
        if (getWorld().isClient) {
            return;
        }
        if (config.rareDropChance <= 0.0f || config.rareDropRolls <= 0) {
            return;
        }
        int looting = 0;
        if (source != null && source.getAttacker() instanceof LivingEntity attacker) {
            var lootingEntry = getWorld().getRegistryManager()
                    .getOptionalWrapper(RegistryKeys.ENCHANTMENT)
                    .flatMap(reg -> reg.getOptional(Enchantments.LOOTING));
            if (lootingEntry.isPresent()) {
                looting = EnchantmentHelper.getLevel(lootingEntry.get(), attacker.getMainHandStack());
            }
        }
        int totalRolls = config.rareDropRolls + looting;
        for (int i = 0; i < totalRolls; i++) {
            if (random.nextFloat() < config.rareDropChance) {
                ItemStack stack = rollRareTreasure();
                if (!stack.isEmpty()) {
                    dropStack(stack);
                }
            }
        }
    }

    private ItemStack rollRareTreasure() {
        // Weighted pool of rare dungeon treasures (total weight = 107).
        int roll = random.nextInt(107);
        if (roll < 24) {
            return new ItemStack(Items.DIAMOND, 1 + random.nextInt(3));
        } else if (roll < 50) {
            return new ItemStack(Items.EMERALD, 2 + random.nextInt(4));
        } else if (roll < 68) {
            return new ItemStack(Items.GOLDEN_APPLE, 1 + (random.nextInt(4) == 0 ? 1 : 0));
        } else if (roll < 84) {
            ItemStack book = new ItemStack(Items.BOOK);
            return EnchantmentHelper.enchant(random, book, 20 + random.nextInt(11),
                    getWorld().getRegistryManager(), Optional.empty());
        } else if (roll < 94) {
            return new ItemStack(Items.GOLD_INGOT, 3 + random.nextInt(4));
        } else if (roll < 100) {
            return new ItemStack(Items.NETHERITE_SCRAP, 1);
        } else if (roll < 104) {
            return new ItemStack(Items.ECHO_SHARD, 1 + random.nextInt(2));
        } else if (roll < 106) {
            return new ItemStack(Items.TOTEM_OF_UNDYING, 1);
        } else {
            return new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 1);
        }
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
        return target != null && target.isAlive() && !target.isRemoved() && target.getWorld() == getWorld()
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
        if (!isOnGround() && !getWorld().isSpaceEmpty(this, getBoundingBox().offset(0, -0.05, 0))) {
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
        tongueTicks = 0;
        lungeTicks = 0;
        lungeTarget = null;
        pursuedTarget = null;
        lockedTargetUuid = null;
        lockedTarget = null;
        setTarget(null);
        getNavigation().stop();
    }

    private void restoreChest() {
        var existing = getWorld().getBlockState(homePos);
        if (existing.isOf(MonsterChestMod.MONSTER_CHEST)) {
            discard();
        } else if (existing.isAir()) {
            // Return by path first; this also recovers safely if terrain blocks the path.
            if (getWorld().setBlockState(homePos, MonsterChestMod.MONSTER_CHEST.getDefaultState()
                    .with(MonsterChestBlock.FACING, homeFacing), Block.NOTIFY_ALL)) {
                getWorld().playSound(null, homePos, SoundEvents.BLOCK_CHEST_CLOSE,
                        SoundCategory.HOSTILE, 0.8f, 0.8f);
                discard();
            }
        }
        // An occupied home is left intact; restoration is retried when it becomes free.
    }

    /** Disguises the mimic as a dormant Monster Chest at its current position to ambush the next passerby. */
    private boolean repackInPlace() {
        if (getWorld().isClient || !isAlive()) {
            return false;
        }
        BlockPos pos = getBlockPos();
        if (!getWorld().getBlockState(pos).isReplaceable() || getWorld().getBlockState(pos.down()).isAir()) {
            return false;
        }
        Direction facing = getHorizontalFacing();
        if (!facing.getAxis().isHorizontal()) {
            facing = Direction.NORTH;
        }
        if (getWorld().setBlockState(pos, MonsterChestMod.MONSTER_CHEST.getDefaultState()
                .with(MonsterChestBlock.FACING, facing), Block.NOTIFY_ALL)) {
            getWorld().playSound(null, pos, SoundEvents.BLOCK_CHEST_CLOSE, SoundCategory.HOSTILE, 0.85f, 0.7f);
            if (getWorld() instanceof ServerWorld serverWorld) {
                serverWorld.spawnParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        8, 0.25, 0.25, 0.25, 0.02);
            }
            discard();
            return true;
        }
        return false;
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
            returnTicks = MathHelper.clamp(nbt.getInt("MimicReturnTicks"), 0, RETURN_TIMEOUT_TICKS + BLOCKED_ORIGIN_GRACE_TICKS);
        }
        if (!returningHome && nbt.containsUuid("MimicTarget")) {
            lockedTargetUuid = nbt.getUuid("MimicTarget");
            lockedTarget = getWorld().getPlayerByUuid(lockedTargetUuid);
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

            if (lungeTicks > LUNGE_DASH_TICKS) {
                getNavigation().stop();
                setVelocity(getVelocity().multiply(0.35, 1, 0.35));
                return;
            }
            if (lungeTicks > 0) {
                return;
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

            double distSq = squaredDistanceTo(target);
            boolean aligned = Math.abs(MathHelper.wrapDegrees(yawTo(target) - getYaw())) < 30;
            MimicConfig config = MimicConfig.get();

            if (config.enableTongueGrapple && tongueCooldown == 0 && biteTicks == 0
                    && distSq >= TONGUE_MIN_DIST_SQ && distSq <= TONGUE_MAX_DIST_SQ
                    && canSee(target) && aligned) {
                performTongueGrapple(target);
                getNavigation().stop();
                return;
            }

            if (config.enableLungeDash && lungeCooldown == 0 && biteTicks == 0 && tongueTicks == 0
                    && isOnGround() && !isTouchingWater()
                    && distSq >= LUNGE_MIN_DIST_SQ && distSq <= LUNGE_MAX_DIST_SQ
                    && canSee(target) && aligned) {
                beginLunge(target);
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
