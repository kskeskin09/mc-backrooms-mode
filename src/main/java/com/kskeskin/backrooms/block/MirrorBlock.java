package com.kskeskin.backrooms.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * A washroom mirror in the pool levels (Level 7/8): a tile wall block with the mirror on its front face
 * ({@code facing}). {@code figure}: 0 = just the room, 1 = a figure in a white coat standing behind you (Level 7),
 * 2 = the same figure, its clothes soaked in blood (Level 8). Only ever set on the client, for a moment (scare).
 */
public class MirrorBlock extends Block {
	public static final IntegerProperty FIGURE = IntegerProperty.create("figure", 0, 2);

	public MirrorBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).setValue(FIGURE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(BlockStateProperties.HORIZONTAL_FACING, FIGURE);
	}
}
