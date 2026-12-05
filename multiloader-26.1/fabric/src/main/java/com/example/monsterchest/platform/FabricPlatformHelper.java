package com.example.monsterchest.platform;

import com.example.monsterchest.Constants;
import com.example.monsterchest.MimicFangItem;
import com.example.monsterchest.MonsterChestEntity;
import com.example.monsterchest.platform.services.IPlatformHelper;
import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkAccess;

import java.nio.file.Path;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

public class FabricPlatformHelper implements IPlatformHelper {
    @Override
    public String getPlatformName() { return "Fabric"; }

    @Override
    public boolean isModLoaded(String modId) { return FabricLoader.getInstance().isModLoaded(modId); }

    @Override
    public boolean isDevelopmentEnvironment() { return FabricLoader.getInstance().isDevelopmentEnvironment(); }

    @Override
    public Path getConfigDirectory() { return FabricLoader.getInstance().getConfigDir(); }

    @Override
    public Supplier<Block> registerBlock(String name, Function<ResourceKey<Block>, Block> factory) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(Constants.MOD_ID, name));
        Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(key));
        return () -> block;
    }

    @Override
    public Supplier<Item> registerItem(String name, Function<ResourceKey<Item>, Item> factory) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Constants.MOD_ID, name));
        Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(key));
        return () -> item;
    }

    @Override
    public Supplier<Item> registerMimicFang(String name) {
        return registerItem(name, MimicFangItem::new);
    }

    @Override
    public Supplier<Item> registerSpawnEgg(String name, Supplier<EntityType<MonsterChestEntity>> entityType, int primaryColor, int secondaryColor) {
        return registerItem(name, key -> new SpawnEggItem(new Item.Properties().spawnEgg(entityType.get()).setId(key)));
    }

    @Override
    public <T extends Entity> Supplier<EntityType<T>> registerEntity(
            String name, Function<ResourceKey<EntityType<?>>, EntityType<T>> factory) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Constants.MOD_ID, name));
        EntityType<T> type = Registry.register(BuiltInRegistries.ENTITY_TYPE, key, factory.apply(key));
        return () -> type;
    }

    @Override
    public <T extends LivingEntity> void registerEntityAttributes(
            Supplier<EntityType<T>> entityType,
            Supplier<AttributeSupplier.Builder> attributes) {
        FabricDefaultAttributeRegistry.register(entityType.get(), attributes.get());
    }

    @Override
    public void registerCreativeTabs(
            Supplier<Item> chestItem, Supplier<Item> toothItem, Supplier<Item> fangItem, Supplier<Item> spawnEggItem) {
        ResourceKey<CreativeModeTab> tabKey = ResourceKey.create(
                Registries.CREATIVE_MODE_TAB, Identifier.fromNamespaceAndPath(Constants.MOD_ID, "monster_chest"));
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, tabKey, FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.monster_chest.monster_chest"))
                .icon(() -> new ItemStack(chestItem.get()))
                .displayItems((params, output) -> {
                    output.accept(chestItem.get());
                    output.accept(toothItem.get());
                    output.accept(fangItem.get());
                    output.accept(spawnEggItem.get());
                })
                .build());

        CreativeModeTabEvents.modifyOutputEvent(tab("functional_blocks")).register(e -> e.accept(chestItem.get()));
        CreativeModeTabEvents.modifyOutputEvent(tab("redstone_blocks")).register(e -> e.accept(chestItem.get()));
        CreativeModeTabEvents.modifyOutputEvent(tab("ingredients")).register(e -> e.accept(toothItem.get()));
        CreativeModeTabEvents.modifyOutputEvent(tab("combat")).register(e -> e.accept(fangItem.get()));
        CreativeModeTabEvents.modifyOutputEvent(tab("spawn_eggs")).register(e -> e.accept(spawnEggItem.get()));
    }

    private static ResourceKey<CreativeModeTab> tab(String path) {
        return ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace(path));
    }

    @Override
    public void registerChunkLoadListener(BiConsumer<ServerLevel, ChunkAccess> listener) {
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, isNewChunk) -> listener.accept(level, chunk));
    }

    @Override
    public void registerCommands(Consumer<CommandDispatcher<CommandSourceStack>> registrar) {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> registrar.accept(dispatcher));
    }
}
