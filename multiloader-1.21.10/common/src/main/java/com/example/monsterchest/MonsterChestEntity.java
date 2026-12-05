package com.example.monsterchest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;

/** A persistent, ground-navigating mimic with bite, tongue grapple, lunge dash, and ambush repacking. */
public class MonsterChestEntity extends Monster {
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

    private static final ResourceKey<DamageType> BITE_DAMAGE = ResourceKey.create(
            Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "mimic_bite"));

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
    private Player lockedTarget;

    public MonsterChestEntity(EntityType<? extends MonsterChestEntity> type, Level world) {
        super(type, world);
        applyConfiguredStats();
        tongueCooldown = 12;
        lungeCooldown = 12;
    }

    public void applyConfiguredStats() {
        MimicConfig config = MimicConfig.get();
        xpReward = config.mimicExperienceReward;
        var maxHealthAttr = getAttribute(Attributes.MAX_HEALTH);
        if (maxHealthAttr != null) {
            maxHealthAttr.setBaseValue(config.mimicMaxHealth);
        }
        setHealth((float) config.mimicMaxHealth);
    }

    @Override
    protected PathNavigation createNavigation(Level world) {
        return new MimicNavigation(this, world);
    }

    public static AttributeSupplier.Builder createMimicAttributes() {
        MimicConfig config = MimicConfig.get();
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, config.mimicMaxHealth)
                .add(Attributes.MOVEMENT_SPEED, 0.54)
                .add(Attributes.ATTACK_DAMAGE, config.biteFlatDamage)
                .add(Attributes.ATTACK_KNOCKBACK, 0.25)
                .add(Attributes.FOLLOW_RANGE, 32)
                .add(Attributes.STEP_HEIGHT, 1.0);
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

    private void beginBite(LivingEntity target) {
        if (biteTicks > 0 || level().isClientSide()) {
            return;
        }
        biteTicks = BITE_DURATION;
        biteTarget = target;
        level().broadcastEntityEvent(this, BITE_STATUS);
        playSound(SoundEvents.CHEST_CLOSE, 0.8f, 0.6f);
    }

    private void performTongueGrapple(LivingEntity target) {
        if (level().isClientSide() || tongueTicks > 0 || tongueCooldown > 0) {
            return;
        }
        tongueTicks = TONGUE_DURATION;
        tongueCooldown = TONGUE_COOLDOWN_TICKS;
        level().broadcastEntityEvent(this, TONGUE_STATUS);
        playSound(SoundEvents.FISHING_BOBBER_THROW, 0.9f, 0.7f);
        playSound(SoundEvents.SLIME_ATTACK, 0.7f, 0.8f);

        Vec3 toMimic = position().subtract(target.position());
        double horizontalLen = Math.hypot(toMimic.x, toMimic.z);
        if (horizontalLen > 0.05) {
            double nx = toMimic.x / horizontalLen;
            double nz = toMimic.z / horizontalLen;
            target.push(nx * 0.72, 0.24, nz * 0.72);
            target.hurtMarked = true;
        }

        if (!(target instanceof Player player && (player.isCreative() || player.isSpectator()))) {
            float tongueDmg = MimicConfig.get().tongueDamage;
            if (tongueDmg > 0.0f) {
                if (level() instanceof ServerLevel sl) target.hurtServer(sl, damageSources().mobAttack(this), tongueDmg);
            }
            if (target.isAlive()) {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, TONGUE_SLOWNESS_TICKS, 1), this);
            }
        }

        if (level() instanceof ServerLevel serverLevel) {
            Vec3 start = position().add(0, 0.65, 0);
            Vec3 end = target.position().add(0, target.getBbHeight() * 0.5, 0);
            for (int i = 1; i <= 8; i++) {
                Vec3 p = start.lerp(end, i / 8.0);
                serverLevel.sendParticles(ParticleTypes.WITCH, p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0.0);
            }
        }
    }

    private void beginLunge(LivingEntity target) {
        if (level().isClientSide() || lungeTicks > 0 || lungeCooldown > 0) {
            return;
        }
        lungeTicks = LUNGE_TOTAL_DURATION;
        lungeCooldown = LUNGE_COOLDOWN_TICKS;
        lungeTarget = target;
        level().broadcastEntityEvent(this, LUNGE_STATUS);
        playSound(SoundEvents.CHEST_OPEN, 0.9f, 0.45f);
        if (level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.2, getZ(), 6, 0.25, 0.05, 0.25, 0.03);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            if (biteTicks > 0) --biteTicks;
            if (tongueTicks > 0) --tongueTicks;
            if (lungeTicks > 0) --lungeTicks;
            return;
        }
        if (biteTicks > 0) {
            --biteTicks;
            if (biteTicks == BITE_DURATION / 2 && isAlive()
                    && biteTarget != null && biteTarget.isAlive()
                    && isWithinMeleeAttackRange(biteTarget) && hasLineOfSight(biteTarget)) {
                if (level() instanceof ServerLevel sl) doHurtTarget(sl, biteTarget);
                playSound(SoundEvents.EVOKER_FANGS_ATTACK, 0.65f, 1.15f);
            }
            if (biteTicks == 0) {
                biteTarget = null;
            }
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel ignoredLevel) {
        super.customServerAiStep(ignoredLevel);
        if (tongueTicks > 0) --tongueTicks;
        if (lungeTicks > 0) {
            --lungeTicks;
            if (isAlive()) {
                if (lungeTicks == LUNGE_DASH_TICKS) {
                    LivingEntity aim = lungeTarget != null && lungeTarget.isAlive() ? lungeTarget : getTarget();
                    if (aim != null) {
                        Vec3 delta = aim.position().subtract(position());
                        double hLen = Math.hypot(delta.x, delta.z);
                        if (hLen > 0.05) {
                            setOnGround(false);
                            setDeltaMovement(delta.x / hLen * 0.95, 0.42, delta.z / hLen * 0.95);
                            hasImpulse = true;
                        }
                    }
                    playSound(SoundEvents.CHEST_OPEN, 0.9f, 0.8f);
                } else if (lungeTicks > 0 && lungeTicks < LUNGE_DASH_TICKS) {
                    LivingEntity aim = lungeTarget != null && lungeTarget.isAlive() ? lungeTarget : getTarget();
                    if (aim != null && isWithinMeleeAttackRange(aim) && hasLineOfSight(aim)) {
                        lungeTicks = 0;
                        lungeTarget = null;
                        beginBite(aim);
                    }
                }
            }
            if (lungeTicks == 0) lungeTarget = null;
        }
        if (tongueCooldown > 0) --tongueCooldown;
        if (lungeCooldown > 0) --lungeCooldown;
        if (hopCooldown > 0) --hopCooldown;

        if (!returningHome && lockedTargetUuid != null) {
            if (lockedTarget == null || lockedTarget.isRemoved() || lockedTarget.level() != level()) {
                lockedTarget = level().getPlayerByUUID(lockedTargetUuid);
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
                if (position().distanceToSqr(Vec3.atBottomCenterOf(homePos)) <= 0.75 * 0.75) {
                    restoreChest();
                    return;
                }
                if (returnTicks >= RETURN_TIMEOUT_TICKS) {
                    boolean farFromHome = position().distanceToSqr(Vec3.atBottomCenterOf(homePos)) > 9.0;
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
            if (pursuedTarget != null && !pursuedTarget.isAlive()) {
                beginReturnHome();
                return;
            }
            LivingEntity currentTarget = getTarget();
            if (currentTarget != null) {
                pursuedTarget = currentTarget;
            }
            if (currentTarget != null && currentTarget.isAlive() && !currentTarget.isRemoved()
                    && currentTarget.level() == level() && hasLineOfSight(currentTarget)
                    && distanceToSqr(currentTarget) <= Math.pow(getAttributeValue(Attributes.FOLLOW_RANGE), 2)) {
                unseenTicks = 0;
            } else if (++unseenTicks >= LOST_TARGET_TICKS) {
                beginReturnHome();
                return;
            }
        } else {
            LivingEntity currentTarget = getTarget();
            if (currentTarget != null && currentTarget.isAlive() && !currentTarget.isRemoved()
                    && currentTarget.level() == level() && hasLineOfSight(currentTarget)) {
                unseenTicks = 0;
            } else if (MimicConfig.get().ambushRepackInPlace && ++unseenTicks >= LOST_TARGET_TICKS) {
                if (repackInPlace()) {
                    return;
                }
            }
        }

        LivingEntity target = getTarget();
        if (target != null && target.isAlive() && onGround() && !isInWater()
                && lungeTicks == 0 && tongueTicks == 0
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
        } else if (status == TONGUE_STATUS) {
            tongueTicks = TONGUE_DURATION;
        } else if (status == LUNGE_STATUS) {
            lungeTicks = LUNGE_TOTAL_DURATION;
        } else {
            super.handleEntityEvent(status);
        }
    }

    public float getBiteProgress(float tickDelta) {
        if (biteTicks <= 0) return 0;
        float elapsed = Mth.clamp(BITE_DURATION - biteTicks + tickDelta, 0, BITE_DURATION);
        return Mth.sin((float) Math.PI * elapsed / BITE_DURATION);
    }

    public float getTongueProgress(float tickDelta) {
        if (tongueTicks <= 0) return 0;
        float elapsed = Mth.clamp(TONGUE_DURATION - tongueTicks + tickDelta, 0, TONGUE_DURATION);
        return Mth.sin((float) Math.PI * elapsed / TONGUE_DURATION);
    }

    public float getLungeWindupProgress(float tickDelta) {
        if (lungeTicks <= LUNGE_DASH_TICKS) return 0;
        float remaining = lungeTicks - LUNGE_DASH_TICKS - tickDelta;
        return Mth.clamp(1.0f - remaining / LUNGE_WINDUP_TICKS, 0, 1);
    }

    public boolean isLunging() {
        return lungeTicks > 0 && lungeTicks <= LUNGE_DASH_TICKS;
    }

    @Override
    public boolean doHurtTarget(ServerLevel serverLevel, Entity target) {
        if (returningHome || !(target instanceof LivingEntity victim) || !victim.isAlive()) {
            return false;
        }
        if (victim instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return false;
        }
        MimicConfig config = MimicConfig.get();
        DamageSource bite = new DamageSource(
                serverLevel.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(BITE_DAMAGE), this);
        float damageAmount = config.biteUsePercentDamage
                ? victim.getMaxHealth() * config.biteHealthFraction
                : config.biteFlatDamage;
        boolean hit = victim.hurtServer(serverLevel, bite, damageAmount);
        if (hit && victim.isAlive() && config.bitePoisonDurationTicks > 0) {
            victim.addEffect(new MobEffectInstance(
                    MobEffects.POISON, config.bitePoisonDurationTicks, config.bitePoisonAmplifier), this);
        }
        if (hit && victim instanceof Player && !victim.isAlive()) {
            beginReturnHome();
        }
        return hit;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel serverLevel, DamageSource source, boolean causedByPlayer) {
        super.dropCustomDeathLoot(serverLevel, source, causedByPlayer);
        MimicConfig config = MimicConfig.get();
        if (config.rareDropChance <= 0.0f || config.rareDropRolls <= 0) {
            return;
        }
        int looting = 0;
        if (source != null && source.getEntity() instanceof LivingEntity attacker) {
            var entry = serverLevel.registryAccess().lookup(Registries.ENCHANTMENT).flatMap(r -> r.get(Enchantments.LOOTING));
            if (entry.isPresent()) {
                looting = EnchantmentHelper.getItemEnchantmentLevel(entry.get(), attacker.getMainHandItem());
            }
        }
        int totalRolls = config.rareDropRolls + looting;
        for (int i = 0; i < totalRolls; i++) {
            if (random.nextFloat() < config.rareDropChance) {
                ItemStack stack = rollRareTreasure();
                if (!stack.isEmpty()) {
                    spawnAtLocation(serverLevel, stack);
                }
            }
        }
    }

    private ItemStack rollRareTreasure() {
        int roll = random.nextInt(107);
        if (roll < 24) return new ItemStack(Items.DIAMOND, 1 + random.nextInt(3));
        if (roll < 50) return new ItemStack(Items.EMERALD, 2 + random.nextInt(4));
        if (roll < 68) return new ItemStack(Items.GOLDEN_APPLE, 1 + (random.nextInt(4) == 0 ? 1 : 0));
        if (roll < 84) return EnchantmentHelper.enchantItem(random, new ItemStack(Items.BOOK),
                20 + random.nextInt(11), level().registryAccess(), Optional.empty());
        if (roll < 94) return new ItemStack(Items.GOLD_INGOT, 3 + random.nextInt(4));
        if (roll < 100) return new ItemStack(Items.NETHERITE_SCRAP, 1);
        if (roll < 104) return new ItemStack(Items.ECHO_SHARD, 1 + random.nextInt(2));
        if (roll < 106) return new ItemStack(Items.TOTEM_OF_UNDYING, 1);
        return new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 1);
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
        return target != null && target.isAlive() && !target.isRemoved() && target.level() == level()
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
        if (returningHome || !isEligibleTarget(player)) return;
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
        if (!onGround() && !level().noCollision(this, getBoundingBox().move(0, -0.05, 0))) {
            setOnGround(true);
        }
        if (canPursue(target)) {
            getNavigation().moveTo(target, 1.1);
        }
    }

    @Override
    public void setTarget(LivingEntity target) {
        if (returningHome && target != null) return;
        if (lockedTargetUuid != null) {
            if (target != null && !lockedTargetUuid.equals(target.getUUID())) return;
            if (target == null && canPursue(lockedTarget)) return;
        }
        super.setTarget(target);
    }

    private void beginReturnHome() {
        if (homePos == null || returningHome) return;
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
        var existing = level().getBlockState(homePos);
        if (existing.is(MonsterChestCommon.MONSTER_CHEST.get())) {
            discard();
        } else if (existing.isAir()) {
            if (level().setBlock(homePos, MonsterChestCommon.MONSTER_CHEST.get().defaultBlockState()
                    .setValue(MonsterChestBlock.FACING, homeFacing), Block.UPDATE_ALL)) {
                level().playSound(null, homePos, SoundEvents.CHEST_CLOSE,
                        SoundSource.HOSTILE, 0.8f, 0.8f);
                discard();
            }
        }
    }

    private boolean repackInPlace() {
        if (level().isClientSide() || !isAlive()) return false;
        BlockPos pos = blockPosition();
        if (!level().getBlockState(pos).canBeReplaced() || level().getBlockState(pos.below()).isAir()) {
            return false;
        }
        Direction facing = getDirection();
        if (!facing.getAxis().isHorizontal()) facing = Direction.NORTH;
        if (level().setBlock(pos, MonsterChestCommon.MONSTER_CHEST.get().defaultBlockState()
                .setValue(MonsterChestBlock.FACING, facing), Block.UPDATE_ALL)) {
            level().playSound(null, pos, SoundEvents.CHEST_CLOSE, SoundSource.HOSTILE, 0.85f, 0.7f);
            if (level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        8, 0.25, 0.25, 0.25, 0.02);
            }
            discard();
            return true;
        }
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (homePos != null) {
            output.putLong("MimicHome", homePos.asLong());
            output.putInt("MimicHomeFacing", homeFacing.get3DDataValue());
            output.putBoolean("MimicReturning", returningHome);
            output.putInt("MimicReturnTicks", returnTicks);
        }
        if (lockedTargetUuid != null) {
            output.store("MimicTarget", UUIDUtil.CODEC, lockedTargetUuid);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        input.getLong("MimicHome").ifPresent(posLong -> {
            setHome(BlockPos.of(posLong), Direction.from3DDataValue(input.getIntOr("MimicHomeFacing", 2)));
            returningHome = input.getBooleanOr("MimicReturning", false);
            returnTicks = Mth.clamp(input.getIntOr("MimicReturnTicks", 0), 0, RETURN_TIMEOUT_TICKS + BLOCKED_ORIGIN_GRACE_TICKS);
        });
        if (!returningHome) {
            input.read("MimicTarget", UUIDUtil.CODEC).ifPresent(uuid -> {
                lockedTargetUuid = uuid;
                lockedTarget = level().getPlayerByUUID(uuid);
            });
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
            if (!canPursue(target)) return;
            getLookControl().setLookAt(target, 60, 60);
            if (attackCooldown > 0) --attackCooldown;

            if (lungeTicks > LUNGE_DASH_TICKS) {
                getNavigation().stop();
                setDeltaMovement(getDeltaMovement().multiply(0.35, 1, 0.35));
                return;
            }
            if (lungeTicks > 0) return;

            if (isWithinMeleeAttackRange(target) && hasLineOfSight(target)) {
                getNavigation().stop();
                setDeltaMovement(getDeltaMovement().multiply(0.35, 1, 0.35));
                if (attackCooldown == 0 && biteTicks == 0) {
                    beginBite(target);
                    attackCooldown = 20;
                }
                return;
            }

            double distSq = distanceToSqr(target);
            boolean aligned = Math.abs(Mth.wrapDegrees(yawTo(target) - getYRot())) < 30;
            MimicConfig config = MimicConfig.get();

            if (config.enableTongueGrapple && tongueCooldown == 0 && biteTicks == 0
                    && distSq >= TONGUE_MIN_DIST_SQ && distSq <= TONGUE_MAX_DIST_SQ
                    && hasLineOfSight(target) && aligned) {
                performTongueGrapple(target);
                getNavigation().stop();
                return;
            }

            if (config.enableLungeDash && lungeCooldown == 0 && biteTicks == 0 && tongueTicks == 0
                    && onGround() && !isInWater()
                    && distSq >= LUNGE_MIN_DIST_SQ && distSq <= LUNGE_MAX_DIST_SQ
                    && hasLineOfSight(target) && aligned) {
                beginLunge(target);
                return;
            }

            if (position().subtract(progressPos).horizontalDistanceSqr() >= 0.04) {
                progressPos = position();
                stuckTicks = 0;
            } else {
                ++stuckTicks;
            }
            if (repathTicks > 0) --repathTicks;
            if (repathTicks == 0 && (getNavigation().isDone() || lastPathTarget == null
                    || target.position().distanceToSqr(lastPathTarget) > 0.25
                    || horizontalCollision || stuckTicks >= 10 || tickCount - lastPathAge >= 20)) {
                getNavigation().moveTo(target, 1.1);
                lastPathTarget = target.position();
                lastPathAge = tickCount;
                repathTicks = 4;
            }
            if (stuckTicks >= 12 && horizontalCollision && onGround()) {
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
