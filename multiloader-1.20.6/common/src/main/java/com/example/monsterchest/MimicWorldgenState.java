package com.example.monsterchest;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

/** Tracks chunks that have already been processed by Mimic worldgen so reloads never duplicate chests. */
public class MimicWorldgenState extends SavedData {
    private static final String KEY = "monster_chest_worldgen";
    private static final Factory<MimicWorldgenState> FACTORY = new Factory<>(
            MimicWorldgenState::new,
            MimicWorldgenState::load,
            DataFixTypes.LEVEL
    );

    private final LongOpenHashSet processedChunks = new LongOpenHashSet();

    public static MimicWorldgenState get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, KEY);
    }

    public boolean isProcessed(ChunkPos pos) {
        return processedChunks.contains(pos.toLong());
    }

    public void markProcessed(ChunkPos pos) {
        if (processedChunks.add(pos.toLong())) {
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray("ProcessedChunks", processedChunks.toLongArray());
        return tag;
    }

    private static MimicWorldgenState load(CompoundTag tag, HolderLookup.Provider registries) {
        MimicWorldgenState state = new MimicWorldgenState();
        for (long chunkLong : tag.getLongArray("ProcessedChunks")) {
            state.processedChunks.add(chunkLong);
        }
        return state;
    }
}
