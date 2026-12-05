package com.example.monsterchest;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Material;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.util.registry.Registry;
import net.minecraft.util.Identifier;

public class MonsterChestMod implements ModInitializer {
    public static final String MOD_ID = "monster_chest";

    public static final EntityType<MonsterChestEntity> MIMIC = Registry.register(
            Registry.ENTITY_TYPE,
            id("mimic"),
            EntityType.Builder.create(MonsterChestEntity::new, SpawnGroup.MONSTER)
                    .setDimensions(0.9f, 1.45f)
                    .maxTrackingRange(8)
                    .trackingTickInterval(2)
                    .build(MOD_ID + ":mimic")
    );

    public static final Block MONSTER_CHEST = Registry.register(
            Registry.BLOCK,
            id("monster_chest"),
            new MonsterChestBlock(AbstractBlock.Settings.of(Material.WOOD).strength(2.5f).nonOpaque())
    );

    public static final Item MONSTER_CHEST_ITEM = Registry.register(
            Registry.ITEM,
            id("monster_chest"),
            new BlockItem(MONSTER_CHEST, new Item.Settings())
    );

    @Override
    public void onInitialize() {
        FabricDefaultAttributeRegistry.register(MIMIC, MonsterChestEntity.createMimicAttributes());
    }

    private static Identifier id(String path) {
        return new Identifier(MOD_ID, path);
    }
}
