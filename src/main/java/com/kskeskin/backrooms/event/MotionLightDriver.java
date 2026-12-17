package com.kskeskin.backrooms.event;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.kskeskin.backrooms.ModBlocks;
import com.kskeskin.backrooms.ModSounds;
import com.kskeskin.backrooms.block.MotionLightBlock;
import com.kskeskin.backrooms.world.LayoutHolder;
import com.kskeskin.backrooms.world.Level1Layout;

/**
 * Level 1's motion sensor lights. A light switches on (with a click) when a player within
 * {@link #RANGE} blocks is in its line of sight, and switches off again (with a softer click)
 * {@link #OFF_DELAY} ticks after the last time it saw anyone. Coming back in time keeps it on.
 * No hum while they are on.
 */
final class MotionLightDriver {
	/** Detection range in blocks (horizontal). With a light every 8 blocks you see 1-2 lit lights ahead. */
	static final int RANGE = 12;
	/** 5 seconds. */
	static final int OFF_DELAY = 100;
	/** Light level of the hidden helper lights beside each lamp (the tube itself is 15). */
	static final int HELPER_LIGHT = 14;   // Kerem 2026-12-17: a bit brighter, the wall sides were too dark
	/** Volume 2 = heard up to 32 blocks away (Kerem: the click on/off must be heard). */
	static final float VOLUME = 2.0F;

	/** Lit light -> server tick when it last saw a player. */
	private static final Map<BlockPos, Integer> LAST_SEEN = new HashMap<>();

	private MotionLightDriver() {
	}

	static void clear() {
		LAST_SEEN.clear();
	}

	static void tick(MinecraftServer server) {
		if (server.getTickCount() % 4 != 0) return;
		ServerLevel level = server.getLevel(Backrooms.LEVEL_1);
		if (level == null) return;
		int now = server.getTickCount();
		Level1Layout layout = LayoutHolder.level1();
		RandomSource random = level.getRandom();
		Set<BlockPos> clicked = new HashSet<>();

		// players, and the Watchman (its lantern makes the sensors see it too: a light coming on by itself is the warning)
		java.util.List<net.minecraft.world.entity.Entity> seers = new java.util.ArrayList<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) if (Backrooms.isInLevel1(p) && !p.isSpectator()) seers.add(p);
		seers.addAll(Scares.watchmenIn(level));
		for (net.minecraft.world.entity.Entity p : seers) {
			Vec3 eye = p.getEyePosition();
			int px = p.getBlockX(), pz = p.getBlockZ();
			for (int x = px - RANGE; x <= px + RANGE; x++) {
				for (int z = pz - RANGE; z <= pz + RANGE; z++) {
					double dx = x + 0.5 - p.getX(), dz = z + 0.5 - p.getZ();
					if (dx * dx + dz * dz > RANGE * RANGE || !layout.lamp(x, z)) continue;
					BlockPos pos = new BlockPos(x, Level1Layout.CEILING_Y, z);
					if (!level.isLoaded(pos) || !sees(level, p, eye, pos)) continue;
					LAST_SEEN.put(pos, now);
					BlockState state = level.getBlockState(pos);
					if (state.is(ModBlocks.MOTION_LIGHT) && !state.getValue(MotionLightBlock.LIT)) {
						level.setBlockAndUpdate(pos, state.setValue(MotionLightBlock.LIT, true));
						helpers(level, layout, pos, true);
						if (clicked.add(pos)) sound(level, pos, true, random);
					}
				}
			}
		}

		for (Iterator<Map.Entry<BlockPos, Integer>> it = LAST_SEEN.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<BlockPos, Integer> e = it.next();
			if (now - e.getValue() < OFF_DELAY) continue;
			it.remove();
			BlockPos pos = e.getKey();
			if (!level.isLoaded(pos)) continue;
			BlockState state = level.getBlockState(pos);
			if (state.is(ModBlocks.MOTION_LIGHT) && state.getValue(MotionLightBlock.LIT)) {
				level.setBlockAndUpdate(pos, state.setValue(MotionLightBlock.LIT, false));
				helpers(level, layout, pos, false);
				sound(level, pos, false, random);
			}
		}
	}

	/** Invisible light sources (vanilla light blocks) just under the ceiling that spread the light to the road edges and parking spots. */
	private static void helpers(ServerLevel level, Level1Layout layout, BlockPos lamp, boolean on) {
		for (int[] h : layout.lampHelpers(lamp.getX(), lamp.getZ())) {
			BlockPos pos = new BlockPos(h[0], Level1Layout.CEILING_Y - 1, h[1]);
			BlockState state = level.getBlockState(pos);
			if (on && state.isAir()) {
				level.setBlockAndUpdate(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, HELPER_LIGHT));
			} else if (!on && state.is(Blocks.LIGHT)) {
				level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
			}
		}
	}

	/** The sensor in the light "sees" the player: nothing solid in between. */
	private static boolean sees(ServerLevel level, net.minecraft.world.entity.Entity player, Vec3 eye, BlockPos pos) {
		Vec3 target = new Vec3(pos.getX() + 0.5, pos.getY() - 0.01, pos.getZ() + 0.5);
		BlockHitResult hit = level.clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
	}

	/** Played to everyone in Level 1 within earshot, except players inside an exit stairwell. */
	private static void sound(ServerLevel level, BlockPos pos, boolean on, RandomSource random) {
		String name = on ? "backrooms:sensor_light_on" : "backrooms:sensor_light_off";
		String pitch = String.valueOf(0.95F + random.nextFloat() * 0.1F);
		for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
			if (p.level() != level || Stairwell.isInside(p) || p.distanceToSqr(Vec3.atCenterOf(pos)) > 30 * 30) continue;
			SilentCommands.run(level.getServer(), "playsound " + name + " block " + p.getStringUUID() + " "
					+ pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + VOLUME + " " + pitch);
		}
	}
}
