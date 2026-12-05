package com.example.monsterchest;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityClassification;
import net.minecraft.entity.EntityType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

@Mod(MonsterChestMod.MOD_ID)
public class MonsterChestMod {
    public static final String MOD_ID = "monster_chest";
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITIES, MOD_ID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);

    public static final RegistryObject<EntityType<MonsterChestEntity>> MIMIC = ENTITIES.register("mimic",
            () -> EntityType.Builder.of(MonsterChestEntity::new, EntityClassification.MONSTER)
                    .sized(0.9f, 1.45f).clientTrackingRange(8).updateInterval(2).build(MOD_ID + ":mimic"));
    public static final RegistryObject<Block> MONSTER_CHEST = BLOCKS.register("monster_chest",
            () -> new MonsterChestBlock(AbstractBlock.Properties.of(Material.WOOD).strength(2.5f).noOcclusion()));
    public static final RegistryObject<Item> MONSTER_CHEST_ITEM = ITEMS.register("monster_chest",
            () -> new BlockItem(MONSTER_CHEST.get(), new Item.Properties()));

    public MonsterChestMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener(this::createAttributes);
    }

    private void createAttributes(EntityAttributeCreationEvent event) {
        event.put(MIMIC.get(), MonsterChestEntity.createMimicAttributes().build());
    }
}
