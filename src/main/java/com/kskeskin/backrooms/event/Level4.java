package com.kskeskin.backrooms.event;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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

import com.kskeskin.backrooms.ModAttachments;
import com.kskeskin.backrooms.ModBlocks;
import com.kskeskin.backrooms.block.FireDoorBlock;
import com.kskeskin.backrooms.world.LayoutHolder;
import com.kskeskin.backrooms.world.Level4Layout;

/**
 * Level 4, the empty train station (see {@link Level4Layout}).
 * <ul>
 *   <li><b>Arrival:</b> out of the STAFF door of the overpass block: players stand side by side in front of it, against
 *       the wall, looking down the line. None of the STAFF doors ever open.</li>
 *   <li><b>Exit:</b> one overpass in each direction has a fire door at one end of its upper floor. Whoever opens it
 *       first chooses it for everyone ("x bir çıkış buldu"). Behind it a bright corridor: x/n; when the last one is in,
 *       the door shuts by itself and locks, and the second door opens. Through it: Level 5.</li>
 * </ul>
 */
public final class Level4 {
	private static final Set<UUID> SHOWING_COUNTER = new HashSet<>();
	private static final Map<UUID, Integer> TOLD_SOON = new HashMap<>();

	private Level4() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Level4::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			SHOWING_COUNTER.clear();
			TOLD_SOON.clear();
		});
	}

	// ---------------------------------------------------------------- arrival

	/** Through the open STAFF door at the end of the Level 3 exit: out of the STAFF door of the station. */
	public static void arrive(MinecraftServer server, ServerPlayer player) {
		ServerLevel level4 = server.getLevel(Backrooms.LEVEL_4);
		if (level4 == null) return;
		int already = 0;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.level() == level4) already++;
		int[] s = LayoutHolder.level4().arrival(already);
		Backrooms.sendToLevel4(server, player, new Vec3(s[0] + 0.5, Level4Layout.PLATFORM_Y + 1, s[1] + 0.5), Level4Layout.ARRIVAL_YAW, true);
	}

	// ---------------------------------------------------------------- exit doors

	private static BlockPos doorPos(Level4Layout.Exit e) {
		return new BlockPos(e.x(), Level4Layout.HALL_FLOOR_Y + 1, e.z());
	}

	public static boolean isLocked(ServerLevel level, BlockPos top) {
		List<BlockPos> locked = level.getAttached(ModAttachments.LOCKED_STAIRWELLS);
		return locked != null && locked.contains(top);
	}

	/** Is this the first door of an exit? */
	public static boolean isTopDoor(BlockPos lower) {
		return lower.getY() == Level4Layout.HALL_FLOOR_Y + 1 && LayoutHolder.level4().exitWithDoor(lower.getX(), lower.getZ()) != null;
	}

	/** May the door whose lower half is at {@code lower} be opened now? (STAFF doors: never.) */
	public static boolean canOpen(ServerLevel level, BlockPos lower) {
		Level4Layout layout = LayoutHolder.level4();
		if (isTopDoor(lower)) {
			// the keypad beside it must have been given the code first (Kerem)
			Level4Layout.Exit top = layout.exitWithDoor(lower.getX(), lower.getZ());
			return !isLocked(level, lower) && Keypads.unlocked(level, top) && Backrooms.isExitAllowed(level, lower);
		}
		Level4Layout.Exit e = layout.exitWithBottomDoor(lower.getX(), lower.getZ());
		return e != null && lower.getY() == e.bottomDoor()[1] && isLocked(level, doorPos(e));
	}

	/** Everyone is in: the first door swings shut without a sound and is locked from now on. */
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

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 4 != 0) return;
		ServerLevel level = server.getLevel(Backrooms.LEVEL_4);
		if (level == null) return;
		List<ServerPlayer> inLevel = new ArrayList<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (Backrooms.isInLevel4(p) && !p.isSpectator() && p.isAlive()) inLevel.add(p);
		}
		exits(server, level, inLevel);
	}

	/** Is the player inside an exit corridor (past its first door)? */
	public static boolean inExitRoom(ServerPlayer p) {
		return LayoutHolder.level4().roomAt(p.getBlockX(), p.getBlockZ()) != null && p.getBlockY() <= Level4Layout.HALL_FLOOR_Y + 3;
	}

	private static void exits(MinecraftServer server, ServerLevel level, List<ServerPlayer> inLevel) {
		Level4Layout layout = LayoutHolder.level4();
		Map<BlockPos, List<ServerPlayer>> inside = new HashMap<>();
		for (ServerPlayer p : inLevel) {
			if (!inExitRoom(p)) continue;
			Level4Layout.Exit e = layout.roomAt(p.getBlockX(), p.getBlockZ());
			if (e == null) continue;
			BlockPos top = doorPos(e);
			if (Backrooms.claimExit(server, level, top, p)) inside.computeIfAbsent(top, k -> new ArrayList<>()).add(p);
			atBottomDoor(server, e, p);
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
			if (!locked && group.size() == inLevel.size()) lock(level, top);
		}
		for (UUID id : SHOWING_COUNTER) {
			if (now.contains(id)) continue;
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p != null) Notices.clearCounter(p);
		}
		SHOWING_COUNTER.clear();
		SHOWING_COUNTER.addAll(now);
	}

	/** Through the open (red fire) door at the bottom of the stairs: on to Level 5, one by one. */
	private static void atBottomDoor(MinecraftServer server, Level4Layout.Exit e, ServerPlayer p) {
		int[] b = e.bottomDoor(), c = e.beyondBottomDoor();
		boolean there = (p.getBlockX() == b[0] && p.getBlockZ() == b[2]) || (p.getBlockX() == c[0] && p.getBlockZ() == c[2]);
		if (!there || Math.abs(p.getBlockY() - b[1]) > 1) return;
		ServerLevel l4 = server.getLevel(Backrooms.LEVEL_4);
		if (l4 == null || !isLocked(l4, doorPos(e))) return;
		Level5.arrive(server, p);
	}

	// ---------------------------------------------------------------- testing

	/** Checks for the CI smoke test (/backrooms debug check 4). Needs the area around the arrival loaded. */
	static String report(MinecraftServer server) {
		ServerLevel l4 = server.getLevel(Backrooms.LEVEL_4);
		if (l4 == null) return "L4_MISSING";
		Level4Layout layout = LayoutHolder.level4();
		StringBuilder sb = new StringBuilder();
		// arrival: free, platform floor under the feet, STAFF door behind the first one
		boolean spawnOk = true;
		for (int n = 0; n < 8; n++) {
			int[] s = layout.arrival(n);
			BlockPos p = new BlockPos(s[0], Level4Layout.PLATFORM_Y + 1, s[1]);
			spawnOk &= l4.getBlockState(p).isAir() && l4.getBlockState(p.above()).isAir() && !l4.getBlockState(p.below()).isAir();
		}
		int[] s0 = layout.arrival(0);
		BlockPos staff = new BlockPos(s0[0], Level4Layout.PLATFORM_Y + 1, s0[1] - 1);
		spawnOk &= l4.getBlockState(staff).is(ModBlocks.STAFF_DOOR) && !canOpen(l4, staff);
		sb.append(spawnOk ? "L4_SPAWN_OK; " : "L4_SPAWN_BAD " + l4.getBlockState(staff) + "; ");
		// a cross-section away from the overpass: rails, sleepers, channel, edge slab, yellow line
		int z = 40;
		BlockState rail = l4.getBlockState(new BlockPos(Level4Layout.TRACKS[1] + 1, Level4Layout.TRACK_Y, z));
		BlockState sleeper = l4.getBlockState(new BlockPos(Level4Layout.TRACKS[1] + 3, Level4Layout.TRACK_Y, z));
		BlockState noSleeper = l4.getBlockState(new BlockPos(Level4Layout.TRACKS[1] + 3, Level4Layout.TRACK_Y, z + 1));
		BlockState ch = l4.getBlockState(new BlockPos(Level4Layout.MAIN_W, Level4Layout.BED_Y, z));
		boolean channel = ch.getBlock() instanceof net.minecraft.world.level.block.StairBlock && ch.getValue(net.minecraft.world.level.block.StairBlock.WATERLOGGED)
				&& l4.getBlockState(new BlockPos(Level4Layout.MAIN_W, Level4Layout.PLATFORM_Y, z)).is(net.minecraft.world.level.block.Blocks.SMOOTH_STONE_SLAB)
				&& l4.getBlockState(new BlockPos(Level4Layout.MAIN_W + 1, Level4Layout.PLATFORM_Y, z)).getBlock() == com.kskeskin.backrooms.world.Level4ChunkGenerator.stateAt(layout, Level4Layout.MAIN_W + 1, Level4Layout.PLATFORM_Y, z).getBlock();
		boolean tracks = rail.is(net.minecraft.world.level.block.Blocks.ANVIL) && !sleeper.isAir() && noSleeper.isAir();
		sb.append(tracks && channel ? "L4_TRACKS_OK; " : "L4_TRACKS_BAD " + rail + " " + sleeper + " " + noSleeper + " channel=" + channel + "; ");
		// the overpass: floor 8 above the platform, gates, a light, top of the stairs
		int hz = layout.hallZ(0);
		boolean hall = l4.getBlockState(new BlockPos(0, Level4Layout.HALL_FLOOR_Y, hz + 3)).is(net.minecraft.world.level.block.Blocks.POLISHED_ANDESITE)
				&& l4.getBlockState(new BlockPos(4, Level4Layout.HALL_FLOOR_Y + 1, hz + Level4Layout.GATE_ROW)).is(ModBlocks.TICKET_GATE)
				&& l4.getBlockState(new BlockPos(0, Level4Layout.HALL_CEILING_Y, hz + 2)).is(ModBlocks.FLUORESCENT_LIGHT)
				&& l4.getBlockState(new BlockPos(Level4Layout.GREY_W, Level4Layout.HALL_FLOOR_Y, hz + Level4Layout.BAY_S)).getBlock() instanceof net.minecraft.world.level.block.StairBlock
				&& l4.getBlockState(new BlockPos(Level4Layout.GREY_W, Level4Layout.PLATFORM_Y + 4, hz + Level4Layout.BAY_S - 4)).is(net.minecraft.world.level.block.Blocks.POLISHED_ANDESITE)
				&& l4.getBlockState(new BlockPos(Level4Layout.HALL_W, Level4Layout.HALL_FLOOR_Y + 1, hz + 3)).is(ModBlocks.ROLLER_SHUTTER);
		sb.append(hall ? "L4_HALL_OK; " : "L4_HALL_BAD; ");
		Level4Layout.Exit n = layout.exitNorth(), so = layout.exitSouth();
		sb.append("exits ").append(n).append(' ').append(so);
		return sb.toString();
	}

	/** Testing: the north exit's first door. */
	static BlockPos debugExit() {
		Level4Layout.Exit e = LayoutHolder.level4().exitNorth();
		return e == null ? null : doorPos(e);
	}

	static String exitReport(MinecraftServer server) {
		ServerLevel l4 = server.getLevel(Backrooms.LEVEL_4);
		BlockPos top = debugExit();
		if (l4 == null || top == null) return "L4_EXITROOM_NONE";
		Level4Layout.Exit e = LayoutHolder.level4().exitWithDoor(top.getX(), top.getZ());
		int[] bd = e.bottomDoor();
		BlockPos bottom = new BlockPos(bd[0], bd[1], bd[2]);
		BlockPos inRoom = top.offset(e.out(), 0, 0);
		BlockPos firstStep = top.offset(2 * e.out(), -2, 0);
		boolean ok = l4.getBlockState(top).is(ModBlocks.FIRE_DOOR) && l4.getBlockState(bottom).is(ModBlocks.FIRE_DOOR)
				&& l4.getBlockState(inRoom).isAir() && l4.getBlockState(top.offset(-e.out(), 0, 0)).isAir()
				&& l4.getBlockState(firstStep).getBlock() instanceof net.minecraft.world.level.block.StairBlock
				&& bottom.getY() < Level4Layout.HALL_FLOOR_Y - 25
				&& !canOpen(l4, top) && !canOpen(l4, bottom);
		// keypad and code clock: locked until the clock's time is typed
		Level4Layout layout = LayoutHolder.level4();
		int[] k = layout.keypad(e);
		BlockPos kp = new BlockPos(k[0], k[1], k[2]);
		BlockPos clockPos = new BlockPos(Level4Layout.DIVIDER_X, 10, layout.hallZ(e.hall()) + Level4Layout.CLOCK_H);
		BlockState clock = l4.getBlockState(clockPos);
		String code = Keypads.code(e);
		boolean clockOk = clock.is(ModBlocks.CODE_CLOCK) && String.format("%02d%02d", clock.getValue(com.kskeskin.backrooms.block.CodeClockBlock.TIME) / 12,
				clock.getValue(com.kskeskin.backrooms.block.CodeClockBlock.TIME) % 12 * 5).equals(code);
		boolean keypadOk = l4.getBlockState(kp).is(ModBlocks.KEYPAD);
		if (keypadOk) l4.setBlock(kp, l4.getBlockState(kp).setValue(com.kskeskin.backrooms.block.KeypadBlock.LIGHT, com.kskeskin.backrooms.block.KeypadBlock.GREEN), 3);
		ok &= clockOk && keypadOk && canOpen(l4, top);
		return (ok ? "L4_EXITROOM_OK code " + code + " " : "L4_EXITROOM_BAD clock=" + clockOk + " " + clock + " keypad=" + keypadOk + " ") + top + " " + l4.getBlockState(top) + " bottom " + l4.getBlockState(bottom) + " room " + l4.getBlockState(inRoom);
	}
}
