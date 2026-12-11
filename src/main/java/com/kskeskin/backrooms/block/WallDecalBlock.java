package com.kskeskin.backrooms.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Wallpaper with something spray painted on its front face ({@code facing}).
 * {@code part} selects the picture: 0 = arrow right, 1 = arrow left, 2..5 = the four pieces of "STAY TOGETHER".
 */
public class WallDecalBlock extends Block {
	public static final IntegerProperty PART = IntegerProperty.create("part", 0, 5);
	public static final int ARROW_RIGHT = 0;
	public static final int ARROW_LEFT = 1;
	public static final int TEXT_FIRST = 2;

	public WallDecalBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any()
				.setValue(BlockStateProperties.HORIZONTAL_FACING, net.minecraft.core.Direction.NORTH)
				.setValue(PART, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(BlockStateProperties.HORIZONTAL_FACING, PART);
	}
}
