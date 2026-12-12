package com.kskeskin.backrooms.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Level 3 ceiling tube. A fitting is three tubes across the tunnel; only the middle one gives light (the others just
 * glow). All of them go dark together in a power cut (see Level3).
 */
public class BunkerLightBlock extends Block {
	public static final BooleanProperty LIT = BooleanProperty.create("lit");

	public BunkerLightBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(LIT, true));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT);
	}
}
