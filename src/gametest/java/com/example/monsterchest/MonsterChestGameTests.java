package com.example.monsterchest;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Hand;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

public class MonsterChestGameTests {
    private static void floor(TestContext context) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                context.setBlockState(x, 0, z, Blocks.STONE);
            }
        }
    }

    private static void pursuitFloor(TestContext context) {
        for (int x = 0; x < 32; x++) {
            for (int z = 0; z < 32; z++) {
                context.setBlockState(x, 1, z, Blocks.STONE);
            }
        }
    }

    private static PlayerEntity pursuitPlayer(TestContext context, double x, double z) {
        PlayerEntity player = context.createMockPlayer(GameMode.SURVIVAL);
        Vec3d pos = context.getAbsolute(new Vec3d(x, 2, z));
        player.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    private static MonsterChestEntity activatePursuer(TestContext context, PlayerEntity player, BlockPos pos) {
        context.setBlockState(pos, MonsterChestMod.MONSTER_CHEST);
        context.useBlock(pos, player);
        return context.getEntities(MonsterChestMod.MIMIC).getFirst();
    }

    @GameTest(templateName = "monster_chest_tests:activation_area", tickLimit = 30)
    public void activationLocksPlayerAndStartsPursuitImmediately(TestContext context) {
        pursuitFloor(context);
        PlayerEntity activator = pursuitPlayer(context, 20.5, 10.5);
        PlayerEntity distractor = pursuitPlayer(context, 6.5, 10.5);
        MonsterChestEntity mimic = activatePursuer(context, activator, new BlockPos(4, 2, 10));
        context.assertTrue(mimic.getTarget() == activator, "Activator must be locked on the activation tick");
        context.assertFalse(mimic.getNavigation().isIdle(), "A pursuit path must exist before the next AI tick");
        double startDistance = mimic.squaredDistanceTo(activator);
        mimic.setTarget(distractor);
        mimic.setTarget(null);
        context.runAtTick(4, () -> {
            context.assertTrue(mimic.getTarget() == activator, "Closer players and retaliation must not steal the lock");
            context.assertTrue(mimic.squaredDistanceTo(activator) < startDistance - 0.1,
                    "Mimic must start closing the distance within four ticks");
            NbtCompound saved = new NbtCompound();
            mimic.saveNbt(saved);
            context.assertTrue(saved.containsUuid("MimicTarget") && saved.getUuid("MimicTarget").equals(activator.getUuid()),
                    "Target identity must be saved with the mimic");
        });
        context.runAtTick(5, () -> mimic.damage(context.getWorld().getDamageSources().playerAttack(distractor), 1));
        context.runAtTick(10, () -> {
            context.assertTrue(mimic.getTarget() == activator, "Retaliation must not override the activation target");
            context.complete();
        });
    }

    @GameTest(templateName = "monster_chest_tests:activation_area", tickLimit = 180)
    public void pursuitRepathsWhenLockedPlayerChangesDirection(TestContext context) {
        pursuitFloor(context);
        PlayerEntity player = pursuitPlayer(context, 20.5, 10.5);
        MonsterChestEntity mimic = activatePursuer(context, player, new BlockPos(4, 2, 10));
        context.runAtTick(6, () -> {
            Vec3d next = context.getAbsolute(new Vec3d(20.5, 2, 18.5));
            player.refreshPositionAndAngles(next.x, next.y, next.z, 0, 0);
        });
        context.runAtTick(12, () -> {
            BlockPos destination = mimic.getNavigation().getTargetPos();
            context.assertTrue(destination != null && destination.getSquaredDistance(player.getBlockPos()) <= 4,
                    "Navigation must update within six ticks; destination=" + destination
                            + ", player=" + player.getBlockPos() + ", mimic=" + mimic.getBlockPos());
        });
        context.runAtEveryTick(() -> {
            if (context.getTick() > 12 && mimic.squaredDistanceTo(player) < 4) {
                context.assertTrue(mimic.getTarget() == player, "Pursuit must retain the activator while turning");
                context.complete();
            }
        });
    }

    @GameTest(templateName = "monster_chest_tests:activation_area", tickLimit = 160)
    public void pursuitPassesThroughOneBlockCorridorWithoutCircling(TestContext context) {
        pursuitFloor(context);
        for (int x = 2; x <= 24; x++) {
            for (int y = 2; y <= 5; y++) {
                context.setBlockState(x, y, 9, Blocks.STONE);
                context.setBlockState(x, y, 11, Blocks.STONE);
            }
        }
        PlayerEntity player = pursuitPlayer(context, 20.5, 10.5);
        MonsterChestEntity mimic = activatePursuer(context, player, new BlockPos(4, 2, 10));
        context.assertFalse(mimic.getNavigation().isIdle(), "A one-block passage must have a valid path");
        double[] previousX = {mimic.getX()};
        int[] reverseTicks = {0};
        context.runAtEveryTick(() -> {
            if (mimic.getX() < previousX[0] - 0.05) {
                ++reverseTicks[0];
            }
            previousX[0] = mimic.getX();
            if (mimic.squaredDistanceTo(player) < 4) {
                context.assertTrue(reverseTicks[0] <= 1, "An open, straight corridor must not cause backtracking loops");
                context.complete();
            }
        });
    }

    private static PlayerEntity player(TestContext context, double x, double z) {
        PlayerEntity player = context.createMockPlayer(GameMode.SURVIVAL);
        Vec3d pos = context.getAbsolute(new Vec3d(x, 1, z));
        player.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void chestOnlyAwakensWhenUsed(TestContext context) {
        floor(context);
        BlockPos pos = new BlockPos(2, 1, 2);
        context.setBlockState(pos, MonsterChestMod.MONSTER_CHEST);
        context.expectBlock(MonsterChestMod.MONSTER_CHEST, pos);
        context.dontExpectEntity(MonsterChestMod.MIMIC);
        PlayerEntity player = player(context, 4.5, 2.5);
        context.useBlock(pos, player);
        context.expectBlock(Blocks.AIR, pos);
        context.expectEntities(MonsterChestMod.MIMIC, 1);
        context.dontExpectEntity(EntityType.ZOMBIE);
        MonsterChestEntity mimic = context.getEntities(MonsterChestMod.MIMIC).getFirst();
        context.assertTrue(mimic.getTarget() == player, "Mimic must target the player who opened it");
        context.assertTrue(mimic.isPersistent(), "Activated mimic must survive normal despawn checks");
        context.assertTrue(mimic.getHealth() == 24, "Mimic attributes must be registered");
        context.assertEquals(mimic.getHomePos(), context.getAbsolutePos(pos), "Mimic must remember its origin");
        context.useBlock(pos, player);
        context.expectEntities(MonsterChestMod.MIMIC, 1);
        context.complete();
    }

    @GameTest(templateName = "monster_chest_tests:activation_area")
    public void awakeningActivatesOnlyMimicChestsWithinTenBlocks(TestContext context) {
        for (int x = 0; x < 32; x++) {
            for (int z = 0; z < 32; z++) {
                context.setBlockState(x, 1, z, Blocks.STONE);
            }
        }
        BlockPos center = new BlockPos(12, 2, 12);
        BlockPos[] inside = {center, center.add(10, 0, 0), center.add(-10, 0, 0),
                center.add(0, 0, 10), center.add(0, 0, -10), center.add(6, 0, 8),
                center.add(0, 10, 0), center.add(3, 4, 0)};
        BlockPos[] outside = {center.add(11, 0, 0), center.add(8, 0, 8),
                center.add(0, 11, 0), center.add(19, 0, 0)};
        for (int i = 0; i < inside.length; i++) {
            context.setBlockState(inside[i], MonsterChestMod.MONSTER_CHEST.getDefaultState()
                    .with(MonsterChestBlock.FACING, Direction.fromHorizontal(i % 4)));
        }
        for (BlockPos pos : outside) {
            context.setBlockState(pos, MonsterChestMod.MONSTER_CHEST);
        }
        BlockPos normalChestPos = center.add(0, 0, 3);
        context.setBlockState(normalChestPos, Blocks.CHEST);
        ChestBlockEntity normalChest = context.getBlockEntity(normalChestPos);
        normalChest.setStack(0, new ItemStack(Items.DIAMOND, 7));

        PlayerEntity player = context.createMockPlayer(GameMode.SURVIVAL);
        Vec3d playerPos = context.getAbsolute(new Vec3d(14.5, 2, 12.5));
        player.refreshPositionAndAngles(playerPos.x, playerPos.y, playerPos.z, 0, 0);
        context.useBlock(center, player);

        for (BlockPos pos : inside) {
            context.expectBlock(Blocks.AIR, pos);
        }
        for (BlockPos pos : outside) {
            context.expectBlock(MonsterChestMod.MONSTER_CHEST, pos);
        }
        context.expectEntities(MonsterChestMod.MIMIC, inside.length);
        for (MonsterChestEntity mimic : context.getEntities(MonsterChestMod.MIMIC)) {
            context.assertTrue(mimic.getTarget() == player, "All awakened mimics must target the activator");
            context.assertTrue(mimic.isPersistent(), "Every awakened mimic must remain persistent");
            context.assertTrue(mimic.getHomePos() != null, "Every awakened mimic must have its own home");
        }
        context.expectBlock(Blocks.CHEST, normalChestPos);
        context.assertTrue(normalChest.getStack(0).isOf(Items.DIAMOND)
                        && normalChest.getStack(0).getCount() == 7,
                "Normal chest inventory must be preserved");
        context.useBlock(center, player);
        context.expectEntities(MonsterChestMod.MIMIC, inside.length);
        context.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void awakenedMimicSurvivesSaveAndLoad(TestContext context) {
        floor(context);
        MonsterChestEntity mimic = context.spawnEntity(MonsterChestMod.MIMIC, 3, 1, 3);
        mimic.setPersistent();
        mimic.setHealth(13);
        BlockPos home = context.getAbsolutePos(new BlockPos(2, 1, 2));
        mimic.setHome(home, Direction.WEST);
        NbtCompound saved = new NbtCompound();
        mimic.saveNbt(saved);
        var restored = EntityType.loadEntityWithPassengers(saved, context.getWorld(), entity -> entity);
        context.assertTrue(restored instanceof MonsterChestEntity, "Save must preserve the custom mimic type");
        MonsterChestEntity loaded = (MonsterChestEntity) restored;
        context.assertTrue(loaded.getHealth() == 13 && loaded.isPersistent(),
                "Health and persistence must survive world reloads");
        context.assertEquals(loaded.getHomePos(), home, "Home must survive a world reload");
        context.assertEquals(loaded.getHomeFacing(), Direction.WEST, "Chest orientation must survive a world reload");
        context.complete();
    }

    private static MonsterChestEntity awakenAwayFromHome(TestContext context, PlayerEntity player) {
        for (int x = 0; x < 32; x++) {
            for (int z = 0; z < 32; z++) {
                context.setBlockState(x, 1, z, Blocks.STONE);
            }
        }
        BlockPos home = new BlockPos(4, 2, 4);
        context.setBlockState(home, MonsterChestMod.MONSTER_CHEST.getDefaultState()
                .with(MonsterChestBlock.FACING, Direction.WEST));
        context.useBlock(home, player);
        MonsterChestEntity mimic = context.getEntities(MonsterChestMod.MIMIC).getFirst();
        Vec3d away = context.getAbsolute(new Vec3d(12.5, 2, 4.5));
        mimic.refreshPositionAndAngles(away.x, away.y, away.z, 0, 0);
        return mimic;
    }

    @GameTest(templateName = "monster_chest_tests:activation_area", tickLimit = 380)
    public void losingTargetReturnsToOriginAndChestCanAwakenAgain(TestContext context) {
        PlayerEntity player = context.createMockPlayer(GameMode.SURVIVAL);
        MonsterChestEntity mimic = awakenAwayFromHome(context, player);
        // Keep the waiting phase stationary so random wandering cannot reach the platform edge.
        mimic.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED).setBaseValue(0);
        mimic.setTarget(null);
        boolean[] sawReturn = {false};
        boolean[] checkedSave = {false};
        Vec3d[] returnStart = {null};
        BlockPos home = new BlockPos(4, 2, 4);
        context.runAtEveryTick(() -> {
            if (mimic.isReturningHome()) {
                sawReturn[0] = true;
                if (returnStart[0] == null) {
                    returnStart[0] = context.getRelative(mimic.getPos());
                    mimic.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED).setBaseValue(0.54);
                }
                if (!checkedSave[0]) {
                    NbtCompound saved = new NbtCompound();
                    mimic.saveNbt(saved);
                    var loaded = EntityType.loadEntityWithPassengers(saved, context.getWorld(), entity -> entity);
                    context.assertTrue(loaded instanceof MonsterChestEntity restored && restored.isReturningHome()
                                    && restored.getHomePos().equals(context.getAbsolutePos(home)),
                            "A world reload must preserve the return journey and origin");
                    checkedSave[0] = true;
                }
            }
            if (context.getBlockState(home).isOf(MonsterChestMod.MONSTER_CHEST)) {
                context.assertTrue(sawReturn[0] && mimic.isRemoved(), "Old entity must be replaced by a dormant chest");
                context.assertTrue(mimic.getPos().squaredDistanceTo(Vec3d.ofBottomCenter(context.getAbsolutePos(home)))
                                <= 0.75 * 0.75,
                        "Mimic must walk back on an open path; return start=" + returnStart[0]
                                + ", end=" + context.getRelative(mimic.getPos()) + ", tick=" + context.getTick());
                context.expectBlockProperty(home, MonsterChestBlock.FACING, Direction.WEST);
                context.useBlock(home, player);
                context.expectEntities(MonsterChestMod.MIMIC, 1);
                MonsterChestEntity next = context.getEntities(MonsterChestMod.MIMIC).getFirst();
                context.assertTrue(next != mimic && next.getTarget() == player,
                        "Restored chest must reactivate normally");
                context.assertEquals(next.getHomePos(), context.getAbsolutePos(home), "Reactivated chest must keep its origin");
                context.complete();
            }
        });
    }

    @GameTest(templateName = "monster_chest_tests:activation_area", tickLimit = 280)
    public void killingPlayerReturnsHomeInsteadOfAttackingAnotherPlayer(TestContext context) {
        PlayerEntity victim = context.createMockPlayer(GameMode.SURVIVAL);
        MonsterChestEntity mimic = awakenAwayFromHome(context, victim);
        Vec3d victimPos = context.getAbsolute(new Vec3d(13.5, 2, 4.5));
        victim.refreshPositionAndAngles(victimPos.x, victimPos.y, victimPos.z, 0, 0);
        victim.setHealth(4);
        boolean[] killed = {false};
        PlayerEntity other = context.createMockPlayer(GameMode.SURVIVAL);
        context.runAtEveryTick(() -> {
            if (!victim.isAlive()) {
                killed[0] = true;
                mimic.setTarget(other);
                context.assertTrue(mimic.getTarget() == null, "Returning mimic must not acquire a new target");
            }
            if (context.getBlockState(new BlockPos(4, 2, 4)).isOf(MonsterChestMod.MONSTER_CHEST)) {
                context.assertTrue(killed[0] && mimic.isRemoved(), "Killing a player must restore the original chest");
                context.expectBlockProperty(new BlockPos(4, 2, 4), MonsterChestBlock.FACING, Direction.WEST);
                context.complete();
            }
        });
    }

    @GameTest(templateName = "monster_chest_tests:activation_area", tickLimit = 400)
    public void returningChestDoesNotOverwriteAnOccupiedOrigin(TestContext context) {
        PlayerEntity player = context.createMockPlayer(GameMode.SURVIVAL);
        MonsterChestEntity mimic = awakenAwayFromHome(context, player);
        mimic.setTarget(null);
        BlockPos home = new BlockPos(4, 2, 4);
        context.setBlockState(home, Blocks.STONE);
        long[] reachedHomeAt = {-1};
        context.runAtEveryTick(() -> {
            if (mimic.isReturningHome() && mimic.squaredDistanceTo(Vec3d.ofBottomCenter(context.getAbsolutePos(home))) < 4
                    && reachedHomeAt[0] < 0) {
                reachedHomeAt[0] = context.getTick();
            }
            if (reachedHomeAt[0] >= 0 && context.getTick() == reachedHomeAt[0] + 10) {
                context.expectBlock(Blocks.STONE, home);
                context.assertTrue(mimic.isAlive(), "Occupied origin must not delete or duplicate the mimic");
                context.removeBlock(home);
            }
            if (context.getBlockState(home).isOf(MonsterChestMod.MONSTER_CHEST)) {
                context.assertTrue(mimic.isRemoved(), "Mimic must repack after its origin is freed");
                context.complete();
            }
        });
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 160)
    public void biteDamagesPlayerWhenJawCloses(TestContext context) {
        floor(context);
        PlayerEntity player = player(context, 4.1, 3.5);
        MonsterChestEntity mimic = context.spawnEntity(MonsterChestMod.MIMIC, 3.0f, 1, 3.5f);
        mimic.setTarget(player);
        boolean[] sawWindup = {false};
        context.runAtEveryTick(() -> {
            float bite = mimic.getBiteProgress(0);
            if (bite > 0 && player.getHealth() == 20) {
                sawWindup[0] = true;
            }
            if (player.getHealth() < 20) {
                context.assertTrue(sawWindup[0], "Damage must follow the visible bite windup");
                context.assertTrue(bite > 0.8, "Damage must occur near the closed-jaw frame");
                context.assertTrue(Math.abs(player.getHealth() - 12) < 0.001,
                        "One bite must remove 40% of maximum health");
                expectPoison(context, player);
                context.complete();
            }
        });
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 160)
    public void biteRemovesFortyPercentThroughProtectedNetherite(TestContext context) {
        floor(context);
        PlayerEntity player = player(context, 4.1, 3.5);
        var protection = context.getWorld().getRegistryManager().get(RegistryKeys.ENCHANTMENT)
                .entryOf(Enchantments.PROTECTION);
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        var items = new net.minecraft.item.Item[]{Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE,
                Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS};
        for (int i = 0; i < slots.length; i++) {
            ItemStack armor = new ItemStack(items[i]);
            armor.addEnchantment(protection, 4);
            player.equipStack(slots[i], armor);
        }
        // Mock players are not world-ticked; tick once to apply equipment attributes.
        player.tick();
        player.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(200);
        player.setHealth(200);
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 1000, 4));
        player.setStackInHand(Hand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        context.assertTrue(player.getArmor() == 20, "Test player must be wearing full Netherite armor");
        MonsterChestEntity mimic = context.spawnEntity(MonsterChestMod.MIMIC, 3.0f, 1, 3.5f);
        mimic.setTarget(player);
        context.runAtEveryTick(() -> {
            if (player.getHealth() < 200) {
                context.assertTrue(mimic.getBiteProgress(0) > 0.8, "Hit must occur when the jaw closes");
                context.assertTrue(Math.abs(player.getHealth() - 120) < 0.001,
                        "Armor, Protection IV and Resistance V must not reduce the 40% bite");
                expectPoison(context, player);
                context.assertTrue(player.getStackInHand(Hand.OFF_HAND).isOf(Items.TOTEM_OF_UNDYING),
                        "A nonlethal bite must not consume a totem");
                context.complete();
            }
        });
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void percentageBiteRespectsCreativeAndSpectator(TestContext context) {
        floor(context);
        MonsterChestEntity mimic = context.spawnEntity(MonsterChestMod.MIMIC, 3, 1, 3);
        for (GameMode mode : new GameMode[]{GameMode.CREATIVE, GameMode.SPECTATOR}) {
            PlayerEntity player = context.createMockPlayer(mode);
            context.assertFalse(mimic.tryAttack(player), "Bites must respect game-mode immunity");
            context.assertTrue(player.getHealth() == 20, "Creative and spectator players must stay unharmed");
            context.assertFalse(player.hasStatusEffect(StatusEffects.POISON), "Immune players must not be poisoned");
        }
        context.complete();
    }

    private static void expectPoison(TestContext context, PlayerEntity player) {
        var poison = player.getStatusEffect(StatusEffects.POISON);
        context.assertTrue(poison != null && poison.getAmplifier() == 1 && poison.getDuration() == 200,
                "A successful bite must inflict Poison II for ten seconds");
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 180)
    public void poisonContinuesDamagingAfterPlayerEscapes(TestContext context) {
        floor(context);
        PlayerEntity player = player(context, 4.1, 3.5);
        MonsterChestEntity mimic = context.spawnEntity(MonsterChestMod.MIMIC, 3.0f, 1, 3.5f);
        mimic.setTarget(player);
        long[] bittenAt = {-1};
        context.runAtEveryTick(() -> {
            if (bittenAt[0] < 0 && player.hasStatusEffect(StatusEffects.POISON)) {
                context.assertTrue(Math.abs(player.getHealth() - 12) < 0.001,
                        "The initial hit must leave 60% health");
                bittenAt[0] = context.getTick();
                mimic.setAiDisabled(true);
                mimic.setTarget(null);
                Vec3d away = context.getAbsolute(new Vec3d(7.5, 1, 7.5));
                player.refreshPositionAndAngles(away.x, away.y, away.z, 0, 0);
                player.setNoGravity(true);
                player.setVelocity(Vec3d.ZERO);
            }
            if (bittenAt[0] >= 0) {
                // Advance real player/status-effect code without a connected network client.
                player.tick();
                if (context.getTick() > bittenAt[0] + 20 && player.getHealth() < 12) {
                    context.assertTrue(player.isAlive(), "Standard poison must not execute the player");
                    context.complete();
                }
            }
        });
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 160)
    public void mimicChasesAndHops(TestContext context) {
        floor(context);
        PlayerEntity player = player(context, 6.0, 5.5);
        MonsterChestEntity mimic = context.spawnEntity(MonsterChestMod.MIMIC, 1.5f, 1, 1.5f);
        mimic.setTarget(player);
        double startDistance = mimic.squaredDistanceTo(player);
        double groundY = mimic.getY();
        boolean[] hopped = {false};
        context.runAtEveryTick(() -> {
            if (mimic.getY() > groundY + 0.2 && mimic.getVelocity().y > 0) {
                hopped[0] = true;
            }
            if (hopped[0] && mimic.squaredDistanceTo(player) < startDistance * 0.4) {
                context.complete();
            }
        });
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 160)
    public void escapingBiteRangePreventsDamage(TestContext context) {
        floor(context);
        PlayerEntity player = player(context, 4.1, 3.5);
        MonsterChestEntity mimic = context.spawnEntity(MonsterChestMod.MIMIC, 3.0f, 1, 3.5f);
        mimic.setTarget(player);
        long[] escapedAt = {-1};
        context.runAtEveryTick(() -> {
            if (escapedAt[0] < 0 && mimic.getBiteProgress(0) > 0) {
                Vec3d away = context.getAbsolute(new Vec3d(7.5, 1, 7.5));
                player.refreshPositionAndAngles(away.x, away.y, away.z, 0, 0);
                escapedAt[0] = context.getTick();
            }
            if (escapedAt[0] >= 0 && context.getTick() >= escapedAt[0] + 8) {
                context.assertTrue(player.getHealth() == 20, "Out-of-range bites must not damage players");
                context.assertFalse(player.hasStatusEffect(StatusEffects.POISON), "Dodged bites must not apply poison");
                context.complete();
            }
        });
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void structureLootChestConvertsAndSkipsVillageChests(TestContext context) {
        floor(context);
        BlockPos dungeonPos = context.getAbsolutePos(new BlockPos(2, 1, 2));
        BlockPos villagePos = context.getAbsolutePos(new BlockPos(4, 1, 2));
        var chestState = Blocks.CHEST.getDefaultState().with(net.minecraft.block.ChestBlock.FACING, Direction.EAST);
        context.getWorld().setBlockState(dungeonPos, chestState);
        context.getWorld().setBlockState(villagePos, chestState);

        var dungeonBe = (ChestBlockEntity) context.getWorld().getBlockEntity(dungeonPos);
        dungeonBe.setLootTable(net.minecraft.loot.LootTables.SIMPLE_DUNGEON_CHEST, 123L);
        var villageBe = (ChestBlockEntity) context.getWorld().getBlockEntity(villagePos);
        villageBe.setLootTable(net.minecraft.loot.LootTables.VILLAGE_WEAPONSMITH_CHEST, 123L);

        context.assertTrue(MimicWorldgen.convertLootChest(context.getWorld(), dungeonPos, 1.0f),
                "Eligible dungeon loot chest must convert when chance is 1.0");
        context.assertFalse(MimicWorldgen.convertLootChest(context.getWorld(), villagePos, 1.0f),
                "Friendly village loot chest must stay safe");

        var converted = context.getWorld().getBlockState(dungeonPos);
        context.assertTrue(converted.isOf(MonsterChestMod.MONSTER_CHEST)
                && converted.get(MonsterChestBlock.FACING) == Direction.EAST,
                "Converted monster chest must preserve original chest facing");
        context.assertTrue(context.getWorld().getBlockState(villagePos).isOf(Blocks.CHEST),
                "Village chest must remain untouched");
        context.complete();
    }

    @GameTest(templateName = "monster_chest_tests:activation_area", tickLimit = 120)
    public void tongueGrappleSlowsAndPullsPlayer(TestContext context) {
        pursuitFloor(context);
        PlayerEntity player = pursuitPlayer(context, 10.5, 10.5);
        MonsterChestEntity mimic = activatePursuer(context, player, new BlockPos(4, 2, 10));
        double startDistSq = mimic.squaredDistanceTo(player);
        context.runAtEveryTick(() -> {
            if (mimic.getTongueCooldown() > 12) {
                context.assertTrue(player.hasStatusEffect(StatusEffects.SLOWNESS),
                        "Tongue grapple must inflict Slowness on the target");
                context.assertTrue(player.getHealth() < 20, "Tongue grapple must deal light lash damage");
                context.assertTrue(player.getVelocity().lengthSquared() > 0.01
                                || mimic.squaredDistanceTo(player) < startDistSq,
                        "Tongue grapple must pull the player toward the mimic");
                context.complete();
            }
        });
    }

    @GameTest(templateName = "monster_chest_tests:activation_area", tickLimit = 140)
    public void lungeDashPouncesAtDistantTarget(TestContext context) {
        pursuitFloor(context);
        PlayerEntity player = pursuitPlayer(context, 15.5, 10.5);
        MonsterChestEntity mimic = activatePursuer(context, player, new BlockPos(4, 2, 10));
        boolean[] sawFastDash = {false};
        context.runAtEveryTick(() -> {
            if (mimic.isLunging() && mimic.getVelocity().horizontalLength() > 0.45) {
                sawFastDash[0] = true;
            }
            if (sawFastDash[0] && mimic.getLungeCooldown() > 0 && !mimic.isLunging()) {
                context.complete();
            }
        });
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 160)
    public void summonedMimicRepacksInPlaceWhenIdle(TestContext context) {
        floor(context);
        MonsterChestEntity mimic = context.spawnEntity(MonsterChestMod.MIMIC, 3.5f, 1, 3.5f);
        mimic.setPersistent();
        BlockPos expectedPos = new BlockPos(3, 1, 3);
        context.runAtEveryTick(() -> {
            if (context.getBlockState(expectedPos).isOf(MonsterChestMod.MONSTER_CHEST)) {
                context.assertTrue(mimic.isRemoved(), "Repacked mimic entity must be discarded");
                context.complete();
            }
        });
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void dungeonRoomSpawnsExtraDisguisedMimicChest(TestContext context) {
        floor(context);
        BlockPos spawnerPos = context.getAbsolutePos(new BlockPos(4, 1, 4));
        context.getWorld().setBlockState(spawnerPos, Blocks.SPAWNER.getDefaultState());
        context.assertTrue(MimicWorldgen.spawnExtraDungeonChest(context.getWorld(), spawnerPos),
                "Dungeon room with open stone floor around a spawner must spawn an extra disguised Mimic chest");
        int found = 0;
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                if (context.getBlockState(new BlockPos(x, 1, z)).isOf(MonsterChestMod.MONSTER_CHEST)) {
                    ++found;
                }
            }
        }
        context.assertTrue(found == 1, "Expected exactly one extra disguised Mimic chest in the dungeon room");
        context.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void configFileGeneratedAndOverridesStatsAndRareDrops(TestContext context) {
        floor(context);
        context.assertTrue(java.nio.file.Files.exists(MimicConfig.getConfigPath()),
                "monster_chest.json config file must be generated on disk");

        MimicConfig custom = new MimicConfig();
        custom.mimicMaxHealth = 42.0;
        custom.biteUsePercentDamage = false;
        custom.biteFlatDamage = 6.0f;
        custom.bitePoisonDurationTicks = 0;
        custom.rareDropChance = 1.0f;
        custom.rareDropRolls = 3;

        MonsterChestEntity mimic = context.spawnEntity(MonsterChestMod.MIMIC, 3.5f, 1, 3.5f);
        mimic.applyConfiguredStats(custom);
        context.assertTrue(Math.abs(mimic.getMaxHealth() - 42.0f) < 0.01f
                        && Math.abs(mimic.getHealth() - 42.0f) < 0.01f,
                "Config maxHealth must update the Mimic's max health and starting health");

        PlayerEntity victim = player(context, 4.5, 3.5);
        context.assertTrue(mimic.tryAttack(victim, custom), "Configured flat-damage bite must hit survival player");
        context.assertTrue(Math.abs(victim.getHealth() - 14.0f) < 0.01f,
                "Flat bite damage from config must deal exact 6.0 damage (20 -> 14)");
        context.assertFalse(victim.hasStatusEffect(StatusEffects.POISON),
                "Setting poison duration to 0 in config must disable poison");

        mimic.dropRareLoot(context.getWorld().getDamageSources().generic(), custom);
        var dropped = context.getEntities(EntityType.ITEM);
        context.assertTrue(dropped.size() == 3,
                "100% rareDropChance with 3 rolls must drop 3 rare treasure stacks, got " + dropped.size());
        context.complete();
    }
}
