package com.kskeskin.backrooms.block;

import java.util.EnumMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Level 5: the caged bulkhead lamp on the tunnel walls (Kerem's photo): an oval black base on the wall, ribbed glass,
 * a black cage over it. {@code facing} = the way it looks, away from the wall. Dim light; the reddish colour comes from
 * the dimension's block light tint. Nothing to bump into (no collision).
 */
public class MetroLampBlock extends Block {
	private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

	static {
		// facing north: the wall is to the south (z = 16)
		SHAPES.put(Direction.NORTH, Block.box(3, 4, 9, 13, 10, 16));
		SHAPES.put(Direction.SOUTH, Block.box(3, 4, 0, 13, 10, 7));
		SHAPES.put(Direction.WEST, Block.box(9, 4, 3, 16, 10, 13));
		SHAPES.put(Direction.EAST, Block.box(0, 4, 3, 7, 10, 13));
	}

	public MetroLampBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(BlockStateProperties.HORIZONTAL_FACING);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(BlockStateProperties.HORIZONTAL_FACING));
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}
}
