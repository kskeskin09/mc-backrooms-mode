package com.kskeskin.backrooms.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import com.kskeskin.backrooms.ModBlocks;
import com.kskeskin.backrooms.block.KeypadBlock;
import com.kskeskin.backrooms.net.KeypadCodePayload;
import com.kskeskin.backrooms.net.KeypadOpenPayload;
import com.kskeskin.backrooms.net.KeypadResultPayload;
import com.kskeskin.backrooms.world.LayoutHolder;
import com.kskeskin.backrooms.world.Level4Layout;

/**
 * Level 4 (Kerem): the exit doors have a 4-digit keypad. The code is the time on the clock hanging in front of that
 * overpass's stairs. Right code: the keypad glows green for good and the door can be opened. Wrong code: it blinks red
 * for a second and the digits are cleared.
 */
public final class Keypads {
	private Keypads() {
	}

	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(KeypadCodePayload.TYPE, (payload, context) -> enter(context.player(), payload));
	}

	/** Right-click on a keypad: open the screen (an accepted one stays green, nothing to type any more). */
	public static void open(ServerLevel level, BlockPos pos, ServerPlayer player) {
		BlockState state = level.getBlockState(pos);
		if (!state.is(ModBlocks.KEYPAD) || state.getValue(KeypadBlock.LIGHT) == KeypadBlock.GREEN) return;
		if (ServerPlayNetworking.canSend(player, KeypadOpenPayload.TYPE)) ServerPlayNetworking.send(player, new KeypadOpenPayload(pos));
	}

	/** Has the keypad of this exit been opened with its code? */
	public static boolean unlocked(ServerLevel level, Level4Layout.Exit e) {
		int[] k = LayoutHolder.level4().keypad(e);
		BlockState state = level.getBlockState(new BlockPos(k[0], k[1], k[2]));
		return state.is(ModBlocks.KEYPAD) && state.getValue(KeypadBlock.LIGHT) == KeypadBlock.GREEN;
	}

	private static void enter(ServerPlayer player, KeypadCodePayload payload) {
		if (!(player.level() instanceof ServerLevel level) || level.dimension() != Backrooms.LEVEL_4) return;
		BlockPos pos = payload.pos();
		if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 8 * 8) return;
		BlockState state = level.getBlockState(pos);
		if (!state.is(ModBlocks.KEYPAD)) return;
		Level4Layout.Exit e = LayoutHolder.level4().exitWithKeypad(pos.getX(), pos.getY(), pos.getZ());
		if (state.getValue(KeypadBlock.LIGHT) == KeypadBlock.GREEN) {
			ServerPlayNetworking.send(player, new KeypadResultPayload(true));
			return;
		}
		boolean ok = e != null && LayoutHolder.level4().code(e).equals(payload.code());
		String at = pos.getX() + " " + pos.getY() + " " + pos.getZ();
		if (ok) {
			level.setBlock(pos, state.setValue(KeypadBlock.LIGHT, KeypadBlock.GREEN), 3);
			SilentCommands.run(level.getServer(), "playsound minecraft:block.note_block.chime block @a " + at + " 0.7 1.6");
		} else {
			level.setBlock(pos, state.setValue(KeypadBlock.LIGHT, KeypadBlock.RED), 3);
			level.scheduleTick(pos, state.getBlock(), 20);
			SilentCommands.run(level.getServer(), "playsound minecraft:block.note_block.bass block @a " + at + " 0.8 0.6");
		}
		ServerPlayNetworking.send(player, new KeypadResultPayload(ok));
	}

	/** Testing: the code of an exit, and unlocking it as if typed. */
	static String code(Level4Layout.Exit e) {
		return LayoutHolder.level4().code(e);
	}
}
