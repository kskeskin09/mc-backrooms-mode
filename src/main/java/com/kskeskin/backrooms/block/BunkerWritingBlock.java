package com.kskeskin.backrooms.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Level 3: a piece of shelter wall with red painted writing (and paint drips) on its front face ({@code facing}).
 * {@code tile} picks the 16-pixel slice of one of the messages, see {@code Level3Layout.TEXTS}; the tiles after
 * {@code Level3WritingFrames.PLACED_TILES} are the frames of the writing scare (generated, tools/make_level3_writing.py).
 */
public class BunkerWritingBlock extends Block {
	public static final IntegerProperty TILE = IntegerProperty.create("tile", 0, com.kskeskin.backrooms.world.Level3WritingFrames.TILE_COUNT - 1);

	public BunkerWritingBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any()
				.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
				.setValue(TILE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(BlockStateProperties.HORIZONTAL_FACING, TILE);
	}
}
