package com.kskeskin.backrooms.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Level 4: a hanging track sign, two blocks wide (left and right half), readable from both ends of the platform. It
 * always lies across the line (in the x-y plane), so it needs no facing.
 */
public class StationSignBlock extends Block {
	public static final BooleanProperty RIGHT = BooleanProperty.create("right");
	private static final VoxelShape SHAPE = Block.box(0, 4, 7, 16, 12, 9);

	public StationSignBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(RIGHT, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(RIGHT);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}
}
