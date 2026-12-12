package com.kskeskin.backrooms.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Level 4: the round platform clock hanging under a roof beam, a face on both sides. Its model sits half in the block
 * to the west, so it hangs exactly over the middle of the 12-wide platform. The hands are stopped.
 */
public class StationClockBlock extends Block {
	private static final VoxelShape SHAPE = Block.box(0, 2, 7, 6, 14, 9);

	public StationClockBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}
}
