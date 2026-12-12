package com.kskeskin.backrooms.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Level 1 ceiling light with a motion sensor: dark until someone comes close (see MotionLightDriver). */
public class MotionLightBlock extends Block {
	public static final BooleanProperty LIT = BooleanProperty.create("lit");

	public MotionLightBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(LIT, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT);
	}
}
