package com.kskeskin.backrooms.event;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.ModAttachments;
import com.kskeskin.backrooms.block.ExitDoorBlock;
import com.kskeskin.backrooms.world.LayoutHolder;
import com.kskeskin.backrooms.world.Level1Layout;

/**
 * Arriving in Level 1 (Kerem 2026-12-18): everyone wakes up in a white room like the one they left Level 0
 * through, and walks into the garage through a dark oak door. Once everybody in Level 1 is out, the door swings shut
 * by itself (silently) and is locked for good. From then on Level 1's spawn point is right in front of that door.
 */
public final class Level1Arrival {
	private Level1Arrival() {
	}

	private static BlockPos door() {
		int[] a = LayoutHolder.level1().arrivalDoor();
		return new BlockPos(a[0], Level1Layout.FLOOR_Y + 1, a[1]);
	}

	/** Does this world have the room (worlds made before 0.14.3 don't)? */
	public static boolean built(ServerLevel level1) {
		return level1.getBlockState(door()).getBlock() instanceof ExitDoorBlock;
	}

	public static boolean isDoor(BlockPos lower) {
		return lower.equals(door());
	}

	public static boolean locked(ServerLevel level1) {
		return LevelTransition.isLocked(level1, door());
	}

	private static boolean inRoom(int x, int y, int z) {
		return y > Level1Layout.FLOOR_Y && y < Level1Layout.CEILING_Y
				&& LayoutHolder.level1().column(x, z) == Level1Layout.Column.ARRIVAL_ROOM;
	}

	public static boolean inRoom(ServerPlayer p) {
		return Backrooms.isInLevel1(p) && inRoom(p.getBlockX(), p.getBlockY(), p.getBlockZ());
	}

	/**
	 * Where the players coming into Level 1 now wake up, from the {@code first}th on: in the white room while its
	 * door is still open to them, in front of the door once it is locked (old worlds: along a parking wall).
	 */
	public static List<Level1Layout.Spot> spots(MinecraftServer server, int first, int count) {
		ServerLevel level1 = server.getLevel(Backrooms.LEVEL_1);
		Level1Layout layout = LayoutHolder.level1();
		List<Level1Layout.Spot> all;
		if (level1 != null && built(level1)) {
			all = locked(level1) ? layout.arrivalOutsideSpots(first + count) : layout.arrivalRoomSpots(first + count);
		} else {
			all = layout.arrival(first + count);
		}
		return new ArrayList<>(all.subList(Math.min(first, all.size()), all.size()));
	}

	/** Once the room is locked, a spawn point inside it moves out in front of the door. */
	public static void fixSpawn(MinecraftServer server, ServerPlayer p) {
		BlockPos l1 = p.getAttached(ModAttachments.LEVEL1_SPAWN);
		if (l1 == null || !inRoom(l1.getX(), l1.getY(), l1.getZ())) return;
		ServerLevel level1 = server.getLevel(Backrooms.LEVEL_1);
		if (level1 == null || !locked(level1)) return;
		Level1Layout.Spot s = LayoutHolder.level1().arrivalOutsideSpots(1).get(0);
		BlockPos out = new BlockPos(s.x(), Level1Layout.FLOOR_Y + 1, s.z());
		p.setAttached(ModAttachments.LEVEL1_SPAWN, out);
		p.setAttached(ModAttachments.LEVEL1_SPAWN_YAW, s.yaw());
		if (Backrooms.isInLevel1(p)) Backrooms.setRespawn(server, p, Backrooms.LEVEL_1, Vec3.atBottomCenterOf(out));
	}

	static void tick(MinecraftServer server) {
		if (server.getTickCount() % 4 != 0) return;
		ServerLevel level1 = server.getLevel(Backrooms.LEVEL_1);
		if (level1 == null) return;
		List<ServerPlayer> here = new ArrayList<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (p.level() == level1 && !p.isSpectator() && p.isAlive()) here.add(p);
		}
		if (here.isEmpty() || !built(level1)) return;
		BlockPos lower = door();
		if (locked(level1)) {
			// shut behind everyone: nobody wakes up in there any more (a respawn that still lands inside walks out)
			for (ServerPlayer p : here) {
				if (!inRoom(p)) continue;
				Level1Layout.Spot s = LayoutHolder.level1().arrivalOutsideSpots(1).get(0);
				p.teleport(new net.minecraft.world.level.portal.TeleportTransition(level1, new Vec3(s.x() + 0.5, Level1Layout.FLOOR_Y + 1, s.z() + 0.5),
						Vec3.ZERO, s.yaw(), 0.0F, net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING));
				fixSpawn(server, p);
			}
			return;
		}
		BlockState st = level1.getBlockState(lower);
		if (!(st.getBlock() instanceof ExitDoorBlock) || !st.getValue(DoorBlock.OPEN)) return;
		for (ServerPlayer p : here) if (inRoom(p)) return;
		// everybody is out: the door swings shut by itself, silently, and stays locked
		List<BlockPos> locked = new ArrayList<>();
		List<BlockPos> old = level1.getAttached(ModAttachments.LOCKED_STAIRWELLS);
		if (old != null) locked.addAll(old);
		locked.add(lower);
		level1.setAttached(ModAttachments.LOCKED_STAIRWELLS, locked);
		for (BlockPos at : new BlockPos[]{lower, lower.above()}) {
			BlockState s = level1.getBlockState(at);
			if (s.getBlock() instanceof ExitDoorBlock && s.getValue(DoorBlock.OPEN)) level1.setBlock(at, s.setValue(DoorBlock.OPEN, false), 2);
		}
		for (ServerPlayer p : server.getPlayerList().getPlayers()) fixSpawn(server, p);
		BackroomsMod.LOGGER.info("Level 1 arrival room locked behind {} player(s)", here.size());
	}
}
