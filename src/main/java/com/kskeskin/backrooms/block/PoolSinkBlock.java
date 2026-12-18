package com.kskeskin.backrooms.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class PoolSinkBlock extends Block {
	/** The mirrored sink behind a washroom mirror: the wall face (towards the real room) on its back. */
	public static final net.minecraft.world.level.block.state.properties.BooleanProperty BACKED =
			net.minecraft.world.level.block.state.properties.BooleanProperty.create("backed");

	public PoolSinkBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).setValue(BACKED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(BlockStateProperties.HORIZONTAL_FACING, BACKED);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(BACKED) ? Block.box(0, 0, 0, 16, 16, 16) : Block.box(0, 0, 0, 16, 13, 16);
	}
}
