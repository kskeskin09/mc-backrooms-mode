package com.kskeskin.backrooms.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Level 4 (Kerem): the platform clock hanging in front of the stairs of an overpass with an exit. Same look as the
 * other platform clocks, but centred on its block and stopped at {@code time} (5-minute steps: 0 = 00:00 .. 143 =
 * 11:55). That time is the code of the exit door's keypad.
 */
public class CodeClockBlock extends Block {
	public static final IntegerProperty TIME = IntegerProperty.create("time", 0, 143);
	private static final VoxelShape SHAPE = Block.box(2, 2, 7, 14, 14, 9);

	public CodeClockBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(TIME, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(TIME);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}
}
