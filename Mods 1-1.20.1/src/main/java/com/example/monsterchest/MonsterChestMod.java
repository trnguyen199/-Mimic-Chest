package com.example.monsterchest;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class MonsterChestMod implements ModInitializer {
    public static final String MOD_ID = "monster_chest";

    public static final EntityType<MonsterChestEntity> MIMIC = Registry.register(
            Registries.ENTITY_TYPE,
            id("mimic"),
            FabricEntityTypeBuilder.create(SpawnGroup.MONSTER, MonsterChestEntity::new)
                    .dimensions(EntityDimensions.changing(0.9f, 1.45f))
                    .trackRangeChunks(8)
                    .trackedUpdateRate(2)
                    .build()
    );

    public static final Block MONSTER_CHEST = Registry.register(
            Registries.BLOCK,
            id("monster_chest"),
            new MonsterChestBlock(AbstractBlock.Settings.create().strength(2.5f).burnable().nonOpaque())
    );

    public static final Item MONSTER_CHEST_ITEM = Registry.register(
            Registries.ITEM,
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
