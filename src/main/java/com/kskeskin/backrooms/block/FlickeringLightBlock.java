package com.kskeskin.backrooms.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

import com.kskeskin.backrooms.ModBlocks;
import com.kskeskin.backrooms.ModSounds;

/**
 * A fluorescent tube in the middle of a flicker burst: a few quick off/on blinks with the classic
 * buzz-click. Ordinary lamps become this for one burst and then turn back into plain tubes; the lamp in
 * front of an exit door is a permanent (nervous) one. Driven by FlickerDriver.
 */
public class FlickeringLightBlock extends Block {
	public static final BooleanProperty LIT = BooleanProperty.create("lit");
	/** Remaining blinks of the current flicker burst. */
	public static final IntegerProperty FLICKER = IntegerProperty.create("flicker", 0, 7);

	/** Lamps next to an exit door are "nervous": they flicker about three times as often. */
	private final boolean nervous;

	public FlickeringLightBlock(Properties properties) {
		this(properties, false);
	}

	public FlickeringLightBlock(Properties properties, boolean nervous) {
		super(properties);
		this.nervous = nervous;
		registerDefaultState(stateDefinition.any().setValue(LIT, true).setValue(FLICKER, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT, FLICKER);
	}

	/** Lamps next to exit doors flicker more often (see FlickerDriver). */
	public boolean isNervous() {
		return nervous;
	}

	/** Starts a burst of 2-6 quick blinks (called by FlickerDriver when a player is near). */
	public void startFlicker(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(FLICKER) > 0 || !state.getValue(LIT)) return;
		int blinks = 2 + random.nextInt(5);
		level.setBlockAndUpdate(pos, state.setValue(LIT, false).setValue(FLICKER, blinks));
		sound(level, pos, false, random);
		level.scheduleTick(pos, this, 1 + random.nextInt(3));
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		int left = state.getValue(FLICKER);
		if (left <= 0) {
			if (!state.getValue(LIT)) {
				level.setBlockAndUpdate(pos, state.setValue(LIT, true));
				sound(level, pos, true, random);
			}
			// an ordinary lamp that was picked for one burst goes back to being a plain tube
			if (!nervous) level.setBlockAndUpdate(pos, ModBlocks.FLUORESCENT_LIGHT.defaultBlockState());
			return;
		}
		boolean lit = !state.getValue(LIT);
		// the last step always turns it back on
		if (left == 1) lit = true;
		level.setBlockAndUpdate(pos, state.setValue(LIT, lit).setValue(FLICKER, left - 1));
		// every on/off gets its own sound in the same tick as the light change, so they stay in sync
		if (lit != state.getValue(LIT)) sound(level, pos, lit, random);
		level.scheduleTick(pos, this, lit ? 1 + random.nextInt(4) : 1 + random.nextInt(2));
	}

	private static void sound(ServerLevel level, BlockPos pos, boolean on, RandomSource random) {
		level.playSound(null, pos, on ? ModSounds.LIGHT_FLICKER_ON : ModSounds.LIGHT_FLICKER_OFF, SoundSource.BLOCKS,
				on ? 0.7F : 0.5F, 0.92F + random.nextFloat() * 0.16F);
	}
}
