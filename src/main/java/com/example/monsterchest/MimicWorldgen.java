package com.example.monsterchest;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.block.enums.ChestType;
import net.minecraft.loot.LootTable;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.List;

/** Converts structure loot chests and randomly spawns extra ambush Mimics inside dungeon/vault rooms. */
public final class MimicWorldgen {
    private static final int MAX_EXTRA_PER_CHUNK = 2;

    private MimicWorldgen() {
    }

    public static void register() {
        ServerChunkEvents.CHUNK_LOAD.register((world, chunk) -> {
            MimicConfig config = MimicConfig.get();
            if (!config.naturalStructureMimicEnabled) {
                return;
            }
            MimicWorldgenState worldgenState = MimicWorldgenState.get(world);
            if (worldgenState.isProcessed(chunk.getPos())) {
                return;
            }
            worldgenState.markProcessed(chunk.getPos());

            List<BlockPos> lootChests = null;
            List<BlockPos> roomAnchors = null;
            for (BlockEntity be : chunk.getBlockEntities().values()) {
                if (be instanceof ChestBlockEntity chest && isEligibleStructureChest(chest)) {
                    if (lootChests == null) {
                        lootChests = new ArrayList<>();
                    }
                    lootChests.add(chest.getPos().toImmutable());
                    if (roomAnchors == null) {
                        roomAnchors = new ArrayList<>();
                    }
                    roomAnchors.add(chest.getPos().toImmutable());
                } else if (be instanceof MobSpawnerBlockEntity || be instanceof TrialSpawnerBlockEntity) {
                    if (roomAnchors == null) {
                        roomAnchors = new ArrayList<>();
                    }
                    roomAnchors.add(be.getPos().toImmutable());
                }
            }

            if (lootChests == null && roomAnchors == null) {
                return;
            }

            List<BlockPos> chestsToInspect = lootChests;
            List<BlockPos> anchorsToInspect = roomAnchors;
            world.getServer().execute(() -> {
                MimicConfig latest = MimicConfig.get();
                if (!latest.naturalStructureMimicEnabled) {
                    return;
                }
                if (chestsToInspect != null && latest.structureReplaceChance > 0.0f) {
                    for (BlockPos pos : chestsToInspect) {
                        if (world.isChunkLoaded(pos)) {
                            convertLootChest(world, pos, latest.structureReplaceChance);
                        }
                    }
                }
                if (anchorsToInspect != null && latest.dungeonExtraChestChance > 0.0f) {
                    int spawned = 0;
                    for (BlockPos anchor : anchorsToInspect) {
                        if (spawned >= MAX_EXTRA_PER_CHUNK) {
                            break;
                        }
                        if (world.isChunkLoaded(anchor)
                                && deterministicRoll(world.getSeed() ^ 0x517CC1B727220A95L, anchor)
                                < latest.dungeonExtraChestChance
                                && spawnExtraDungeonChest(world, anchor)) {
                            ++spawned;
                        }
                    }
                }
            });
        });
    }

    public static boolean convertLootChest(ServerWorld world, BlockPos pos, float chance) {
        BlockEntity be = world.getBlockEntity(pos);
        if (!(be instanceof ChestBlockEntity chest) || !isEligibleStructureChest(chest)) {
            return false;
        }
        if (deterministicRoll(world.getSeed(), pos) >= chance) {
            return false;
        }
        BlockState oldState = world.getBlockState(pos);
        Direction facing = oldState.get(ChestBlock.FACING);
        chest.setLootTable(null);
        world.removeBlockEntity(pos);
        return world.setBlockState(pos, MonsterChestMod.MONSTER_CHEST.getDefaultState()
                .with(MonsterChestBlock.FACING, facing), Block.NOTIFY_ALL);
    }

    /** Places a disguised Monster Chest on an open solid floor spot inside a dungeon/vault room near anchor. */
    public static boolean spawnExtraDungeonChest(ServerWorld world, BlockPos anchor) {
        List<BlockPos> candidates = new ArrayList<>();
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) < 2) {
                        continue;
                    }
                    BlockPos candidate = anchor.add(dx, dy, dz);
                    if (isValidDungeonSpot(world, candidate)) {
                        candidates.add(candidate.toImmutable());
                    }
                }
            }
        }
        if (candidates.isEmpty()) {
            return false;
        }
        int index = Math.floorMod((int) (world.getSeed() ^ anchor.asLong()), candidates.size());
        BlockPos chosen = candidates.get(index);
        Direction facing = faceToward(chosen, anchor);
        return world.setBlockState(chosen, MonsterChestMod.MONSTER_CHEST.getDefaultState()
                .with(MonsterChestBlock.FACING, facing), Block.NOTIFY_ALL);
    }

    private static boolean isValidDungeonSpot(ServerWorld world, BlockPos pos) {
        if (!world.isChunkLoaded(pos) || !world.getBlockState(pos).isAir() || !world.getBlockState(pos.up()).isAir()) {
            return false;
        }
        if (!world.getFluidState(pos).isEmpty()) {
            return false;
        }
        BlockPos below = pos.down();
        BlockState floorState = world.getBlockState(below);
        if (!floorState.isSideSolidFullSquare(world, below, Direction.UP)) {
            return false;
        }
        // Avoid placing directly beside another chest/mimic so chests look cleanly separated.
        for (Direction dir : Direction.Type.HORIZONTAL) {
            BlockState side = world.getBlockState(pos.offset(dir));
            if (side.isOf(Blocks.CHEST) || side.isOf(Blocks.TRAPPED_CHEST) || side.isOf(MonsterChestMod.MONSTER_CHEST)) {
                return false;
            }
        }
        return true;
    }

    private static Direction faceToward(BlockPos from, BlockPos target) {
        int dx = target.getX() - from.getX();
        int dz = target.getZ() - from.getZ();
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx >= 0 ? Direction.EAST : Direction.WEST;
        }
        return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
    }

    private static boolean isEligibleStructureChest(ChestBlockEntity chest) {
        RegistryKey<LootTable> lootTable = chest.getLootTable();
        if (lootTable == null) {
            return false;
        }
        String fullId = lootTable.getValue().toString();
        String path = lootTable.getValue().getPath();
        // Keep starter bonus chests, friendly village chests, and any user-blacklisted loot tables safe.
        if (path.equals("chests/spawn_bonus_chest") || path.startsWith("chests/village/")) {
            return false;
        }
        List<String> blacklist = MimicConfig.get().lootTableBlacklist;
        if (blacklist != null) {
            for (String blocked : blacklist) {
                if (blocked != null && !blocked.isEmpty() && (fullId.equals(blocked) || fullId.startsWith(blocked))) {
                    return false;
                }
            }
        }
        BlockState state = chest.getCachedState();
        return state.isOf(Blocks.CHEST)
                && state.get(ChestBlock.CHEST_TYPE) == ChestType.SINGLE
                && !state.get(ChestBlock.WATERLOGGED);
    }

    /** Stable per-world, per-position roll in [0, 1). */
    static float deterministicRoll(long seed, BlockPos pos) {
        long z = seed ^ (pos.asLong() * 0x9E3779B97F4A7C15L);
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        z = z ^ (z >>> 31);
        return (float) ((z >>> 40) / (double) (1L << 24));
    }
}
