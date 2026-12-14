package com.kskeskin.backrooms.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Level 4 (Kerem): the 4-digit keypad beside an exit door, set into the wall. Right-click opens the keypad screen;
 * {@code light} 0 = dark, 1 = green (code accepted, stays), 2 = red (wrong code, blinks for a second).
 */
public class KeypadBlock extends Block {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 2);
	public static final int DARK = 0, GREEN = 1, RED = 2;

	public KeypadBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIGHT, DARK));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LIGHT);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
		if (level.isClientSide() || !(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
		if (player instanceof ServerPlayer sp) com.kskeskin.backrooms.event.Keypads.open(server, pos, sp);
		return InteractionResult.SUCCESS;
	}

	/** The red light goes out again. */
	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(LIGHT) == RED) level.setBlock(pos, state.setValue(LIGHT, DARK), 3);
	}
}
