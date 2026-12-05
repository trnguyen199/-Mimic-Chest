package com.example.monsterchest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

public class MonsterChestBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final int AWAKEN_RADIUS = 10;
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);

    public MonsterChestBlock(Properties settings) {
        super(settings);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public InteractionResult useWithoutItem(
            BlockState state,
            Level world,
            BlockPos pos,
            Player player,
            BlockHitResult hit
    ) {
        if (world.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        MonsterChestEntity first = awaken(world, pos, player);
        if (first == null) {
            return InteractionResult.FAIL;
        }
        List<MonsterChestEntity> awakened = new ArrayList<>();
        awakened.add(first);

        // Only the clicked chest is the center: nearby awakenings do not cascade further.
        for (BlockPos nearby : BlockPos.betweenClosed(pos.offset(-AWAKEN_RADIUS, -AWAKEN_RADIUS, -AWAKEN_RADIUS),
                pos.offset(AWAKEN_RADIUS, AWAKEN_RADIUS, AWAKEN_RADIUS))) {
            if (!nearby.equals(pos) && nearby.distSqr(pos) <= AWAKEN_RADIUS * AWAKEN_RADIUS
                    && world.hasChunkAt(nearby)) {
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
        return InteractionResult.SUCCESS;
    }

    private static MonsterChestEntity awaken(Level world, BlockPos pos, Player player) {
        BlockState state = world.getBlockState(pos);
        if (!(state.getBlock() instanceof MonsterChestBlock)) {
            return null;
        }
        MonsterChestEntity monster = MonsterChestCommon.MIMIC.get().create(world, EntitySpawnReason.TRIGGERED);
        if (monster == null) {
            return null;
        }

        float yaw = state.getValue(FACING).toYRot();
        monster.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
        monster.setYBodyRot(yaw);
        monster.setYHeadRot(yaw);
        monster.setHome(pos, state.getValue(FACING));
        monster.setPersistenceRequired();
        if (!player.isCreative() && !player.isSpectator()) {
            monster.lockTarget(player);
        }
        if (!world.addFreshEntity(monster)) {
            return null;
        }
        world.removeBlock(pos, false);
        world.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.HOSTILE, 1.0f, 0.65f);
        return monster;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
