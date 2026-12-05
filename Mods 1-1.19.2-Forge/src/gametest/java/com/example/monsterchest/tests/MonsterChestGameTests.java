package com.example.monsterchest.tests;

import com.example.monsterchest.MonsterChestMod;
import com.example.monsterchest.MonsterChestBlock;
import com.example.monsterchest.MonsterChestEntity;

import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;

@GameTestHolder("monster_chest_tests")
@PrefixGameTestTemplate(false)
public class MonsterChestGameTests {
    @GameTest(template = "empty")
    public void percentageBiteDoesNotScaleWithDifficulty(GameTestHelper context) {
        floor(context);
        Player player = player(context, 4.1, 3.5);
        MonsterChestEntity mimic = context.spawn(MonsterChestMod.MIMIC.get(), 3, 1, 3);
        var server = context.getLevel().getServer();
        var previous = context.getLevel().getDifficulty();
        try {
            for (var difficulty : new net.minecraft.world.Difficulty[]{
                    net.minecraft.world.Difficulty.EASY, net.minecraft.world.Difficulty.NORMAL,
                    net.minecraft.world.Difficulty.HARD}) {
                server.setDifficulty(difficulty, true);
                player.setHealth(20);
                assertTrue(context, mimic.doHurtTarget(player), "Bite must succeed on " + difficulty);
                assertTrue(context, player.getHealth() == 12, "40% damage must remain fixed on " + difficulty);
            }
        } finally {
            server.setDifficulty(previous, true);
        }
        context.succeed();
    }

    @GameTest(template = "empty")
    public void percentageBiteBypassesHurtCooldownAndScalesWithMaxHealth(GameTestHelper context) {
        floor(context);
        Player player = player(context, 4.1, 3.5);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
        player.setHealth(40);
        player.invulnerableTime = 20;
        MonsterChestEntity mimic = context.spawn(MonsterChestMod.MIMIC.get(), 3, 1, 3);
        assertTrue(context, mimic.doHurtTarget(player), "Bite must bypass an existing hurt cooldown");
        assertTrue(context, Math.abs(player.getHealth() - 24) < 0.001, "Bite must scale with maximum health");
        expectPoison(context, player);
        context.succeed();
    }

    @GameTest(template = "empty")
    public void percentageBitePreservesAbsorptionAndTotem(GameTestHelper context) {
        floor(context);
        Player player = player(context, 4.1, 3.5);
        MonsterChestEntity mimic = context.spawn(MonsterChestMod.MIMIC.get(), 3, 1, 3);
        player.setAbsorptionAmount(4);
        assertTrue(context, mimic.doHurtTarget(player), "Absorption must not prevent a successful bite");
        assertTrue(context, player.getHealth() == 16 && player.getAbsorptionAmount() == 0,
                "Absorption must absorb damage before normal health");
        player.setHealth(1);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        assertTrue(context, mimic.doHurtTarget(player), "Lethal bite must still count as a hit");
        assertTrue(context, player.isAlive() && player.getItemInHand(InteractionHand.OFF_HAND).isEmpty(),
                "A totem must save the player and be consumed");
        context.succeed();
    }

    private static void assertTrue(GameTestHelper context, boolean condition, String message) {
        if (!condition) context.fail(message);
    }

    private static void assertFalse(GameTestHelper context, boolean condition, String message) {
        assertTrue(context, !condition, message);
    }

    private static void assertEquals(GameTestHelper context, Object actual, Object expected, String message) {
        assertTrue(context, java.util.Objects.equals(actual, expected), message);
    }

    private static Player createMockPlayer(GameTestHelper context, GameType mode) {
        Player player = new Player(context.getLevel(), BlockPos.ZERO, 0,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "test-mock-player"), null) {
            @Override public boolean isSpectator() { return mode == GameType.SPECTATOR; }
            @Override public boolean isCreative() { return mode == GameType.CREATIVE; }
        };
        mode.updatePlayerAbilities(player.getAbilities());
        return player;
    }

    private static void useBlock(GameTestHelper context, BlockPos pos, Player player) {
        BlockPos absolute = context.absolutePos(pos);
        context.getLevel().getBlockState(absolute).use(context.getLevel(), player, InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(absolute), Direction.NORTH, absolute, false));
    }

    private static java.util.List<MonsterChestEntity> getEntities(GameTestHelper context, EntityType<MonsterChestEntity> type) {
        BlockPos.MutableBlockPos minimum = new BlockPos.MutableBlockPos(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);
        BlockPos.MutableBlockPos maximum = new BlockPos.MutableBlockPos(Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE);
        context.forEveryBlockInStructure(pos -> {
            minimum.set(Math.min(minimum.getX(), pos.getX()), Math.min(minimum.getY(), pos.getY()), Math.min(minimum.getZ(), pos.getZ()));
            maximum.set(Math.max(maximum.getX(), pos.getX()), Math.max(maximum.getY(), pos.getY()), Math.max(maximum.getZ(), pos.getZ()));
        });
        var bounds = new net.minecraft.world.phys.AABB(context.absolutePos(minimum), context.absolutePos(maximum).offset(1, 1, 1));
        return context.getLevel().getEntities(type, bounds, entity -> true);
    }

    private static void expectEntities(GameTestHelper context, EntityType<MonsterChestEntity> type, int count) {
        assertTrue(context, getEntities(context, type).size() == count, "Unexpected mimic count");
    }

    private static void floor(GameTestHelper context) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                // In 1.19.2 the test's control structure block occupies the origin.
                if (x == 0 && z == 0) continue;
                context.setBlock(x, 0, z, Blocks.STONE);
            }
        }
    }

    private static void pursuitFloor(GameTestHelper context) {
        for (int x = 0; x < 32; x++) {
            for (int z = 0; z < 32; z++) {
                context.setBlock(x, 1, z, Blocks.STONE);
            }
        }
    }

    private static Player pursuitPlayer(GameTestHelper context, double x, double z) {
        Player player = createMockPlayer(context, GameType.SURVIVAL);
        Vec3 pos = context.absoluteVec(new Vec3(x, 2, z));
        player.moveTo(pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    private static MonsterChestEntity activatePursuer(GameTestHelper context, Player player, BlockPos pos) {
        context.setBlock(pos, MonsterChestMod.MONSTER_CHEST.get());
        useBlock(context, pos, player);
        return getEntities(context, MonsterChestMod.MIMIC.get()).get(0);
    }

    @GameTest(template = "activation_area", timeoutTicks = 30)
    public void activationLocksPlayerAndStartsPursuitImmediately(GameTestHelper context) {
        pursuitFloor(context);
        Player activator = pursuitPlayer(context, 20.5, 10.5);
        Player distractor = pursuitPlayer(context, 6.5, 10.5);
        MonsterChestEntity mimic = activatePursuer(context, activator, new BlockPos(4, 2, 10));
        assertTrue(context, mimic.getTarget() == activator, "Activator must be locked on the activation tick");
        assertFalse(context, mimic.getNavigation().isDone(), "A pursuit path must exist before the next AI tick");
        double startDistance = mimic.distanceToSqr(activator);
        mimic.setTarget(distractor);
        mimic.setTarget(null);
        context.runAtTickTime(4, () -> {
            assertTrue(context, mimic.getTarget() == activator, "Closer players and retaliation must not steal the lock");
            assertTrue(context, mimic.distanceToSqr(activator) < startDistance - 0.1,
                    "Mimic must start closing the distance within four ticks");
            CompoundTag saved = new CompoundTag();
            mimic.save(saved);
            assertTrue(context, saved.hasUUID("MimicTarget") && saved.getUUID("MimicTarget").equals(activator.getUUID()),
                    "Target identity must be saved with the mimic");
        });
        context.runAtTickTime(5, () -> mimic.hurt(DamageSource.playerAttack(distractor), 1));
        context.runAtTickTime(10, () -> {
            assertTrue(context, mimic.getTarget() == activator, "Retaliation must not override the activation target");
            context.succeed();
        });
    }

    @GameTest(template = "activation_area", timeoutTicks = 180)
    public void pursuitRepathsWhenLockedPlayerChangesDirection(GameTestHelper context) {
        pursuitFloor(context);
        Player player = pursuitPlayer(context, 20.5, 10.5);
        MonsterChestEntity mimic = activatePursuer(context, player, new BlockPos(4, 2, 10));
        context.runAtTickTime(6, () -> {
            Vec3 next = context.absoluteVec(new Vec3(20.5, 2, 18.5));
            player.moveTo(next.x, next.y, next.z, 0, 0);
        });
        context.runAtTickTime(12, () -> {
            BlockPos destination = mimic.getNavigation().getTargetPos();
            assertTrue(context, destination != null && destination.distSqr(player.blockPosition()) <= 4,
                    "Navigation must update within six ticks; destination=" + destination
                            + ", player=" + player.blockPosition() + ", mimic=" + mimic.blockPosition());
        });
        context.failIfEver(() -> {
            if (context.getTick() > 12 && mimic.distanceToSqr(player) < 4) {
                assertTrue(context, mimic.getTarget() == player, "Pursuit must retain the activator while turning");
                context.succeed();
            }
        });
    }

    @GameTest(template = "activation_area", timeoutTicks = 160)
    public void pursuitPassesThroughOneBlockCorridorWithoutCircling(GameTestHelper context) {
        pursuitFloor(context);
        for (int x = 2; x <= 24; x++) {
            for (int y = 2; y <= 5; y++) {
                context.setBlock(x, y, 9, Blocks.STONE);
                context.setBlock(x, y, 11, Blocks.STONE);
            }
        }
        Player player = pursuitPlayer(context, 20.5, 10.5);
        MonsterChestEntity mimic = activatePursuer(context, player, new BlockPos(4, 2, 10));
        assertFalse(context, mimic.getNavigation().isDone(), "A one-block passage must have a valid path");
        double[] previousX = {mimic.getX()};
        int[] reverseTicks = {0};
        context.failIfEver(() -> {
            if (mimic.getX() < previousX[0] - 0.05) {
                ++reverseTicks[0];
            }
            previousX[0] = mimic.getX();
            if (mimic.distanceToSqr(player) < 4) {
                assertTrue(context, reverseTicks[0] <= 1, "An open, straight corridor must not cause backtracking loops");
                context.succeed();
            }
        });
    }

    private static Player player(GameTestHelper context, double x, double z) {
        Player player = createMockPlayer(context, GameType.SURVIVAL);
        Vec3 pos = context.absoluteVec(new Vec3(x, 1, z));
        player.moveTo(pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    @GameTest(template = "empty")
    public void chestOnlyAwakensWhenUsed(GameTestHelper context) {
        floor(context);
        BlockPos pos = new BlockPos(2, 1, 2);
        context.setBlock(pos, MonsterChestMod.MONSTER_CHEST.get());
        context.assertBlockPresent(MonsterChestMod.MONSTER_CHEST.get(), pos);
        context.assertEntityNotPresent(MonsterChestMod.MIMIC.get());
        Player player = player(context, 4.5, 2.5);
        useBlock(context, pos, player);
        context.assertBlockPresent(Blocks.AIR, pos);
        expectEntities(context, MonsterChestMod.MIMIC.get(), 1);
        context.assertEntityNotPresent(EntityType.ZOMBIE);
        MonsterChestEntity mimic = getEntities(context, MonsterChestMod.MIMIC.get()).get(0);
        assertTrue(context, mimic.getTarget() == player, "Mimic must target the player who opened it");
        assertTrue(context, mimic.isPersistenceRequired(), "Activated mimic must survive normal despawn checks");
        assertTrue(context, mimic.getHealth() == 24, "Mimic attributes must be registered");
        assertEquals(context, mimic.getHomePos(), context.absolutePos(pos), "Mimic must remember its origin");
        useBlock(context, pos, player);
        expectEntities(context, MonsterChestMod.MIMIC.get(), 1);
        context.succeed();
    }

    @GameTest(template = "activation_area")
    public void awakeningActivatesOnlyMimicChestsWithinTenBlocks(GameTestHelper context) {
        for (int x = 0; x < 32; x++) {
            for (int z = 0; z < 32; z++) {
                context.setBlock(x, 1, z, Blocks.STONE);
            }
        }
        BlockPos center = new BlockPos(12, 2, 12);
        BlockPos[] inside = {center, center.offset(10, 0, 0), center.offset(-10, 0, 0),
                center.offset(0, 0, 10), center.offset(0, 0, -10), center.offset(6, 0, 8),
                center.offset(0, 10, 0), center.offset(3, 4, 0)};
        BlockPos[] outside = {center.offset(11, 0, 0), center.offset(8, 0, 8),
                center.offset(0, 11, 0), center.offset(19, 0, 0)};
        for (int i = 0; i < inside.length; i++) {
            context.setBlock(inside[i], MonsterChestMod.MONSTER_CHEST.get().defaultBlockState()
                    .setValue(MonsterChestBlock.FACING, Direction.from2DDataValue(i % 4)));
        }
        for (BlockPos pos : outside) {
            context.setBlock(pos, MonsterChestMod.MONSTER_CHEST.get());
        }
        BlockPos normalChestPos = center.offset(0, 0, 3);
        context.setBlock(normalChestPos, Blocks.CHEST);
        ChestBlockEntity normalChest = (ChestBlockEntity) context.getBlockEntity(normalChestPos);
        normalChest.setItem(0, new ItemStack(Items.DIAMOND, 7));

        Player player = createMockPlayer(context, GameType.SURVIVAL);
        Vec3 playerPos = context.absoluteVec(new Vec3(14.5, 2, 12.5));
        player.moveTo(playerPos.x, playerPos.y, playerPos.z, 0, 0);
        useBlock(context, center, player);

        for (BlockPos pos : inside) {
            context.assertBlockPresent(Blocks.AIR, pos);
        }
        for (BlockPos pos : outside) {
            context.assertBlockPresent(MonsterChestMod.MONSTER_CHEST.get(), pos);
        }
        expectEntities(context, MonsterChestMod.MIMIC.get(), inside.length);
        for (MonsterChestEntity mimic : getEntities(context, MonsterChestMod.MIMIC.get())) {
            assertTrue(context, mimic.getTarget() == player, "All awakened mimics must target the activator");
            assertTrue(context, mimic.isPersistenceRequired(), "Every awakened mimic must remain persistent");
            assertTrue(context, mimic.getHomePos() != null, "Every awakened mimic must have its own home");
        }
        context.assertBlockPresent(Blocks.CHEST, normalChestPos);
        assertTrue(context, normalChest.getItem(0).is(Items.DIAMOND)
                        && normalChest.getItem(0).getCount() == 7,
                "Normal chest inventory must be preserved");
        useBlock(context, center, player);
        expectEntities(context, MonsterChestMod.MIMIC.get(), inside.length);
        context.succeed();
    }

    @GameTest(template = "empty")
    public void awakenedMimicSurvivesSaveAndLoad(GameTestHelper context) {
        floor(context);
        MonsterChestEntity mimic = context.spawn(MonsterChestMod.MIMIC.get(), 3, 1, 3);
        mimic.setPersistenceRequired();
        mimic.setHealth(13);
        BlockPos home = context.absolutePos(new BlockPos(2, 1, 2));
        mimic.setHome(home, Direction.WEST);
        CompoundTag saved = new CompoundTag();
        mimic.save(saved);
        var restored = EntityType.loadEntityRecursive(saved, context.getLevel(), entity -> entity);
        assertTrue(context, restored instanceof MonsterChestEntity, "Save must preserve the custom mimic type");
        MonsterChestEntity loaded = (MonsterChestEntity) restored;
        assertTrue(context, loaded.getHealth() == 13 && loaded.isPersistenceRequired(),
                "Health and persistence must survive world reloads");
        assertEquals(context, loaded.getHomePos(), home, "Home must survive a world reload");
        assertEquals(context, loaded.getHomeFacing(), Direction.WEST, "Chest orientation must survive a world reload");
        context.succeed();
    }

    private static MonsterChestEntity awakenAwayFromHome(GameTestHelper context, Player player) {
        for (int x = 0; x < 32; x++) {
            for (int z = 0; z < 32; z++) {
                context.setBlock(x, 1, z, Blocks.STONE);
            }
        }
        BlockPos home = new BlockPos(4, 2, 4);
        context.setBlock(home, MonsterChestMod.MONSTER_CHEST.get().defaultBlockState()
                .setValue(MonsterChestBlock.FACING, Direction.WEST));
        useBlock(context, home, player);
        MonsterChestEntity mimic = getEntities(context, MonsterChestMod.MIMIC.get()).get(0);
        Vec3 away = context.absoluteVec(new Vec3(12.5, 2, 4.5));
        mimic.moveTo(away.x, away.y, away.z, 0, 0);
        return mimic;
    }

    @GameTest(template = "activation_area", timeoutTicks = 380)
    public void losingTargetReturnsToOriginAndChestCanAwakenAgain(GameTestHelper context) {
        Player player = createMockPlayer(context, GameType.SURVIVAL);
        MonsterChestEntity mimic = awakenAwayFromHome(context, player);
        // Keep the waiting phase stationary so random wandering cannot reach the platform edge.
        mimic.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        mimic.setTarget(null);
        boolean[] sawReturn = {false};
        boolean[] checkedSave = {false};
        Vec3[] returnStart = {null};
        BlockPos home = new BlockPos(4, 2, 4);
        context.failIfEver(() -> {
            if (mimic.isReturningHome()) {
                sawReturn[0] = true;
                if (returnStart[0] == null) {
                    returnStart[0] = mimic.position().subtract(context.absoluteVec(Vec3.ZERO));
                    mimic.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.54);
                }
                if (!checkedSave[0]) {
                    CompoundTag saved = new CompoundTag();
                    mimic.save(saved);
                    var loaded = EntityType.loadEntityRecursive(saved, context.getLevel(), entity -> entity);
                    assertTrue(context, loaded instanceof MonsterChestEntity restored && restored.isReturningHome()
                                    && restored.getHomePos().equals(context.absolutePos(home)),
                            "A world reload must preserve the return journey and origin");
                    checkedSave[0] = true;
                }
            }
            if (context.getBlockState(home).is(MonsterChestMod.MONSTER_CHEST.get())) {
                assertTrue(context, sawReturn[0] && mimic.isRemoved(), "Old entity must be replaced by a dormant chest");
                assertTrue(context, mimic.position().distanceToSqr(Vec3.atBottomCenterOf(context.absolutePos(home)))
                                <= 0.75 * 0.75,
                        "Mimic must walk back on an open path; return start=" + returnStart[0]
                                + ", end=" + mimic.position().subtract(context.absoluteVec(Vec3.ZERO)) + ", tick=" + context.getTick());
                context.assertBlockProperty(home, MonsterChestBlock.FACING, Direction.WEST);
                useBlock(context, home, player);
                expectEntities(context, MonsterChestMod.MIMIC.get(), 1);
                MonsterChestEntity next = getEntities(context, MonsterChestMod.MIMIC.get()).get(0);
                assertTrue(context, next != mimic && next.getTarget() == player,
                        "Restored chest must reactivate normally");
                assertEquals(context, next.getHomePos(), context.absolutePos(home), "Reactivated chest must keep its origin");
                context.succeed();
            }
        });
    }

    @GameTest(template = "activation_area", timeoutTicks = 280)
    public void killingPlayerReturnsHomeInsteadOfAttackingAnotherPlayer(GameTestHelper context) {
        Player victim = createMockPlayer(context, GameType.SURVIVAL);
        MonsterChestEntity mimic = awakenAwayFromHome(context, victim);
        Vec3 victimPos = context.absoluteVec(new Vec3(13.5, 2, 4.5));
        victim.moveTo(victimPos.x, victimPos.y, victimPos.z, 0, 0);
        victim.setHealth(4);
        boolean[] killed = {false};
        Player other = createMockPlayer(context, GameType.SURVIVAL);
        context.failIfEver(() -> {
            if (!victim.isAlive()) {
                killed[0] = true;
                mimic.setTarget(other);
                assertTrue(context, mimic.getTarget() == null, "Returning mimic must not acquire a new target");
            }
            if (context.getBlockState(new BlockPos(4, 2, 4)).is(MonsterChestMod.MONSTER_CHEST.get())) {
                assertTrue(context, killed[0] && mimic.isRemoved(), "Killing a player must restore the original chest");
                context.assertBlockProperty(new BlockPos(4, 2, 4), MonsterChestBlock.FACING, Direction.WEST);
                context.succeed();
            }
        });
    }

    @GameTest(template = "activation_area", timeoutTicks = 400)
    public void returningChestDoesNotOverwriteAnOccupiedOrigin(GameTestHelper context) {
        Player player = createMockPlayer(context, GameType.SURVIVAL);
        MonsterChestEntity mimic = awakenAwayFromHome(context, player);
        mimic.setTarget(null);
        BlockPos home = new BlockPos(4, 2, 4);
        context.setBlock(home, Blocks.STONE);
        long[] reachedHomeAt = {-1};
        context.failIfEver(() -> {
            if (mimic.isReturningHome() && mimic.distanceToSqr(Vec3.atBottomCenterOf(context.absolutePos(home))) < 4
                    && reachedHomeAt[0] < 0) {
                reachedHomeAt[0] = context.getTick();
            }
            if (reachedHomeAt[0] >= 0 && context.getTick() == reachedHomeAt[0] + 10) {
                context.assertBlockPresent(Blocks.STONE, home);
                assertTrue(context, mimic.isAlive(), "Occupied origin must not delete or duplicate the mimic");
                context.destroyBlock(home);
            }
            if (context.getBlockState(home).is(MonsterChestMod.MONSTER_CHEST.get())) {
                assertTrue(context, mimic.isRemoved(), "Mimic must repack after its origin is freed");
                context.succeed();
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public void biteDamagesPlayerWhenJawCloses(GameTestHelper context) {
        floor(context);
        Player player = player(context, 4.1, 3.5);
        MonsterChestEntity mimic = context.spawn(MonsterChestMod.MIMIC.get(), 3.0f, 1, 3.5f);
        mimic.setTarget(player);
        boolean[] sawWindup = {false};
        context.failIfEver(() -> {
            float bite = mimic.getBiteProgress(0);
            if (bite > 0 && player.getHealth() == 20) {
                sawWindup[0] = true;
            }
            if (player.getHealth() < 20) {
                assertTrue(context, sawWindup[0], "Damage must follow the visible bite windup");
                assertTrue(context, bite > 0.8, "Damage must occur near the closed-jaw frame");
                assertTrue(context, Math.abs(player.getHealth() - 12) < 0.001,
                        "One bite must remove 40% of maximum health");
                expectPoison(context, player);
                context.succeed();
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public void biteRemovesFortyPercentThroughProtectedNetherite(GameTestHelper context) {
        floor(context);
        Player player = player(context, 4.1, 3.5);
        var protection = Enchantments.ALL_DAMAGE_PROTECTION;
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        var items = new net.minecraft.world.item.Item[]{Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE,
                Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS};
        for (int i = 0; i < slots.length; i++) {
            ItemStack armor = new ItemStack(items[i]);
            armor.enchant(protection, 4);
            player.setItemSlot(slots[i], armor);
        }
        // Mock players are not world-ticked; tick once to apply equipment attributes.
        player.tick();
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        player.setHealth(200);
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1000, 4));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        assertTrue(context, player.getArmorValue() == 20, "Test player must be wearing full Netherite armor");
        MonsterChestEntity mimic = context.spawn(MonsterChestMod.MIMIC.get(), 3.0f, 1, 3.5f);
        mimic.setTarget(player);
        context.failIfEver(() -> {
            if (player.getHealth() < 200) {
                assertTrue(context, mimic.getBiteProgress(0) > 0.8, "Hit must occur when the jaw closes");
                assertTrue(context, Math.abs(player.getHealth() - 120) < 0.001,
                        "Armor, Protection IV and Resistance V must not reduce the 40% bite");
                expectPoison(context, player);
                assertTrue(context, player.getItemInHand(InteractionHand.OFF_HAND).is(Items.TOTEM_OF_UNDYING),
                        "A nonlethal bite must not consume a totem");
                context.succeed();
            }
        });
    }

    @GameTest(template = "empty")
    public void percentageBiteRespectsCreativeAndSpectator(GameTestHelper context) {
        floor(context);
        MonsterChestEntity mimic = context.spawn(MonsterChestMod.MIMIC.get(), 3, 1, 3);
        for (GameType mode : new GameType[]{GameType.CREATIVE, GameType.SPECTATOR}) {
            Player player = createMockPlayer(context, mode);
            assertFalse(context, mimic.doHurtTarget(player), "Bites must respect game-mode immunity");
            assertTrue(context, player.getHealth() == 20, "Creative and spectator players must stay unharmed");
            assertFalse(context, player.hasEffect(MobEffects.POISON), "Immune players must not be poisoned");
        }
        context.succeed();
    }

    private static void expectPoison(GameTestHelper context, Player player) {
        var poison = player.getEffect(MobEffects.POISON);
        assertTrue(context, poison != null && poison.getAmplifier() == 1 && poison.getDuration() == 200,
                "A successful bite must inflict Poison II for ten seconds");
    }

    @GameTest(template = "empty", timeoutTicks = 180)
    public void poisonContinuesDamagingAfterPlayerEscapes(GameTestHelper context) {
        floor(context);
        Player player = player(context, 4.1, 3.5);
        MonsterChestEntity mimic = context.spawn(MonsterChestMod.MIMIC.get(), 3.0f, 1, 3.5f);
        mimic.setTarget(player);
        long[] bittenAt = {-1};
        context.failIfEver(() -> {
            if (bittenAt[0] < 0 && player.hasEffect(MobEffects.POISON)) {
                assertTrue(context, Math.abs(player.getHealth() - 12) < 0.001,
                        "The initial hit must leave 60% health");
                bittenAt[0] = context.getTick();
                mimic.setNoAi(true);
                mimic.setTarget(null);
                Vec3 away = context.absoluteVec(new Vec3(7.5, 1, 7.5));
                player.moveTo(away.x, away.y, away.z, 0, 0);
                player.setNoGravity(true);
                player.setDeltaMovement(Vec3.ZERO);
            }
            if (bittenAt[0] >= 0) {
                // Advance real player/status-effect code without a connected network client.
                player.tick();
                if (context.getTick() > bittenAt[0] + 20 && player.getHealth() < 12) {
                    assertTrue(context, player.isAlive(), "Standard poison must not execute the player");
                    context.succeed();
                }
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public void mimicChasesAndHops(GameTestHelper context) {
        floor(context);
        Player player = player(context, 6.0, 5.5);
        MonsterChestEntity mimic = context.spawn(MonsterChestMod.MIMIC.get(), 1.5f, 1, 1.5f);
        mimic.setTarget(player);
        double startDistance = mimic.distanceToSqr(player);
        double groundY = mimic.getY();
        boolean[] hopped = {false};
        context.failIfEver(() -> {
            if (mimic.getY() > groundY + 0.2 && mimic.getDeltaMovement().y > 0) {
                hopped[0] = true;
            }
            if (hopped[0] && mimic.distanceToSqr(player) < startDistance * 0.4) {
                context.succeed();
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public void escapingBiteRangePreventsDamage(GameTestHelper context) {
        floor(context);
        Player player = player(context, 4.1, 3.5);
        MonsterChestEntity mimic = context.spawn(MonsterChestMod.MIMIC.get(), 3.0f, 1, 3.5f);
        mimic.setTarget(player);
        long[] escapedAt = {-1};
        context.failIfEver(() -> {
            if (escapedAt[0] < 0 && mimic.getBiteProgress(0) > 0) {
                Vec3 away = context.absoluteVec(new Vec3(7.5, 1, 7.5));
                player.moveTo(away.x, away.y, away.z, 0, 0);
                escapedAt[0] = context.getTick();
            }
            if (escapedAt[0] >= 0 && context.getTick() >= escapedAt[0] + 8) {
                assertTrue(context, player.getHealth() == 20, "Out-of-range bites must not damage players");
                assertFalse(context, player.hasEffect(MobEffects.POISON), "Dodged bites must not apply poison");
                context.succeed();
            }
        });
    }
}
