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

import com.kskeskin.backrooms.ModAttachments;
import com.kskeskin.backrooms.net.StairwellPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import com.kskeskin.backrooms.block.FireDoorBlock;
import com.kskeskin.backrooms.world.LayoutHolder;
import com.kskeskin.backrooms.world.Level1Layout;

/**
 * Leaving Level 1: the stairwell behind the fire door.
 * <ul>
 *   <li>Players inside see how many of the players in Level 1 are in there (1/3, 2/3 ...); they can still walk out.</li>
 *   <li>When the last one has passed the door, it swings shut by itself (silently) and is locked for good.</li>
 *   <li>Only then can the door at the bottom of the stairs be opened; it stays open. Players go through it one by
 *       one into Level 2. Level 2 does not exist yet: for now the way on is still a wall.</li>
 * </ul>
 */
public final class Stairwell {
	private static final Set<UUID> SHOWING_COUNTER = new HashSet<>();
	private static final Map<UUID, Integer> TOLD_SOON = new HashMap<>();
	/** Players inside a stairwell right now (they hear neither the drips nor the light clicks). */
	private static final Set<UUID> INSIDE = new HashSet<>();

	private Stairwell() {
	}

	static void clear() {
		SHOWING_COUNTER.clear();
		TOLD_SOON.clear();
		INSIDE.clear();
	}

	public static boolean isInside(ServerPlayer p) {
		return INSIDE.contains(p.getUUID());
	}

	/** The upper door (lower half) of the stairwell in region r. */
	private static BlockPos topDoor(Level1Layout.Region r) {
		return new BlockPos(r.doorX, Level1Layout.FLOOR_Y + 1, r.doorZ);
	}

	private static BlockPos bottomDoor(Level1Layout.Region r) {
		int[] b = Level1Layout.bottomDoor(r);
		return new BlockPos(b[0], b[1], b[2]);
	}

	public static boolean isLocked(ServerLevel level, BlockPos top) {
		List<BlockPos> locked = level.getAttached(ModAttachments.LOCKED_STAIRWELLS);
		return locked != null && locked.contains(top);
	}

	/** May the fire door whose lower half is at {@code lower} be opened now? */
	public static boolean canOpen(ServerLevel level, BlockPos lower) {
		Level1Layout layout = LayoutHolder.level1();
		Level1Layout.Region r = layout.regionAt(lower.getX(), lower.getZ());
		if (!r.hasDoor()) return false;
		BlockPos top = topDoor(r);
		if (lower.equals(top)) return !isLocked(level, top) && Backrooms.isExitAllowed(level, top);
		if (lower.equals(bottomDoor(r))) return isLocked(level, top);
		return false;
	}

	/** Is the player inside a stairwell (past its upper door)? Returns the region's upper door, or null. */
	private static BlockPos stairwellOf(ServerPlayer p) {
		Level1Layout layout = LayoutHolder.level1();
		int part = layout.stairPart(p.getBlockX(), p.getBlockZ());
		if (part == Level1Layout.ST_NONE || part == Level1Layout.ST_DOOR) return null;
		int y = p.getBlockY();
		if (y < Level1Layout.BOTTOM_FLOOR_Y || y > Level1Layout.CEILING_Y) return null;
		Level1Layout.Region r = layout.regionAt(p.getBlockX(), p.getBlockZ());
		return topDoor(r);
	}

	static void tick(MinecraftServer server) {
		if (server.getTickCount() % 4 != 0) return;
		ServerLevel level = server.getLevel(Backrooms.LEVEL_1);
		if (level == null) return;
		List<ServerPlayer> inLevel = new ArrayList<>();
		Map<BlockPos, List<ServerPlayer>> inside = new HashMap<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			// quiet in the stairwell: tell the client when the player goes in or comes out
			boolean in = Backrooms.isInLevel1(p) && stairwellOf(p) != null;
			if (in != INSIDE.contains(p.getUUID())) {
				if (in) INSIDE.add(p.getUUID());
				else INSIDE.remove(p.getUUID());
				ServerPlayNetworking.send(p, new StairwellPayload(in));
			}
			if (!Backrooms.isInLevel1(p) || p.isSpectator() || !p.isAlive()) continue;
			inLevel.add(p);
			BlockPos top = stairwellOf(p);
			// everybody leaves through the same stairwell: the first one somebody steps into
			if (top != null && Backrooms.claimExit(server, level, top, p)) inside.computeIfAbsent(top, k -> new ArrayList<>()).add(p);
			stepIntoBottomDoor(server, level, p);
		}

		Set<UUID> now = new HashSet<>();
		for (Map.Entry<BlockPos, List<ServerPlayer>> e : inside.entrySet()) {
			BlockPos top = e.getKey();
			List<ServerPlayer> group = e.getValue();
			boolean locked = isLocked(level, top);
			if (!locked && inLevel.size() > 1) {
				for (ServerPlayer p : group) {
					now.add(p.getUUID());
					SilentCommands.run(server, "title " + p.getStringUUID() + " actionbar {\"text\":\"" + group.size() + "/" + inLevel.size() + "\"}");
				}
			}
			if (!locked && group.size() == inLevel.size()) lock(level, top);
		}
		for (UUID id : SHOWING_COUNTER) {
			if (now.contains(id)) continue;
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p != null) SilentCommands.run(server, "title " + p.getStringUUID() + " actionbar {\"text\":\"\"}");
		}
		SHOWING_COUNTER.clear();
		SHOWING_COUNTER.addAll(now);
	}

	/** Everyone is in: the upper door swings shut without a sound and is locked from now on. */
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

	/** Through the open lower door: on to Level 2 (not there yet). */
	private static void stepIntoBottomDoor(MinecraftServer server, ServerLevel level, ServerPlayer p) {
		Level1Layout layout = LayoutHolder.level1();
		if (layout.stairPart(p.getBlockX(), p.getBlockZ()) != Level1Layout.ST_BOTTOM_DOOR) return;
		int now = server.getTickCount();
		Integer last = TOLD_SOON.get(p.getUUID());
		if (last != null && now - last < 100) return;
		TOLD_SOON.put(p.getUUID(), now);
		SilentCommands.run(server, "title " + p.getStringUUID() + " actionbar {\"translate\":\"backrooms.level2.soon\"}");
	}

	/** Testing: the stairwell nearest to the arrival point, as {upper door, lower door}. */
	static BlockPos[] nearestForDebug() {
		Level1Layout layout = LayoutHolder.level1();
		Level1Layout.Region r = layout.region(1, 0);
		if (!r.hasDoor()) return null;
		return new BlockPos[]{topDoor(r), bottomDoor(r)};
	}
}
