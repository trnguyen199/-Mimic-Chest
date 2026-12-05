package com.example.monsterchest;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItemUseContext;
import net.minecraft.state.DirectionProperty;
import net.minecraft.state.StateContainer;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;

public class MonsterChestBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final int AWAKEN_RADIUS = 10;
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);

    public MonsterChestBlock(Properties settings) {
        super(settings);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH));
    }

    @Override
    @SuppressWarnings("deprecation")
    public ActionResultType use(
            BlockState state,
            World world,
            BlockPos pos,
            PlayerEntity player,
            Hand hand,
            BlockRayTraceResult hit
    ) {
        if (world.isClientSide) {
            return ActionResultType.SUCCESS;
        }

        MonsterChestEntity first = awaken(world, pos, player);
        if (first == null) {
            return ActionResultType.FAIL;
        }
        List<MonsterChestEntity> awakened = new ArrayList<>();
        awakened.add(first);

        // Only the clicked chest is the center: nearby awakenings do not cascade further.
        for (BlockPos nearby : BlockPos.betweenClosed(pos.offset(-AWAKEN_RADIUS, -AWAKEN_RADIUS, -AWAKEN_RADIUS),
                pos.offset(AWAKEN_RADIUS, AWAKEN_RADIUS, AWAKEN_RADIUS))) {
            if (!nearby.equals(pos) && nearby.distSqr(pos.getX(), pos.getY(), pos.getZ(), false)
                    <= AWAKEN_RADIUS * AWAKEN_RADIUS && world.isLoaded(nearby)) {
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
        return ActionResultType.SUCCESS;
    }

    private static MonsterChestEntity awaken(World world, BlockPos pos, PlayerEntity player) {
        BlockState state = world.getBlockState(pos);
        if (!(state.getBlock() instanceof MonsterChestBlock)) {
            return null;
        }
        MonsterChestEntity monster = MonsterChestMod.MIMIC.get().create(world);
        if (monster == null) {
            return null;
        }

        float yaw = state.getValue(FACING).toYRot();
        monster.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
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
        world.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundCategory.HOSTILE, 1.0f, 0.65f);
        return monster;
    }

    @Override
    public BlockState getStateForPlacement(BlockItemUseContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateContainer.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, IBlockReader world, BlockPos pos, ISelectionContext context) {
        return SHAPE;
    }
}
