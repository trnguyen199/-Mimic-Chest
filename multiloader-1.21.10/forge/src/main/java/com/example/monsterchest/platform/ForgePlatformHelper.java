package com.example.monsterchest.platform;

import com.example.monsterchest.Constants;
import com.example.monsterchest.MimicFangItem;
import com.example.monsterchest.MonsterChestEntity;
import com.example.monsterchest.platform.services.IPlatformHelper;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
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
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

public class ForgePlatformHelper implements IPlatformHelper {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Constants.MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Constants.MOD_ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Constants.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Constants.MOD_ID);
    private static final List<AttributeRegistration<?>> ATTRIBUTES = new ArrayList<>();
    private static final List<TabAddition> VANILLA_TABS = new ArrayList<>();

    public static void registerAll(BusGroup modBusGroup) {
        ENTITIES.register(modBusGroup);
        BLOCKS.register(modBusGroup);
        ITEMS.register(modBusGroup);
        TABS.register(modBusGroup);
        EntityAttributeCreationEvent.getBus(modBusGroup).addListener(ForgePlatformHelper::onEntityAttributes);
        BuildCreativeModeTabContentsEvent.getBus(modBusGroup).addListener(ForgePlatformHelper::onBuildCreativeTabs);
    }

    private static void onEntityAttributes(EntityAttributeCreationEvent event) {
        for (AttributeRegistration<?> reg : ATTRIBUTES) reg.register(event);
    }

    private static void onBuildCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        for (TabAddition add : VANILLA_TABS) {
            if (event.getTabKey().equals(add.tabKey())) event.accept(add.item().get());
        }
    }

    @Override public String getPlatformName() { return "Forge"; }
    @Override public boolean isModLoaded(String modId) { return ModList.get().isLoaded(modId); }
    @Override public boolean isDevelopmentEnvironment() { return !FMLLoader.isProduction(); }
    @Override public Path getConfigDirectory() { return FMLPaths.CONFIGDIR.get(); }

    @Override
    public Supplier<Block> registerBlock(String name, Function<ResourceKey<Block>, Block> factory) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, name));
        return BLOCKS.register(name, () -> factory.apply(key));
    }

    @Override
    public Supplier<Item> registerItem(String name, Function<ResourceKey<Item>, Item> factory) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, name));
        return ITEMS.register(name, () -> factory.apply(key));
    }

    @Override
    public Supplier<Item> registerMimicFang(String name) {
        return registerItem(name, MimicFangItem::new);
    }

    @Override
    public Supplier<Item> registerSpawnEgg(String name, Supplier<EntityType<MonsterChestEntity>> entityType, int p, int s) {
        return registerItem(name, key -> new SpawnEggItem(new Item.Properties().spawnEgg(entityType.get()).setId(key)));
    }

    @Override
    public <T extends Entity> Supplier<EntityType<T>> registerEntity(
            String name, Function<ResourceKey<EntityType<?>>, EntityType<T>> factory) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, name));
        return ENTITIES.register(name, () -> factory.apply(key));
    }

    @Override
    public <T extends LivingEntity> void registerEntityAttributes(
            Supplier<EntityType<T>> entityType, Supplier<AttributeSupplier.Builder> attributes) {
        ATTRIBUTES.add(new AttributeRegistration<>(entityType, attributes));
    }

    @Override
    public void registerCreativeTabs(Supplier<Item> chestItem, Supplier<Item> toothItem, Supplier<Item> fangItem, Supplier<Item> spawnEggItem) {
        TABS.register("monster_chest", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.monster_chest.monster_chest"))
                .icon(() -> new ItemStack(chestItem.get()))
                .displayItems((params, output) -> {
                    output.accept(chestItem.get());
                    output.accept(toothItem.get());
                    output.accept(fangItem.get());
                    output.accept(spawnEggItem.get());
                }).build());
        VANILLA_TABS.add(new TabAddition(tab("functional_blocks"), chestItem));
        VANILLA_TABS.add(new TabAddition(tab("redstone_blocks"), chestItem));
        VANILLA_TABS.add(new TabAddition(tab("ingredients"), toothItem));
        VANILLA_TABS.add(new TabAddition(tab("combat"), fangItem));
        VANILLA_TABS.add(new TabAddition(tab("spawn_eggs"), spawnEggItem));
    }

    private static ResourceKey<CreativeModeTab> tab(String path) {
        return ResourceKey.create(Registries.CREATIVE_MODE_TAB, ResourceLocation.withDefaultNamespace(path));
    }

    @Override
    public void registerChunkLoadListener(BiConsumer<ServerLevel, ChunkAccess> listener) {
        ChunkEvent.Load.BUS.addListener((ChunkEvent.Load event) -> {
            if (event.getLevel() instanceof ServerLevel sl) listener.accept(sl, event.getChunk());
        });
    }

    @Override
    public void registerCommands(Consumer<CommandDispatcher<CommandSourceStack>> registrar) {
        RegisterCommandsEvent.BUS.addListener((RegisterCommandsEvent event) -> registrar.accept(event.getDispatcher()));
    }

    private record TabAddition(ResourceKey<CreativeModeTab> tabKey, Supplier<Item> item) {}
    private record AttributeRegistration<T extends LivingEntity>(Supplier<EntityType<T>> entityType, Supplier<AttributeSupplier.Builder> attributes) {
        void register(EntityAttributeCreationEvent event) { event.put(entityType.get(), attributes.get().build()); }
    }
}
