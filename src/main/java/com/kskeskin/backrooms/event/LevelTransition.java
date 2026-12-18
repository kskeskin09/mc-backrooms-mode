package com.kskeskin.backrooms.event;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.world.LayoutHolder;
import com.kskeskin.backrooms.world.Level0ChunkGenerator;
import com.kskeskin.backrooms.world.Level0Layout;
import com.kskeskin.backrooms.world.Level1Layout;

/**
 * Leaving Level 0 (Kerem 2026-12-18): the exit is a door-sized patch of wallpaper, ringed in red with red arrows around
 * it, that can be walked into. The moment a player steps into it they are moved to Level 1 (the game shows its
 * loading screen for the new dimension); no white room, no white-out. Everyone uses the same exit: the first one
 * walked into is the group's, the others push you back out.
 */
public final class LevelTransition {
	/** Last time each player was pushed back out of an exit that isn't the group's (for the chat note). */
	private static final Map<UUID, Long> REFUSED = new HashMap<>();

	private LevelTransition() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(LevelTransition::tick);
		ServerTickEvents.END_SERVER_TICK.register(MotionLightDriver::tick);
		ServerTickEvents.END_SERVER_TICK.register(Stairwell::tick);
		Level2.init();
		Level3.init();
		Level4.init();
		Level5.init();
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			REFUSED.clear();
			FlickerDriver.clear();
			MotionLightDriver.clear();
			Stairwell.clear();
		});
	}

	/** The exit door {x, z, intoX, intoZ} whose walk-through wall the player's box has entered, or null. */
	private static int[] enteredExit(ServerPlayer p) {
		int[] d = LayoutHolder.get().exitDoor(p.getBlockX(), p.getBlockZ());
		if (d == null) return null;
		AABB wall = new AABB(d[0], Level0ChunkGenerator.FLOOR_Y + 1, d[1], d[0] + 1, Level0ChunkGenerator.FLOOR_Y + 3, d[1] + 1);
		return p.getBoundingBox().intersects(wall) ? d : null;
	}

	private static void tick(MinecraftServer server) {
		ServerLevel level0 = server.getLevel(Backrooms.LEVEL_0);
		if (level0 == null) return;
		for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
			if (p.level() != level0 || p.isSpectator() || !p.isAlive()) continue;
			int[] d = enteredExit(p);
			if (d == null) continue;
			BlockPos door = new BlockPos(d[0], Level0ChunkGenerator.FLOOR_Y + 1, d[1]);
			if (Backrooms.claimExit(server, level0, door, p)) {
				BackroomsMod.LOGGER.info("{} walked through the Level 0 exit at {}", p.getName().getString(), door);
				arrive(server, p);
			} else {
				// somebody already went through another exit: everyone leaves through that one
				Backrooms.snap(p, new Vec3(d[0] + 0.5 - 1.2 * d[2], Level0ChunkGenerator.FLOOR_Y + 1, d[1] + 0.5 - 1.2 * d[3]));
				long now = server.getTickCount();
				Long last = REFUSED.get(p.getUUID());
				if (last == null || now - last > 60) {
					REFUSED.put(p.getUUID(), now);
					Notices.translated(p, "backrooms.exit_elsewhere_wall");
				}
			}
		}
	}

	/** Into Level 1, in front of the Level 0 wall patch in the garage, beside whoever is already there. */
	private static void arrive(MinecraftServer server, ServerPlayer player) {
		ServerLevel level1 = server.getLevel(Backrooms.LEVEL_1);
		int already = 0;
		if (level1 != null) for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.level() == level1) already++;
		Level1Layout.Spot s = Level1Arrival.spots(server, already, 1).get(0);
		Backrooms.sendToLevel1(server, player, new Vec3(s.x() + 0.5, Level1Layout.FLOOR_Y + 1, s.z() + 0.5), s.yaw(), true);
	}

	/** Someone who was dead while the others went through: into Level 1 beside them. */
	public static void arriveLate(MinecraftServer server, ServerPlayer player) {
		arrive(server, player);
	}

	/** Testing: straight into Level 1, as if through the exit. */
	public static void forceStart(MinecraftServer server, List<ServerPlayer> players) {
		for (ServerPlayer p : players) arrive(server, p);
	}

	/** Level 0's exit nearest to the player, as {x, z, intoX, intoZ} (for /backrooms exit). */
	static int[] nearestExit(int x, int z) {
		Level0Layout layout = LayoutHolder.get();
		int[] best = null;
		long bestD = Long.MAX_VALUE;
		for (int r = 0; r <= 6; r++) {
			for (int i = -r; i <= r; i++) {
				for (int j = -r; j <= r; j++) {
					if (Math.max(Math.abs(i), Math.abs(j)) != r) continue;
					int[] d = layout.exitDoor(x + i * Level0Layout.REGION, z + j * Level0Layout.REGION);
					if (d == null) continue;
					long dd = (long) (d[0] - x) * (d[0] - x) + (long) (d[1] - z) * (d[1] - z);
					if (dd < bestD) {
						bestD = dd;
						best = d;
					}
				}
			}
			if (best != null && bestD <= (long) r * Level0Layout.REGION * r * Level0Layout.REGION) break;
		}
		return best;
	}
}
