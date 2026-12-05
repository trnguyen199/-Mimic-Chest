package com.example.monsterchest;

import com.example.monsterchest.platform.Services;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.List;

/** Converts structure loot chests and randomly spawns extra ambush Mimics inside dungeon/vault rooms. */
public final class MimicWorldgen {
    private static final int MAX_EXTRA_PER_CHUNK = 2;

    private MimicWorldgen() {
    }

    public static void register() {
        Services.PLATFORM.registerChunkLoadListener((level, chunk) -> {
            if (!(chunk instanceof LevelChunk levelChunk)) {
                return;
            }
            MimicConfig config = MimicConfig.get();
            if (!config.naturalStructureMimicEnabled) {
                return;
            }
            MimicWorldgenState worldgenState = MimicWorldgenState.get(level);
            if (worldgenState.isProcessed(chunk.getPos())) {
                return;
            }
            worldgenState.markProcessed(chunk.getPos());

            List<BlockPos> lootChests = null;
            List<BlockPos> roomAnchors = null;
            for (BlockEntity be : levelChunk.getBlockEntities().values()) {
                if (be instanceof ChestBlockEntity chest && isEligibleStructureChest(chest)) {
                    if (lootChests == null) {
                        lootChests = new ArrayList<>();
                    }
                    lootChests.add(chest.getBlockPos().immutable());
                    if (roomAnchors == null) {
                        roomAnchors = new ArrayList<>();
                    }
                    roomAnchors.add(chest.getBlockPos().immutable());
                } else if (be instanceof SpawnerBlockEntity || be instanceof TrialSpawnerBlockEntity) {
                    if (roomAnchors == null) {
                        roomAnchors = new ArrayList<>();
                    }
                    roomAnchors.add(be.getBlockPos().immutable());
                }
            }

            if (lootChests == null && roomAnchors == null) {
                return;
            }

            List<BlockPos> chestsToInspect = lootChests;
            List<BlockPos> anchorsToInspect = roomAnchors;
            level.getServer().execute(() -> {
                MimicConfig latest = MimicConfig.get();
                if (!latest.naturalStructureMimicEnabled) {
                    return;
                }
                if (chestsToInspect != null && latest.structureReplaceChance > 0.0f) {
                    for (BlockPos pos : chestsToInspect) {
                        if (level.isLoaded(pos)) {
                            convertLootChest(level, pos, latest.structureReplaceChance);
                        }
                    }
                }
                if (anchorsToInspect != null && latest.dungeonExtraChestChance > 0.0f) {
                    int spawned = 0;
                    for (BlockPos anchor : anchorsToInspect) {
                        if (spawned >= MAX_EXTRA_PER_CHUNK) {
                            break;
                        }
                        if (level.isLoaded(anchor)
                                && deterministicRoll(level.getSeed() ^ 0x517CC1B727220A95L, anchor)
                                < latest.dungeonExtraChestChance
                                && spawnExtraDungeonChest(level, anchor)) {
                            ++spawned;
                        }
                    }
                }
            });
        });
    }

    public static boolean convertLootChest(ServerLevel level, BlockPos pos, float chance) {
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof ChestBlockEntity chest) || !isEligibleStructureChest(chest)) {
            return false;
        }
        if (deterministicRoll(level.getSeed(), pos) >= chance) {
            return false;
        }
        BlockState oldState = level.getBlockState(pos);
        Direction facing = oldState.getValue(ChestBlock.FACING);
        chest.setLootTable(null);
        level.removeBlockEntity(pos);
        return level.setBlock(pos, MonsterChestCommon.MONSTER_CHEST.get().defaultBlockState()
                .setValue(MonsterChestBlock.FACING, facing), Block.UPDATE_ALL);
    }

    public static boolean spawnExtraDungeonChest(ServerLevel level, BlockPos anchor) {
        List<BlockPos> candidates = new ArrayList<>();
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) < 2) {
                        continue;
                    }
                    BlockPos candidate = anchor.offset(dx, dy, dz);
                    if (isValidDungeonSpot(level, candidate)) {
                        candidates.add(candidate.immutable());
                    }
                }
            }
        }
        if (candidates.isEmpty()) {
            return false;
        }
        int index = Math.floorMod((int) (level.getSeed() ^ anchor.asLong()), candidates.size());
        BlockPos chosen = candidates.get(index);
        Direction facing = faceToward(chosen, anchor);
        return level.setBlock(chosen, MonsterChestCommon.MONSTER_CHEST.get().defaultBlockState()
                .setValue(MonsterChestBlock.FACING, facing), Block.UPDATE_ALL);
    }

    private static boolean isValidDungeonSpot(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos) || !level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()) {
            return false;
        }
        if (!level.getFluidState(pos).isEmpty()) {
            return false;
        }
        BlockPos below = pos.below();
        BlockState floorState = level.getBlockState(below);
        if (!floorState.isFaceSturdy(level, below, Direction.UP)) {
            return false;
        }
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockState side = level.getBlockState(pos.relative(dir));
            if (side.is(Blocks.CHEST) || side.is(Blocks.TRAPPED_CHEST) || side.is(MonsterChestCommon.MONSTER_CHEST.get())) {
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
        var lootTable = chest.getLootTable();
        if (lootTable == null) {
            return false;
        }
        String path = lootTable.identifier().getPath();
        if (path.equals("chests/spawn_bonus_chest") || path.startsWith("chests/village/")) {
            return false;
        }
        BlockState state = chest.getBlockState();
        return state.is(Blocks.CHEST)
                && state.getValue(ChestBlock.TYPE) == ChestType.SINGLE
                && !state.getValue(ChestBlock.WATERLOGGED);
    }

    static float deterministicRoll(long seed, BlockPos pos) {
        long z = seed ^ (pos.asLong() * 0x9E3779B97F4A7C15L);
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        z = z ^ (z >>> 31);
        return (float) ((z >>> 40) / (double) (1L << 24));
    }
}
