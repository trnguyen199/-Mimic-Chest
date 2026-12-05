package com.example.monsterchest;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.PersistentState;

/** Tracks chunks that have already been processed by Mimic worldgen so reloads never duplicate chests. */
public class MimicWorldgenState extends PersistentState {
    private static final String KEY = "monster_chest_worldgen";
    private static final Type<MimicWorldgenState> TYPE = new Type<>(
            MimicWorldgenState::new,
            MimicWorldgenState::fromNbt,
            DataFixTypes.LEVEL
    );

    private final LongOpenHashSet processedChunks = new LongOpenHashSet();

    public static MimicWorldgenState get(ServerWorld world) {
        return world.getPersistentStateManager().getOrCreate(TYPE, KEY);
    }

    public boolean isProcessed(ChunkPos pos) {
        return processedChunks.contains(pos.toLong());
    }

    public void markProcessed(ChunkPos pos) {
        if (processedChunks.add(pos.toLong())) {
            markDirty();
        }
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup) {
        nbt.putLongArray("ProcessedChunks", processedChunks.toLongArray());
        return nbt;
    }

    private static MimicWorldgenState fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup) {
        MimicWorldgenState state = new MimicWorldgenState();
        for (long chunkLong : nbt.getLongArray("ProcessedChunks")) {
            state.processedChunks.add(chunkLong);
        }
        return state;
    }
}
