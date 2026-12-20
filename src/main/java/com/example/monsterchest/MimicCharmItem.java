package com.example.monsterchest;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;

import java.util.List;

/** Talismans that softly chime when a disguised or active Mimic is within 10 blocks. */
public class MimicCharmItem extends Item {
    private static final int SENSE_RADIUS = 10;
    private static final int COOLDOWN_TICKS = 60;

    public MimicCharmItem(Settings settings) {
        super(settings);
    }

    @Override
    public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
        if (world.isClient || !(entity instanceof PlayerEntity player)) {
            return;
        }
        if (player.age % COOLDOWN_TICKS != 0) {
            return;
        }
        if (hasNearbyMimic(world, player.getBlockPos())) {
            world.playSound(null, player.getBlockPos(),
                    SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.55f, 0.75f);
        }
    }

    private static boolean hasNearbyMimic(World world, BlockPos center) {
        if (!world.getEntitiesByClass(MonsterChestEntity.class,
                new Box(center).expand(SENSE_RADIUS), Entity::isAlive).isEmpty()) {
            return true;
        }
        for (BlockPos pos : BlockPos.iterate(
                center.add(-SENSE_RADIUS, -4, -SENSE_RADIUS),
                center.add(SENSE_RADIUS, 4, SENSE_RADIUS))) {
            if (world.getBlockState(pos).isOf(MonsterChestMod.MONSTER_CHEST)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("item.monster_chest.mimic_charm.tooltip").formatted(Formatting.DARK_PURPLE));
        super.appendTooltip(stack, context, tooltip, type);
    }
}
