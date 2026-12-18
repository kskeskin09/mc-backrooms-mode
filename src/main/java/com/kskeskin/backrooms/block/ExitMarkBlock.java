package com.kskeskin.backrooms.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Wallpaper around a Level 0 exit with red spray paint on its front face ({@code facing}): arrows pointing at the exit
 * and the pieces of the red ring around it (open at the bottom, where the floor is). Textures: tools/make_exit_marks.py.
 */
public class ExitMarkBlock extends Block {
	public static final int ARROW_RIGHT = 0, ARROW_LEFT = 1, ARROW_DOWN = 2, ARROW_DOWN_RIGHT = 3, ARROW_DOWN_LEFT = 4;
	public static final int CIRCLE_TOP_LEFT = 5, CIRCLE_TOP = 6, CIRCLE_TOP_RIGHT = 7, CIRCLE_LEFT = 8, CIRCLE_RIGHT = 9,
			CIRCLE_BOTTOM_LEFT = 10, CIRCLE_BOTTOM_RIGHT = 11;
	public static final IntegerProperty PART = IntegerProperty.create("part", 0, 11);

	public ExitMarkBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).setValue(PART, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(BlockStateProperties.HORIZONTAL_FACING, PART);
	}
}
