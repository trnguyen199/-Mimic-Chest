package com.example.monsterchest.platform.services;

import com.example.monsterchest.MonsterChestEntity;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkAccess;

import java.nio.file.Path;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

public interface IPlatformHelper {
    String getPlatformName();
    boolean isModLoaded(String modId);
    boolean isDevelopmentEnvironment();
    Path getConfigDirectory();
    Supplier<Block> registerBlock(String name, Function<ResourceKey<Block>, Block> factory);
    Supplier<Item> registerItem(String name, Function<ResourceKey<Item>, Item> factory);
    Supplier<Item> registerMimicFang(String name);
    Supplier<Item> registerSpawnEgg(String name, Supplier<EntityType<MonsterChestEntity>> entityType, int primaryColor, int secondaryColor);
    <T extends Entity> Supplier<EntityType<T>> registerEntity(String name, Function<ResourceKey<EntityType<?>>, EntityType<T>> factory);
    <T extends LivingEntity> void registerEntityAttributes(Supplier<EntityType<T>> entityType, Supplier<AttributeSupplier.Builder> attributes);
    void registerCreativeTabs(Supplier<Item> chestItem, Supplier<Item> toothItem, Supplier<Item> fangItem, Supplier<Item> spawnEggItem);
    void registerChunkLoadListener(BiConsumer<ServerLevel, ChunkAccess> listener);
    void registerCommands(Consumer<CommandDispatcher<CommandSourceStack>> registrar);
}
