package com.kskeskin.backrooms.event;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import com.kskeskin.backrooms.ModAttachments;
import com.kskeskin.backrooms.ModBlocks;
import com.kskeskin.backrooms.block.FireDoorBlock;
import com.kskeskin.backrooms.net.GhostTrainPayload;
import com.kskeskin.backrooms.world.LayoutHolder;
import com.kskeskin.backrooms.world.Level5Layout;

/**
 * Level 5, the metro tunnels (see {@link Level5Layout}). No creatures here (Kerem).
 * <ul>
 *   <li><b>Arrival:</b> out of the red fire door at the bottom of the Level 4 stairwell, onto a ledge in a tunnel.
 *       That door stays shut behind them.</li>
 *   <li><b>Exit:</b> STAFF doors with a green EXIT light above, in some tunnels. Same rules as before: the first one
 *       opened is everyone's ("x bir çıkış buldu"), x/n inside, the door locks after the last one, then all five
 *       inner doors unlock. Each leads to a changing stall in Level 7.</li>
 *   <li><b>Ghost trains</b> (Kerem): first after 1-2 min, then every 4-6 min, near players in a tunnel or at a junction, a headlight comes out of
 *       the fog with a rising train noise, and at its loudest, right before it would hit, light and sound cut out.</li>
 * </ul>
 */
public final class Level5 {
	private static final Random RANDOM = new Random();
	private static final int SANITY_INTERVAL = 3 * 60 * 20;
	private static final Set<UUID> SHOWING_COUNTER = new HashSet<>();
	/** Per player: server tick before which no ghost train comes to them. */
	private static final Map<UUID, Integer> TRAIN_COOLDOWN = new HashMap<>();

	/**
	 * Ghost train (Kerem): the first one 1-2 min after arriving, then every 4-6 min (checked every 2 s once due; it
	 * waits only while there is no straight track around).
	 */
	private static final int FIRST_MIN = 1200, FIRST_SPREAD = 1200, GAP_MIN = 4800, GAP_SPREAD = 2400;
	private static final double TRAIN_CHANCE = 1.0;
	/** The train comes out of the fog from this far and is gone this many ticks later. */
	public static final int TRAIN_DISTANCE = 90, TRAIN_TICKS = 160;

	private Level5() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Level5::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			SHOWING_COUNTER.clear();
			TRAIN_COOLDOWN.clear();
		});
	}

	// ---------------------------------------------------------------- arrival

	/** Through the red fire door at the bottom of the Level 4 stairwell: onto the ledge in front of the same door. */
	public static void arrive(MinecraftServer server, ServerPlayer player) {
		ServerLevel level5 = server.getLevel(Backrooms.LEVEL_5);
		if (level5 == null) return;
		int already = 0;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.level() == level5) already++;
		int[] s = LayoutHolder.level5().arrival(already);
		TRAIN_COOLDOWN.put(player.getUUID(), server.getTickCount() + FIRST_MIN + RANDOM.nextInt(FIRST_SPREAD));
		Backrooms.sendToLevel5(server, player, new Vec3(s[0] + 0.5, s[2], s[1] + 0.5), Level5Layout.ARRIVAL_YAW, true);
	}

	// ---------------------------------------------------------------- exit doors

	private static BlockPos doorPos(Level5Layout.Exit e) {
		return new BlockPos(e.x(), Level5Layout.LEDGE_WALK_Y, e.z());
	}

	public static boolean isLocked(ServerLevel level, BlockPos top) {
		List<BlockPos> locked = level.getAttached(ModAttachments.LOCKED_STAIRWELLS);
		return locked != null && locked.contains(top);
	}

	public static boolean isTopDoor(BlockPos lower) {
		return lower.getY() == Level5Layout.LEDGE_WALK_Y && LayoutHolder.level5().exitWithDoor(lower.getX(), lower.getZ()) != null;
	}

	/** May the door whose lower half is at {@code lower} be opened now? (The arrival door: never.) */
	public static boolean canOpen(ServerLevel level, BlockPos lower) {
		Level5Layout layout = LayoutHolder.level5();
		if (lower.getY() != Level5Layout.LEDGE_WALK_Y) return false;
		if (layout.exitWithDoor(lower.getX(), lower.getZ()) != null) return !isLocked(level, lower) && Backrooms.isExitAllowed(level, lower);
		Level5Layout.Exit e = layout.exitWithBottomDoor(lower.getX(), lower.getZ());
		return e != null && isLocked(level, doorPos(e));
	}

	private static void lock(ServerLevel level, BlockPos top) {
		List<BlockPos> locked = new ArrayList<>();
		List<BlockPos> old = level.getAttached(ModAttachments.LOCKED_STAIRWELLS);
		if (old != null) locked.addAll(old);
		locked.add(top);
		level.setAttached(ModAttachments.LOCKED_STAIRWELLS, locked);
		BlockState state = level.getBlockState(top);
		if (state.getBlock() instanceof FireDoorBlock && state.getValue(DoorBlock.OPEN)) {
			level.setBlock(top, state.setValue(DoorBlock.OPEN, false), 3);
			BlockState upper = level.getBlockState(top.above());
			if (upper.getBlock() instanceof FireDoorBlock) {
				level.setBlock(top.above(), upper.setValue(DoorBlock.OPEN, false).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
			}
		}
	}

	// ---------------------------------------------------------------- tick

	private static void tickSanity(ServerPlayer player) {
		Float sanity = player.getAttached(ModAttachments.SANITY);
		if (sanity != null && sanity <= 0) return;
		Integer elapsed = player.getAttached(ModAttachments.LEVEL5_SANITY_TICKS);
		int ticks = elapsed == null ? 1 : elapsed + 1;
		if (ticks >= SANITY_INTERVAL) {
			player.setAttached(ModAttachments.SANITY, Math.max(0.0F, (sanity == null ? 20.0F : sanity) - 1.0F));
			ticks = 0;
		}
		player.setAttached(ModAttachments.LEVEL5_SANITY_TICKS, ticks);
	}

	private static void tick(MinecraftServer server) {
		ServerLevel level = server.getLevel(Backrooms.LEVEL_5);
		if (level == null) return;
		for (ServerPlayer p : level.players()) {
			if (!p.isSpectator() && p.isAlive()) tickSanity(p);
		}
		if (server.getTickCount() % 4 != 0) return;
		List<ServerPlayer> inLevel = new ArrayList<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (Backrooms.isInLevel5(p) && !p.isSpectator() && p.isAlive()) inLevel.add(p);
		}
		exits(server, level, inLevel);
		if (server.getTickCount() % 40 == 0) trains(server, inLevel);
	}

	public static boolean inExitRoom(ServerPlayer p) {
		int y = p.getBlockY();
		return y >= Level5Layout.LEDGE_WALK_Y && y < Level5Layout.LEDGE_WALK_Y + Level5Layout.ROOM_HEIGHT
				&& LayoutHolder.level5().roomAt(p.getBlockX(), p.getBlockZ()) != null;
	}

	private static void exits(MinecraftServer server, ServerLevel level, List<ServerPlayer> inLevel) {
		Level5Layout layout = LayoutHolder.level5();
		Map<BlockPos, List<ServerPlayer>> inside = new HashMap<>();
		for (ServerPlayer p : inLevel) {
			if (!inExitRoom(p)) continue;
			Level5Layout.Exit e = layout.roomAt(p.getBlockX(), p.getBlockZ());
			BlockPos top = doorPos(e);
			if (Backrooms.claimExit(server, level, top, p)) inside.computeIfAbsent(top, k -> new ArrayList<>()).add(p);
		}
		Set<UUID> now = new HashSet<>();
		for (Map.Entry<BlockPos, List<ServerPlayer>> en : inside.entrySet()) {
			BlockPos top = en.getKey();
			List<ServerPlayer> group = en.getValue();
			boolean locked = isLocked(level, top);
			if (!locked && inLevel.size() > 1) {
				for (ServerPlayer p : group) {
					now.add(p.getUUID());
					Notices.counter(p, group.size(), inLevel.size());
				}
			}
			if (!locked && group.size() == inLevel.size()) {
				lock(level, top);
				locked = true;
			}
			if (locked) {
				var exit = layout.exitWithDoor(top.getX(), top.getZ());
				for (ServerPlayer p : group) {
					int slot = exit.destination(p.getBlockX(), p.getBlockZ());
					if (slot >= 0) Pools.arrive(server, p, 7, slot);
				}
			}
		}
		for (UUID id : SHOWING_COUNTER) {
			if (now.contains(id)) continue;
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p != null) Notices.clearCounter(p);
		}
		SHOWING_COUNTER.clear();
		SHOWING_COUNTER.addAll(now);
	}

	// ---------------------------------------------------------------- ghost trains

	private static void trains(MinecraftServer server, List<ServerPlayer> inLevel) {
		int now = server.getTickCount();
		for (ServerPlayer p : inLevel) {
			Integer due = TRAIN_COOLDOWN.get(p.getUUID());
			if (due == null) {
				TRAIN_COOLDOWN.put(p.getUUID(), now + FIRST_MIN + RANDOM.nextInt(FIRST_SPREAD));
				continue;
			}
			if (now < due || RANDOM.nextDouble() >= TRAIN_CHANCE) continue;
			if (startTrain(server, p, inLevel)) return;   // one at a time
		}
	}

	/**
	 * A ghost train for {@code p} (and whoever is near): it comes down a straight stretch of track towards the point
	 * level with the player. In a junction it comes down one of the arms. Returns false if there is no room for one.
	 */
	public static boolean startTrain(MinecraftServer server, ServerPlayer p, List<ServerPlayer> inLevel) {
		Level5Layout layout = LayoutHolder.level5();
		if (inExitRoom(p)) return false;
		int x = p.getBlockX(), z = p.getBlockZ();
		Level5Layout.Pass pass = null;
		List<int[]> options = new ArrayList<>();
		for (Level5Layout.Pass q : layout.passes(x, z)) if (Math.abs(q.off()) <= Level5Layout.HALF) pass = q;
		if (pass == null) return false;
		if (layout.isJunction(x, z)) {
			// down one of the open arms towards the junction centre
			int[] c = nearestNodeCentre(layout, x, z);
			for (int[] dir : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				if (straightRun(layout, c[0] - dir[0] * 12, c[1] - dir[1] * 12, -dir[0], -dir[1], TRAIN_DISTANCE)) {
					options.add(new int[]{c[0], c[1], dir[0], dir[1]});
				}
			}
		} else {
			if (layout.bow(pass.kind(), pass.i(), pass.j()) != 0) return false;
			int cx = pass.kind() == Level5Layout.H ? x : layout.colX(pass.i());
			int cz = pass.kind() == Level5Layout.H ? layout.rowZ(pass.j()) : z;
			int[] axis = pass.axis();
			for (int s = -1; s <= 1; s += 2) {
				// the train runs in direction s * axis, so it starts on the other side
				if (straightRun(layout, cx, cz, -s * axis[0], -s * axis[1], TRAIN_DISTANCE + 4)) {
					options.add(new int[]{cx + s * axis[0] * 2, cz + s * axis[1] * 2, s * axis[0], s * axis[1]});
				}
			}
		}
		if (options.isEmpty()) return false;
		int[] o = options.get(RANDOM.nextInt(options.size()));
		GhostTrainPayload payload = new GhostTrainPayload(o[0], o[1], o[2], o[3], TRAIN_DISTANCE, TRAIN_TICKS);
		int now = server.getTickCount();
		for (ServerPlayer q : inLevel) {
			if (q.distanceToSqr(o[0] + 0.5, q.getY(), o[1] + 0.5) > 70 * 70) continue;
			ServerPlayNetworking.send(q, payload);
			TRAIN_COOLDOWN.put(q.getUUID(), now + GAP_MIN + RANDOM.nextInt(GAP_SPREAD));
		}
		return true;
	}

	/**
	 * Scares: where the runner starts for {@code p} - {startX, startZ, dirX, dirZ}: on the track centre line
	 * {@code distance} blocks up a straight stretch, running towards (and past) the player; null if there is no room.
	 */
	public static int[] runnerStart(ServerPlayer p, int distance) {
		Level5Layout layout = LayoutHolder.level5();
		if (inExitRoom(p)) return null;
		int x = p.getBlockX(), z = p.getBlockZ();
		Level5Layout.Pass pass = null;
		for (Level5Layout.Pass q : layout.passes(x, z)) if (Math.abs(q.off()) <= Level5Layout.HALF) pass = q;
		if (pass == null || layout.isJunction(x, z) || layout.bow(pass.kind(), pass.i(), pass.j()) != 0) return null;
		int cx = pass.kind() == Level5Layout.H ? x : layout.colX(pass.i());
		int cz = pass.kind() == Level5Layout.H ? layout.rowZ(pass.j()) : z;
		int[] axis = pass.axis();
		List<int[]> options = new ArrayList<>();
		for (int s = -1; s <= 1; s += 2) {
			if (straightRun(layout, cx, cz, -s * axis[0], -s * axis[1], distance + 4)) {
				options.add(new int[]{cx - s * axis[0] * distance, cz - s * axis[1] * distance, s * axis[0], s * axis[1]});
			}
		}
		return options.isEmpty() ? null : options.get(RANDOM.nextInt(options.size()));
	}

	private static int[] nearestNodeCentre(Level5Layout layout, int x, int z) {
		long ci = Math.floorDiv(x + Level5Layout.CELL / 2, Level5Layout.CELL);
		long cj = Math.floorDiv(z + Level5Layout.CELL / 2, Level5Layout.CELL);
		long bi = ci, bj = cj;
		for (long i = ci - 1; i <= ci + 1; i++) if (Math.abs(layout.colX(i) - x) < Math.abs(layout.colX(bi) - x)) bi = i;
		for (long j = cj - 1; j <= cj + 1; j++) if (Math.abs(layout.rowZ(j) - z) < Math.abs(layout.rowZ(bj) - z)) bj = j;
		return layout.node(bi, bj);
	}

	/** Is the track centre line from (x, z) for {@code length} blocks in direction (dx, dz) inside one straight tunnel? */
	private static boolean straightRun(Level5Layout layout, int x, int z, int dx, int dz, int length) {
		for (int k = 0; k <= length; k += 3) {
			int px = x + dx * k, pz = z + dz * k;
			boolean ok = false;
			for (Level5Layout.Pass q : layout.passes(px, pz)) {
				boolean along = (q.kind() == Level5Layout.H) == (dx != 0);
				if (along && q.off() == 0 && layout.bow(q.kind(), q.i(), q.j()) == 0) ok = true;
			}
			if (!ok) return false;
		}
		return true;
	}

	// ---------------------------------------------------------------- testing

	private static boolean tunnelSection(ServerLevel l5, int x, int zc) {
		int sx = Math.floorMod(x, 2) == 0 ? x : x + 1;
		return l5.getBlockState(new BlockPos(sx, Level5Layout.TRACK_Y, zc - 2)).is(net.minecraft.world.level.block.Blocks.ANVIL)
				&& l5.getBlockState(new BlockPos(sx, Level5Layout.TRACK_Y, zc + 2)).is(net.minecraft.world.level.block.Blocks.ANVIL)
				&& l5.getBlockState(new BlockPos(sx, Level5Layout.TRACK_Y, zc + 1)).is(net.minecraft.world.level.block.Blocks.DARK_OAK_SLAB)
				&& l5.getBlockState(new BlockPos(sx + 1, Level5Layout.TRACK_Y, zc + 1)).isAir()
				&& l5.getBlockState(new BlockPos(sx, Level5Layout.BED_Y, zc + 4)).is(net.minecraft.world.level.block.Blocks.GRAVEL)
				&& l5.getBlockState(new BlockPos(sx, Level5Layout.TRACK_Y + 6, zc)).isAir()
				&& l5.getBlockState(new BlockPos(sx, Level5Layout.TRACK_Y, zc + 5)).is(net.minecraft.world.level.block.Blocks.POLISHED_GRANITE);
	}

	static String report(MinecraftServer server) {
		ServerLevel l5 = server.getLevel(Backrooms.LEVEL_5);
		if (l5 == null) return "L5_MISSING";
		Level5Layout layout = LayoutHolder.level5();
		StringBuilder sb = new StringBuilder();
		boolean spawnOk = true;
		for (int n = 0; n < 8; n++) {
			int[] s = layout.arrival(n);
			BlockPos p = new BlockPos(s[0], s[2], s[1]);
			spawnOk &= l5.getBlockState(p).isAir() && l5.getBlockState(p.above()).isAir() && !l5.getBlockState(p.below()).isAir();
		}
		Level5Layout.Exit a = layout.arrivalDoor();
		BlockPos door = doorPos(a);
		spawnOk &= l5.getBlockState(door).is(ModBlocks.FIRE_DOOR) && !canOpen(l5, door);
		sb.append(spawnOk ? "L5_SPAWN_OK; " : "L5_SPAWN_BAD " + l5.getBlockState(door) + "; ");
		// a cross-section of the arrival tunnel away from the ledge: gravel, rails, sleepers, air, granite walls
		// a few spots along it (with a random world seed one of them may fall on a bend or a widened stretch)
		boolean tracks = false;
		for (int off = 20; off <= 200 && !tracks; off += 6) {
			tracks = tunnelSection(l5, layout.arrivalAlong() + off, layout.rowZ(0)) || tunnelSection(l5, layout.arrivalAlong() - off, layout.rowZ(0));
		}
		sb.append(tracks ? "L5_TUNNEL_OK; " : "L5_TUNNEL_BAD; ");
		int x = layout.arrivalAlong() + 20, zc = layout.rowZ(0);
		int lamps = 0;
		for (int dx = 0; dx < 40; dx++) {
			for (int dz = -Level5Layout.HALF; dz <= Level5Layout.HALF; dz++) {
				if (l5.getBlockState(new BlockPos(x + dx, Level5Layout.LAMP_Y, zc + dz)).is(ModBlocks.METRO_LAMP)) lamps++;
			}
		}
		sb.append(lamps >= 6 ? "L5_LAMPS_OK " : "L5_LAMPS_BAD ").append(lamps).append("; ");
		Level5Layout.Exit e = layout.nearestExit(layout.arrivalX(), layout.arrivalZ(), 6);
		if (e == null) return sb.append("L5_NO_EXIT").toString();
		boolean far = Math.abs(e.x() - layout.arrivalX()) >= Level5Layout.EXIT_FREE_HALF || Math.abs(e.z() - layout.arrivalZ()) >= Level5Layout.EXIT_FREE_HALF;
		sb.append(far ? "L5_EXIT_FAR_OK " : "L5_EXIT_FAR_BAD ").append(e);
		return sb.toString();
	}

	static BlockPos debugExit() {
		Level5Layout layout = LayoutHolder.level5();
		Level5Layout.Exit e = layout.nearestExit(layout.arrivalX(), layout.arrivalZ(), 6);
		return e == null ? null : doorPos(e);
	}

	static String exitReport(MinecraftServer server) {
		ServerLevel l5 = server.getLevel(Backrooms.LEVEL_5);
		BlockPos top = debugExit();
		if (l5 == null || top == null) return "L5_EXITROOM_NONE";
		Level5Layout.Exit e = LayoutHolder.level5().exitWithDoor(top.getX(), top.getZ());
		int[] bd = e.bottomDoor();
		BlockPos bottom = new BlockPos(bd[0], bd[1], bd[2]);
		BlockPos inRoom = top.offset(2 * e.intoX(), 0, 2 * e.intoZ());
		BlockPos ledge = top.offset(-e.intoX(), 0, -e.intoZ());
		boolean ok = l5.getBlockState(top).is(ModBlocks.STAFF_DOOR) && l5.getBlockState(bottom).is(ModBlocks.STAFF_DOOR)
				&& l5.getBlockState(inRoom).isAir() && l5.getBlockState(ledge).isAir() && !l5.getBlockState(ledge.below()).isAir()
				&& l5.getBlockState(inRoom.above(4)).is(net.minecraft.world.level.block.Blocks.POLISHED_GRANITE)
				&& l5.getBlockState(top.above(2)).is(ModBlocks.METRO_EXIT_LIGHT)
				&& canOpen(l5, top) && !canOpen(l5, bottom);
		for (int side : new int[]{-1, 1}) {
			int dx = side * e.intoZ(), dz = side * e.intoX();
			ok &= l5.getBlockState(top.offset(8 * e.intoX() + dx, 2, 8 * e.intoZ() + dz)).is(ModBlocks.METRO_LAMP);
			for (int depth : new int[]{4, 12}) {
				BlockPos door = top.offset(depth * e.intoX() + 2 * dx, 0, depth * e.intoZ() + 2 * dz);
				ok &= l5.getBlockState(door).is(ModBlocks.STAFF_DOOR) && !canOpen(l5, door)
						&& e.equals(LayoutHolder.level5().exitWithBottomDoor(door.getX(), door.getZ()));
			}
		}
		return (ok ? "L5_EXITROOM_OK " : "L5_EXITROOM_BAD ") + top + " " + l5.getBlockState(top) + " bottom " + l5.getBlockState(bottom) + " room " + l5.getBlockState(inRoom);
	}

	/** Testing: a ghost train for this player right now. */
	static String debugTrain(MinecraftServer server, ServerPlayer p) {
		List<ServerPlayer> all = new ArrayList<>();
		for (ServerPlayer q : server.getPlayerList().getPlayers()) if (Backrooms.isInLevel5(q)) all.add(q);
		return startTrain(server, p, all) ? "L5_TRAIN_OK" : "L5_TRAIN_NO_ROOM";
	}
}