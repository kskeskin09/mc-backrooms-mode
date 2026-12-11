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

import com.kskeskin.backrooms.ModSounds;

/**
 * A tired fluorescent tube (about 1 in 30 lights). Mostly on, but now and then (on random ticks)
 * it stutters: a few quick off/on blinks with the classic buzz-click.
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

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(FLICKER) > 0 || (!nervous && random.nextInt(2) != 0)) return;
		int blinks = 2 + random.nextInt(5);
		level.setBlockAndUpdate(pos, state.setValue(LIT, false).setValue(FLICKER, blinks));
		buzz(level, pos, random);
		level.scheduleTick(pos, this, 1 + random.nextInt(3));
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		int left = state.getValue(FLICKER);
		if (left <= 0) {
			if (!state.getValue(LIT)) {
				level.setBlockAndUpdate(pos, state.setValue(LIT, true));
			} else if (nervous) {
				// scheduled follow-up burst of a nervous lamp
				randomTick(state, level, pos, random);
			}
			return;
		}
		boolean lit = !state.getValue(LIT);
		// the last step always turns it back on
		if (left == 1) lit = true;
		level.setBlockAndUpdate(pos, state.setValue(LIT, lit).setValue(FLICKER, left - 1));
		if (left == 1 && nervous) {
			// burst done: a nervous lamp will act up again soon (on average ~3x as often as a normal one)
			level.scheduleTick(pos, this, 500 + random.nextInt(900));
			if (!lit || random.nextInt(3) == 0) buzz(level, pos, random);
			return;
		}
		if (!lit || random.nextInt(3) == 0) buzz(level, pos, random);
		level.scheduleTick(pos, this, lit ? 1 + random.nextInt(4) : 1 + random.nextInt(2));
	}

	private static void buzz(ServerLevel level, BlockPos pos, RandomSource random) {
		level.playSound(null, pos, ModSounds.LIGHT_FLICKER, SoundSource.BLOCKS, 0.7F, 0.9F + random.nextFloat() * 0.2F);
	}
}
