package com.example.monsterchest;

import com.example.monsterchest.platform.Services;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.function.Supplier;

public class MonsterChestCommon {
    public static Supplier<EntityType<MonsterChestEntity>> MIMIC;
    public static Supplier<Block> MONSTER_CHEST;
    public static Supplier<Item> MONSTER_CHEST_ITEM;
    public static Supplier<Item> MIMIC_TOOTH;
    public static Supplier<Item> MIMIC_FANG;
    public static Supplier<Item> MIMIC_SPAWN_EGG;

    public static void init() {
        MimicConfig.load();

        MIMIC = Services.PLATFORM.registerEntity("mimic", key ->
                EntityType.Builder.of(MonsterChestEntity::new, MobCategory.MONSTER)
                        .sized(0.9f, 1.45f)
                        .eyeHeight(0.85f)
                        .clientTrackingRange(8)
                        .updateInterval(2)
                        .build(key));

        MONSTER_CHEST = Services.PLATFORM.registerBlock("monster_chest", key ->
                new MonsterChestBlock(BlockBehaviour.Properties.of()
                        .strength(2.5f)
                        .ignitedByLava()
                        .noOcclusion()
                        .setId(key)));

        MONSTER_CHEST_ITEM = Services.PLATFORM.registerItem("monster_chest", key ->
                new BlockItem(MONSTER_CHEST.get(), new Item.Properties()
                        .useBlockDescriptionPrefix()
                        .setId(key)));

        MIMIC_TOOTH = Services.PLATFORM.registerItem("mimic_tooth", key ->
                new Item(new Item.Properties().setId(key)));

        MIMIC_FANG = Services.PLATFORM.registerMimicFang("mimic_fang");

        MIMIC_SPAWN_EGG = Services.PLATFORM.registerSpawnEgg("mimic_spawn_egg", MIMIC, 0x7E522C, 0xA8329E);

        Services.PLATFORM.registerEntityAttributes(MIMIC, MonsterChestEntity::createMimicAttributes);
        Services.PLATFORM.registerCreativeTabs(MONSTER_CHEST_ITEM, MIMIC_TOOTH, MIMIC_FANG, MIMIC_SPAWN_EGG);
        MimicWorldgen.register();

        Services.PLATFORM.registerCommands(dispatcher ->
                dispatcher.register(Commands.literal("monsterchest")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("reload").executes(ctx -> {
                            MimicConfig.load();
                            MimicConfig cfg = MimicConfig.get();
                            ctx.getSource().sendSuccess(() -> Component.literal(
                                    "[MonsterChest] Reloaded config (" + MimicConfig.getConfigPath().getFileName()
                                            + "): maxHP=" + cfg.mimicMaxHealth
                                            + ", bitePct=" + cfg.biteHealthFraction
                                            + ", flatDmg=" + cfg.biteFlatDamage
                                            + ", rareChance=" + cfg.rareDropChance), true);
                            return 1;
                        }))));
    }
}
