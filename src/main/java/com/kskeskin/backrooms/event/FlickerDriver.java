package com.kskeskin.backrooms.event;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.kskeskin.backrooms.ModBlocks;
import com.kskeskin.backrooms.block.FlickeringLightBlock;
import com.kskeskin.backrooms.world.Level0ChunkGenerator;
import com.kskeskin.backrooms.world.Level0Layout;
import com.kskeskin.backrooms.world.LayoutHolder;

/**
 * Lamp flickers in Level 0.
 * <ul>
 * <li>About 3 times a minute around each player or group of players (random, no fixed beat) one of the ~30 lamps nearest to them is
 * picked and flickers once. About 60% of the picks are lamps the player can see right now (in front of
 * them, not behind a wall), the rest any of the others, so they are not always behind a running player.</li>
 * <li>In front of an exit (Kerem 2026-12-18) five lamps keep flickering while someone is near: the nearest every
 * 2-3 s, the next two every 4-5 s, the last two every 9-10 s.</li>
 * </ul>
 */
final class FlickerDriver {
	private static final int RADIUS = 16;
	private static final int NEAREST = 30;
	private static final double GROUP_RADIUS = 24;
	private static final double PLAYER_PER_SECOND = 3.0 / 60.0;
	/** Ticks between two flickers of the exit lamps, by rank (nearest first): {min, max}. */
	private static final int[][] EXIT_INTERVALS = {{40, 60}, {80, 100}, {80, 100}, {180, 200}, {180, 200}};
	/** Exits this close to a player keep their lamps flickering. */
	private static final int EXIT_RADIUS = 40;
	/** Exit lamps being driven now: lamp -> {rank, next flicker tick}. */
	private static final Map<BlockPos, long[]> EXIT_LAMPS = new HashMap<>();
	private static final Map<BlockPos, List<int[]>> LAMPS_OF_EXIT = new HashMap<>();
	private static final double IN_VIEW_SHARE = 0.6;
	/** cos of the half angle of the "in front of me" cone (~65 degrees each side). */
	private static final double VIEW_COS = 0.42;

	private FlickerDriver() {
	}

	static void tick(MinecraftServer server) {
		ServerLevel level = server.getLevel(Backrooms.LEVEL_0);
		if (level == null) return;
		RandomSource random = level.getRandom();
		long now = server.getTickCount();
		if (now % 20 == 0) findExitLamps(server, now, random);
		for (Map.Entry<BlockPos, long[]> e : EXIT_LAMPS.entrySet()) {
			long[] v = e.getValue();
			if (now < v[1]) continue;
			int[] range = EXIT_INTERVALS[(int) v[0]];
			v[1] = now + range[0] + random.nextInt(range[1] - range[0] + 1);
			flicker(level, e.getKey(), random);
		}
		if (now % 20 != 0) return;

		Level0Layout layout = LayoutHolder.get();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!Backrooms.isInLevel0(p)) continue;
			int px = p.getBlockX(), pz = p.getBlockZ();
			List<BlockPos> lamps = new ArrayList<>();
			for (int x = px - RADIUS; x <= px + RADIUS; x++) {
				for (int z = pz - RADIUS; z <= pz + RADIUS; z++) {
					Level0Layout.Ceiling c = layout.ceiling(x, z);
					if (c == Level0Layout.Ceiling.LIGHT || c == Level0Layout.Ceiling.FLICKERING_LIGHT) {
						lamps.add(new BlockPos(x, Level0ChunkGenerator.CEILING_Y, z));
					}
				}
			}
			// players walking together share their ~3 a minute instead of adding up
			int group = 0;
			for (ServerPlayer q : server.getPlayerList().getPlayers()) {
				if (Backrooms.isInLevel0(q) && q.distanceToSqr(p) <= GROUP_RADIUS * GROUP_RADIUS) group++;
			}
			if (random.nextDouble() < PLAYER_PER_SECOND / Math.max(1, group)) flickerOneNear(level, p, lamps, random);
		}
	}

	/** Which exits are near a player now: their lamps keep flickering, the others stop. */
	private static void findExitLamps(MinecraftServer server, long now, RandomSource random) {
		Level0Layout layout = LayoutHolder.get();
		Map<BlockPos, Integer> wanted = new HashMap<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!Backrooms.isInLevel0(p)) continue;
			int px = p.getBlockX(), pz = p.getBlockZ();
			for (int i = -1; i <= 1; i++) {
				for (int j = -1; j <= 1; j++) {
					int[] d = layout.exitDoor(px + i * Level0Layout.REGION, pz + j * Level0Layout.REGION);
					if (d == null || Math.abs(d[0] - px) > EXIT_RADIUS || Math.abs(d[1] - pz) > EXIT_RADIUS) continue;
					List<int[]> lamps = LAMPS_OF_EXIT.computeIfAbsent(new BlockPos(d[0], 0, d[1]), k -> layout.exitLamps(d));
					for (int k = 0; k < lamps.size(); k++) {
						wanted.put(new BlockPos(lamps.get(k)[0], Level0ChunkGenerator.CEILING_Y, lamps.get(k)[1]), k);
					}
				}
			}
		}
		EXIT_LAMPS.keySet().retainAll(wanted.keySet());
		for (Map.Entry<BlockPos, Integer> e : wanted.entrySet()) {
			if (EXIT_LAMPS.containsKey(e.getKey())) continue;
			int[] range = EXIT_INTERVALS[e.getValue()];
			EXIT_LAMPS.put(e.getKey(), new long[]{e.getValue(), now + random.nextInt(range[1] + 1)});
		}
	}

	static void clear() {
		EXIT_LAMPS.clear();
		LAMPS_OF_EXIT.clear();
	}

	/** One quick burst of blinks of the lamp at {@code pos} (a plain tube becomes a flickering one for it). */
	private static void flicker(ServerLevel level, BlockPos pos, RandomSource random) {
		if (!level.isLoaded(pos)) return;
		BlockState state = level.getBlockState(pos);
		if (state.is(ModBlocks.FLUORESCENT_LIGHT)) {
			state = ModBlocks.FLICKERING_LIGHT.defaultBlockState();
			level.setBlockAndUpdate(pos, state);
		}
		if (state.getBlock() instanceof FlickeringLightBlock lamp) lamp.startFlicker(state, level, pos, random);
	}

	private static void flickerOneNear(ServerLevel level, ServerPlayer player, List<BlockPos> lamps, RandomSource random) {
		Vec3 eye = player.getEyePosition();
		lamps.sort(Comparator.comparingDouble(b -> b.distToCenterSqr(eye)));
		List<BlockPos> nearest = lamps.subList(0, Math.min(NEAREST, lamps.size()));
		Vec3 look = player.getLookAngle();
		Vec3 flat = new Vec3(look.x, 0, look.z);
		flat = flat.lengthSqr() < 1.0E-4 ? null : flat.normalize();
		List<BlockPos> seen = new ArrayList<>();
		List<BlockPos> other = new ArrayList<>();
		for (BlockPos pos : nearest) {
			if (!level.isLoaded(pos)) continue;
			(canSee(level, player, eye, flat, pos) ? seen : other).add(pos);
		}
		List<BlockPos> pool = !seen.isEmpty() && (other.isEmpty() || random.nextDouble() < IN_VIEW_SHARE) ? seen : other;
		if (pool.isEmpty()) return;
		BlockPos pos = pool.get(random.nextInt(pool.size()));
		BlockState state = level.getBlockState(pos);
		if (state.is(ModBlocks.FLUORESCENT_LIGHT)) {
			state = ModBlocks.FLICKERING_LIGHT.defaultBlockState();
			level.setBlockAndUpdate(pos, state);
		}
		if (state.getBlock() instanceof FlickeringLightBlock lamp && !lamp.isNervous()) {
			lamp.startFlicker(state, level, pos, random);
		}
	}

	/** In front of the player (horizontally) and not hidden behind a wall. */
	private static boolean canSee(ServerLevel level, ServerPlayer player, Vec3 eye, Vec3 flat, BlockPos pos) {
		Vec3 target = Vec3.atCenterOf(pos);
		if (flat != null) {
			Vec3 to = new Vec3(target.x - eye.x, 0, target.z - eye.z);
			double len = to.length();
			if (len > 1.0 && to.dot(flat) / len < VIEW_COS) return false;
		}
		BlockHitResult hit = level.clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
		return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
	}
}
