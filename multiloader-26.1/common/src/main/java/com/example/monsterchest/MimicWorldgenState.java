package com.example.monsterchest;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.List;

public class MimicWorldgenState extends SavedData {
    private static final Codec<MimicWorldgenState> CODEC = Codec.LONG.listOf()
            .fieldOf("processed_chunks")
            .xmap(MimicWorldgenState::fromList, MimicWorldgenState::toList)
            .codec();

    private static final SavedDataType<MimicWorldgenState> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Constants.MOD_ID, "monster_chest_worldgen"),
            MimicWorldgenState::new,
            CODEC,
            DataFixTypes.LEVEL
    );

    private final LongOpenHashSet processedChunks = new LongOpenHashSet();

    public MimicWorldgenState() {
    }

    private static MimicWorldgenState fromList(List<Long> list) {
        MimicWorldgenState state = new MimicWorldgenState();
        state.processedChunks.addAll(list);
        return state;
    }

    private List<Long> toList() {
        List<Long> list = new ArrayList<>(processedChunks.size());
        for (long l : processedChunks) {
            list.add(l);
        }
        return list;
    }

    public static MimicWorldgenState get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean isProcessed(ChunkPos pos) {
        return processedChunks.contains(pos.pack());
    }

    public void markProcessed(ChunkPos pos) {
        if (processedChunks.add(pos.pack())) {
            setDirty();
        }
    }
}
