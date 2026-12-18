package com.kskeskin.backrooms.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * A washroom mirror in the pool levels (Level 6/7), Kerem 2026-12-18: a real mirror. The block is only a sheet of
 * glass on its front face ({@code facing}, the room side); behind it the world generator built the changing room
 * mirrored (PoolLayout) and the client draws the players and the scare figure there (client Mirrors). {@code half}
 * (BOTTOM / TOP row of the 2 high glass) and {@code edge} (0, 1 = the viewer's left end, 2 = the right end) only pick
 * where the thin frame is drawn.
 */
public class MirrorBlock extends Block {
	public static final EnumProperty<SlabType> HALF = EnumProperty.create("half", SlabType.class, SlabType.BOTTOM, SlabType.TOP);
	public static final IntegerProperty EDGE = IntegerProperty.create("edge", 0, 2);

	public MirrorBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
				.setValue(HALF, SlabType.BOTTOM).setValue(EDGE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(BlockStateProperties.HORIZONTAL_FACING, HALF, EDGE);
	}
}
