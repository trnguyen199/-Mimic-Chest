package com.example.monsterchest;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class MonsterChestMod implements ModInitializer {
    public static final String MOD_ID = "monster_chest";

    public static final EntityType<MonsterChestEntity> MIMIC = Registry.register(
            Registries.ENTITY_TYPE,
            id("mimic"),
            EntityType.Builder.create(MonsterChestEntity::new, SpawnGroup.MONSTER)
                    .dimensions(0.9f, 1.45f)
                    .eyeHeight(0.85f)
                    .maxTrackingRange(8)
                    .trackingTickInterval(2)
                    .build(MOD_ID + ":mimic")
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

    public static final Item MIMIC_TOOTH = Registry.register(
            Registries.ITEM,
            id("mimic_tooth"),
            new Item(new Item.Settings())
    );

    public static final Item MIMIC_FANG = Registry.register(
            Registries.ITEM,
            id("mimic_fang"),
            new MimicFangItem(new Item.Settings())
    );

    public static final Item MIMIC_SHIELD = Registry.register(
            Registries.ITEM,
            id("mimic_shield"),
            new MimicShieldItem(new Item.Settings().maxDamage(384))
    );

    public static final Item MIMIC_CHARM = Registry.register(
            Registries.ITEM,
            id("mimic_charm"),
            new MimicCharmItem(new Item.Settings().maxCount(1))
    );

    public static final Item MIMIC_SPAWN_EGG = Registry.register(
            Registries.ITEM,
            id("mimic_spawn_egg"),
            new SpawnEggItem(MIMIC, 0x7E522C, 0xA8329E, new Item.Settings())
    );

    public static final RegistryKey<ItemGroup> MONSTER_CHEST_TAB = RegistryKey.of(
            RegistryKeys.ITEM_GROUP, id("monster_chest"));

    @Override
    public void onInitialize() {
        MimicConfig.load();
        FabricDefaultAttributeRegistry.register(MIMIC, MonsterChestEntity.createMimicAttributes());
        MimicWorldgen.register();
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof PlayerEntity player
                    && player.isBlocking()
                    && player.getActiveItem().isOf(MIMIC_SHIELD)
                    && source.getAttacker() instanceof LivingEntity attacker) {
                MimicShieldItem.onBlockedAttack(player, attacker);
            }
            return true;
        });

        Registry.register(Registries.ITEM_GROUP, MONSTER_CHEST_TAB, FabricItemGroup.builder()
                .displayName(Text.translatable("itemGroup.monster_chest.monster_chest"))
                .icon(() -> new ItemStack(MONSTER_CHEST_ITEM))
                .entries((ctx, entries) -> {
                    entries.add(MONSTER_CHEST_ITEM);
                    entries.add(MIMIC_TOOTH);
                    entries.add(MIMIC_FANG);
                    entries.add(MIMIC_SHIELD);
                    entries.add(MIMIC_CHARM);
                    entries.add(MIMIC_SPAWN_EGG);
                })
                .build());

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FUNCTIONAL).register(entries -> entries.add(MONSTER_CHEST_ITEM));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.REDSTONE).register(entries -> entries.add(MONSTER_CHEST_ITEM));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(entries -> entries.add(MIMIC_TOOTH));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> entries.add(MIMIC_FANG));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.SPAWN_EGGS).register(entries -> entries.add(MIMIC_SPAWN_EGG));

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(CommandManager.literal("monsterchest")
                        .requires(source -> source.hasPermissionLevel(2))
                        .then(CommandManager.literal("reload").executes(ctx -> {
                            MimicConfig.load();
                            MimicConfig cfg = MimicConfig.get();
                            ctx.getSource().sendFeedback(() -> Text.literal(
                                    "[MonsterChest] Reloaded config (" + MimicConfig.getConfigPath().getFileName()
                                            + "): maxHP=" + cfg.mimicMaxHealth
                                            + ", bitePct=" + cfg.biteHealthFraction
                                            + ", flatDmg=" + cfg.biteFlatDamage
                                            + ", rareChance=" + cfg.rareDropChance), true);
                            return 1;
                        }))));
    }

    private static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }
}
