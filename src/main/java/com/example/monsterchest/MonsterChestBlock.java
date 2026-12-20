package com.example.monsterchest;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.util.hit.BlockHitResult;

import java.util.ArrayList;
import java.util.List;

public class MonsterChestBlock extends Block {
    public static final DirectionProperty FACING = Properties.HORIZONTAL_FACING;
    private static final int AWAKEN_RADIUS = 10;
    private static final VoxelShape SHAPE = Block.createCuboidShape(1, 0, 1, 15, 14, 15);

    public MonsterChestBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH));
    }

    @Override
    public ActionResult onUse(
            BlockState state,
            World world,
            BlockPos pos,
            PlayerEntity player,
            BlockHitResult hit
    ) {
        if (world.isClient) {
            return ActionResult.SUCCESS;
        }

        MonsterChestEntity first = awaken(world, pos, player);
        if (first == null) {
            return ActionResult.FAIL;
        }
        List<MonsterChestEntity> awakened = new ArrayList<>();
        awakened.add(first);

        // Only the clicked chest is the center: nearby awakenings do not cascade further.
        for (BlockPos nearby : BlockPos.iterate(pos.add(-AWAKEN_RADIUS, -AWAKEN_RADIUS, -AWAKEN_RADIUS),
                pos.add(AWAKEN_RADIUS, AWAKEN_RADIUS, AWAKEN_RADIUS))) {
            if (!nearby.equals(pos) && nearby.getSquaredDistance(pos) <= AWAKEN_RADIUS * AWAKEN_RADIUS
                    && world.isChunkLoaded(nearby)) {
                MonsterChestEntity mimic = awaken(world, nearby, player);
                if (mimic != null) {
                    awakened.add(mimic);
                }
            }
        }
        // Clear the whole group before calculating paths, so dormant neighbors do not obstruct them.
        if (!player.isCreative() && !player.isSpectator()) {
            for (MonsterChestEntity mimic : awakened) {
                mimic.startPursuit();
            }
        }
        return ActionResult.SUCCESS;
    }

    private static MonsterChestEntity awaken(World world, BlockPos pos, PlayerEntity player) {
        BlockState state = world.getBlockState(pos);
        if (!(state.getBlock() instanceof MonsterChestBlock)) {
            return null;
        }
        MonsterChestEntity monster = MonsterChestMod.MIMIC.create(world);
        if (monster == null) {
            return null;
        }

        float yaw = state.get(FACING).asRotation();
        monster.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
        monster.setBodyYaw(yaw);
        monster.setHeadYaw(yaw);
        monster.setHome(pos, state.get(FACING));
        monster.setPersistent();
        if (!player.isCreative() && !player.isSpectator()) {
            monster.lockTarget(player);
        }
        if (!world.spawnEntity(monster)) {
            return null;
        }
        world.removeBlock(pos, false);
        world.playSound(null, pos, SoundEvents.BLOCK_CHEST_OPEN, SoundCategory.HOSTILE, 1.0f, 0.65f);
        return monster;
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite());
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected BlockState rotate(BlockState state, BlockRotation rotation) {
        return state.with(FACING, rotation.rotate(state.get(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, BlockMirror mirror) {
        return state.rotate(mirror.getRotation(state.get(FACING)));
    }

    @Override
    public MutableText getName() {
        // Disguise placed block name as vanilla "Chest" so Jade/WTHIT/F3 do not spoil the ambush.
        return Text.translatable("block.minecraft.chest");
    }

    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        if (!MimicConfig.get().enableAmbientHints) {
            return;
        }
        if (random.nextFloat() < 0.22f) {
            double x = pos.getX() + 0.25 + random.nextDouble() * 0.5;
            double y = pos.getY() + 0.88 + random.nextDouble() * 0.12;
            double z = pos.getZ() + 0.25 + random.nextDouble() * 0.5;
            world.addParticle(ParticleTypes.WITCH, x, y, z, 0.0, 0.02, 0.0);
        }
        if (random.nextFloat() < 0.06f) {
            world.playSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    SoundEvents.BLOCK_CHEST_LOCKED, SoundCategory.BLOCKS,
                    0.14f, 0.65f + random.nextFloat() * 0.15f, false);
        }
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPE;
    }
}
