package com.kskeskin.backrooms.event;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.net.TransitionPayload;
import com.kskeskin.backrooms.world.LayoutHolder;
import com.kskeskin.backrooms.world.Level0ChunkGenerator;
import com.kskeskin.backrooms.world.Level1Layout;
import com.kskeskin.backrooms.world.WhiteRoom;

/**
 * Leaving Level 0 through an exit door: the white room behind it.
 * <ul>
 *   <li>Singleplayer (one player in the level): stepping into the room starts the transition at once.</li>
 *   <li>Multiplayer: everyone inside sees how many of the players in the level are in the room (1/3, 2/3 ...);
 *       anyone can still walk out again. When all of them are inside, the transition starts.</li>
 *   <li>Transition: the room glows brighter and the hum rises until the screen is completely white
 *       (client side, see TransitionPayload), then everyone wakes up in Level 1, side by side along a wall,
 *       and the white fades away. There is no way back.</li>
 * </ul>
 */
public final class LevelTransition {
	/** Ticks from the start of the glow until the screen is fully white and the players are moved. */
	public static final int RISE_TICKS = 60;

	private static final Set<UUID> SHOWING_COUNTER = new HashSet<>();
	private static List<UUID> moving = null;
	private static int age;

	private LevelTransition() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(LevelTransition::tick);
		ServerTickEvents.END_SERVER_TICK.register(MotionLightDriver::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			SHOWING_COUNTER.clear();
			moving = null;
			MotionLightDriver.clear();
		});
	}

	/** Is the player standing inside a white room of Level 0? */
	public static boolean inWhiteRoom(ServerPlayer p) {
		if (!Backrooms.isInLevel0(p)) return false;
		int y = p.getBlockY();
		if (y <= Level0ChunkGenerator.FLOOR_Y || y >= Level0ChunkGenerator.CEILING_Y) return false;
		return LayoutHolder.get().roomPart(p.getBlockX(), p.getBlockZ()) == WhiteRoom.INTERIOR;
	}

	private static void tick(MinecraftServer server) {
		if (moving != null) {
			age++;
			if (age >= RISE_TICKS) finish(server);
			return;
		}
		if (server.getTickCount() % 4 != 0) return;

		List<ServerPlayer> inLevel = new ArrayList<>();
		List<ServerPlayer> inside = new ArrayList<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!Backrooms.isInLevel0(p) || p.isSpectator() || !p.isAlive()) continue;
			inLevel.add(p);
			if (inWhiteRoom(p)) inside.add(p);
		}

		// counter for the people waiting in the room; cleared for whoever walks out
		Set<UUID> now = new HashSet<>();
		for (ServerPlayer p : inside) {
			now.add(p.getUUID());
			if (inLevel.size() > 1) {
				SilentCommands.run(server, "title " + p.getStringUUID() + " actionbar {\"text\":\"" + inside.size() + "/" + inLevel.size() + "\"}");
			}
		}
		for (UUID id : SHOWING_COUNTER) {
			if (now.contains(id)) continue;
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p != null) SilentCommands.run(server, "title " + p.getStringUUID() + " actionbar {\"text\":\"\"}");
		}
		SHOWING_COUNTER.clear();
		SHOWING_COUNTER.addAll(now);

		if (!inside.isEmpty() && inside.size() == inLevel.size()) start(server, inside);
	}

	private static void start(MinecraftServer server, List<ServerPlayer> players) {
		moving = new ArrayList<>();
		age = 0;
		for (ServerPlayer p : players) {
			moving.add(p.getUUID());
			ServerPlayNetworking.send(p, new TransitionPayload(0));
		}
		SHOWING_COUNTER.clear();
		BackroomsMod.LOGGER.info("White room: {} player(s) leaving Level 0", players.size());
	}

	private static void finish(MinecraftServer server) {
		List<ServerPlayer> players = new ArrayList<>();
		for (UUID id : moving) {
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p != null) players.add(p);
		}
		moving = null;
		List<Level1Layout.Spot> spots = LayoutHolder.level1().arrival(Math.max(1, players.size()));
		for (int i = 0; i < players.size(); i++) {
			Level1Layout.Spot s = spots.get(i);
			Backrooms.sendToLevel1(server, players.get(i), new Vec3(s.x() + 0.5, Level1Layout.FLOOR_Y + 1, s.z() + 0.5), s.yaw(), true);
		}
	}

	/** Testing: start the transition for these players right now. */
	public static void forceStart(MinecraftServer server, List<ServerPlayer> players) {
		if (moving == null && !players.isEmpty()) start(server, players);
	}
}
