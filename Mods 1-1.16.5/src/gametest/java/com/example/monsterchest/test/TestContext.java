package com.example.monsterchest.test;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Property;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/** Minimal real-world test adapter; production entities and AI tick normally in ServerWorld. */
public final class TestContext {
    private final ServerWorld world;
    private final BlockPos origin;
    private final int size;
    private final int limit;
    private final Entity readinessProbe;
    private final Map<Long, List<Runnable>> scheduled = new TreeMap<>();
    private final List<Runnable> everyTick = new ArrayList<>();
    private long tick;
    private boolean completed;

    TestContext(ServerWorld world, BlockPos origin, GameTest metadata) {
        this.world = world;
        this.origin = origin;
        this.size = metadata.templateName().equals("empty") ? 8 : 32;
        this.limit = metadata.tickLimit();
        this.readinessProbe = com.example.monsterchest.MonsterChestMod.MIMIC.create(world);
    }

    void prepare() {
        // Keep a complete neighboring ring loaded even for the small, one-chunk arenas.
        int lastChunk = (size - 1) / 16;
        for (int x = -1; x <= lastChunk + 1; x++) {
            for (int z = -1; z <= lastChunk + 1; z++) {
                int cx = (origin.getX() >> 4) + x;
                int cz = (origin.getZ() >> 4) + z;
                world.setChunkForced(cx, cz, true);
                world.getChunkManager().setChunkForced(new net.minecraft.util.math.ChunkPos(cx, cz), true);
                world.getChunk(cx, cz);
            }
        }
        for (Entity entity : world.getEntitiesByClass(Entity.class, bounds().expand(3), entity -> true)) {
            entity.remove();
        }
        for (BlockPos pos : BlockPos.iterate(origin, origin.add(size - 1, 23, size - 1))) {
            if (!world.getBlockState(pos).isAir()) world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2);
        }
    }

    boolean isReady() {
        int lastChunk = (size - 1) / 16;
        for (int x = 0; x <= lastChunk; x++) {
            for (int z = 0; z <= lastChunk; z++) {
                readinessProbe.refreshPositionAndAngles(origin.getX() + x * 16 + 8, origin.getY() + 1,
                        origin.getZ() + z * 16 + 8, 0, 0);
                if (!world.getChunkManager().shouldTickEntity(readinessProbe)) return false;
            }
        }
        return true;
    }

    void advance() {
        if (completed) return;
        ++tick;
        List<Runnable> due = scheduled.remove(tick);
        if (due != null) for (Runnable task : due) if (!completed) task.run();
        for (Runnable task : new ArrayList<>(everyTick)) if (!completed) task.run();
        if (!completed && tick >= limit) {
            StringBuilder details = new StringBuilder("Timed out after " + limit + " ticks");
            for (com.example.monsterchest.MonsterChestEntity entity : world.getEntitiesByClass(
                    com.example.monsterchest.MonsterChestEntity.class, bounds().expand(3), mob -> !mob.removed)) {
                details.append("; mimic age=").append(entity.age).append(" pos=").append(entity.getPos())
                        .append(" velocity=").append(entity.getVelocity()).append(" ground=").append(entity.isOnGround())
                        .append(" navigationIdle=").append(entity.getNavigation().isIdle())
                        .append(" updateNeeded=").append(entity.updateNeeded)
                        .append(" chunkReady=").append(world.getChunkManager().shouldTickEntity(entity))
                        .append(" target=").append(entity.getTarget() == null ? "none" : entity.getTarget().getPos());
            }
            throwGameTestException(details.toString());
        }
    }

    boolean isCompleted() { return completed; }
    public long getTick() { return tick; }
    public ServerWorld getWorld() { return world; }
    public BlockPos getAbsolutePos(BlockPos relative) { return origin.add(relative); }
    public Vec3d getAbsolute(Vec3d relative) { return relative.add(origin.getX(), origin.getY(), origin.getZ()); }
    private Box bounds() { return new Box(origin, origin.add(size, 24, size)); }
    public BlockState getBlockState(BlockPos relative) { return world.getBlockState(getAbsolutePos(relative)); }
    public BlockEntity getBlockEntity(BlockPos relative) { return world.getBlockEntity(getAbsolutePos(relative)); }

    public void setBlockState(int x, int y, int z, Block block) { setBlockState(new BlockPos(x, y, z), block); }
    public void setBlockState(int x, int y, int z, BlockState state) { setBlockState(new BlockPos(x, y, z), state); }
    public void setBlockState(BlockPos relative, Block block) { setBlockState(relative, block.getDefaultState()); }
    public void setBlockState(BlockPos relative, BlockState state) { world.setBlockState(getAbsolutePos(relative), state, 3); }
    public void removeBlock(BlockPos relative) { world.removeBlock(getAbsolutePos(relative), false); }

    public <T extends Entity> T spawnEntity(EntityType<T> type, int x, int y, int z) {
        return spawnEntity(type, (float) x, (float) y, (float) z);
    }
    public <T extends Entity> T spawnEntity(EntityType<T> type, float x, float y, float z) {
        T entity = type.create(world);
        if (entity == null) throw new AssertionError("Could not create " + type);
        Vec3d pos = getAbsolute(new Vec3d(x, y, z));
        entity.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0, 0);
        if (!world.spawnEntity(entity)) throw new AssertionError("Could not spawn " + type);
        return entity;
    }
    public void expectBlock(Block block, BlockPos relative) {
        if (getBlockState(relative).getBlock() != block) throwGameTestException("Wrong block at " + relative);
    }
    public void dontExpectEntity(EntityType<?> type) {
        if (!world.getEntitiesByClass(Entity.class, bounds(), entity -> !entity.removed && entity.getType() == type).isEmpty()) {
            throwGameTestException("Unexpected entity: " + type);
        }
    }
    public <T extends Comparable<T>> void expectBlockProperty(BlockPos relative, Property<T> property, T expected) {
        if (!getBlockState(relative).get(property).equals(expected)) throwGameTestException("Wrong property at " + relative);
    }
    public void forEachRelativePos(Consumer<BlockPos> consumer) {
        for (BlockPos pos : BlockPos.iterate(BlockPos.ORIGIN, new BlockPos(size - 1, 23, size - 1))) consumer.accept(pos);
    }
    public void runAtEveryTick(Runnable task) { everyTick.add(task); }
    public void runAtTick(long at, Runnable task) { scheduled.computeIfAbsent(at, key -> new ArrayList<>()).add(task); }
    public void complete() { completed = true; }
    public void throwGameTestException(String message) { throw new AssertionError(message); }
}
