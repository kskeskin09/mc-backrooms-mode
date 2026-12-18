package com.kskeskin.backrooms.event;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import com.kskeskin.backrooms.ModAttachments;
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
		ServerTickEvents.END_SERVER_TICK.register(Stairwell::tick);
		ServerTickEvents.END_SERVER_TICK.register(Level1Arrival::tick);
		Level2.init();
		Level3.init();
		Level4.init();
		Level5.init();
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			SHOWING_COUNTER.clear();
			moving = null;
			MotionLightDriver.clear();
			Stairwell.clear();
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

		ServerLevel level0 = server.getLevel(Backrooms.LEVEL_0);
		if (level0 == null) return;
		List<ServerPlayer> inLevel = new ArrayList<>();
		List<ServerPlayer> inside = new ArrayList<>();
		BlockPos door = null;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!Backrooms.isInLevel0(p) || p.isSpectator() || !p.isAlive()) continue;
			inLevel.add(p);
			if (!inWhiteRoom(p)) continue;
			// everybody leaves through the same door: the first room somebody steps into
			int[] d = LayoutHolder.get().exitDoor(p.getBlockX(), p.getBlockZ());
			if (d != null && Backrooms.claimExit(server, level0, new BlockPos(d[0], Level0ChunkGenerator.FLOOR_Y + 1, d[1]), p)) {
				inside.add(p);
				door = new BlockPos(d[0], Level0ChunkGenerator.FLOOR_Y + 1, d[1]);
			}
		}

		// counter for the people waiting in the room; cleared for whoever walks out
		Set<UUID> now = new HashSet<>();
		for (ServerPlayer p : inside) {
			now.add(p.getUUID());
			if (inLevel.size() > 1) {
				Notices.counter(p, inside.size(), inLevel.size());
			}
		}
		for (UUID id : SHOWING_COUNTER) {
			if (now.contains(id)) continue;
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p != null) Notices.clearCounter(p);
		}
		SHOWING_COUNTER.clear();
		SHOWING_COUNTER.addAll(now);

		if (!inside.isEmpty() && inside.size() == inLevel.size()) {
			level0.removeAttached(ModAttachments.CHOSEN_EXIT);
			// like every other level (Kerem): once the last one is in, the door swings shut and stays locked
			if (door != null) lock(level0, door);
			start(server, inside);
		}
	}

	/** Shuts the exit door (lower half at {@code lower}) without a sound and locks it for good. */
	private static void lock(ServerLevel level, BlockPos lower) {
		java.util.List<BlockPos> locked = new ArrayList<>();
		java.util.List<BlockPos> old = level.getAttached(ModAttachments.LOCKED_STAIRWELLS);
		if (old != null) locked.addAll(old);
		locked.add(lower);
		level.setAttached(ModAttachments.LOCKED_STAIRWELLS, locked);
		for (BlockPos at : new BlockPos[]{lower, lower.above()}) {
			net.minecraft.world.level.block.state.BlockState st = level.getBlockState(at);
			if (st.getBlock() instanceof com.kskeskin.backrooms.block.ExitDoorBlock && st.getValue(net.minecraft.world.level.block.DoorBlock.OPEN)) {
				level.setBlock(at, st.setValue(net.minecraft.world.level.block.DoorBlock.OPEN, false), 2);
			}
		}
	}

	/** Has this Level 0 exit door (lower half) been locked behind the players? */
	public static boolean isLocked(ServerLevel level, BlockPos lower) {
		java.util.List<BlockPos> locked = level.getAttached(ModAttachments.LOCKED_STAIRWELLS);
		return locked != null && locked.contains(lower);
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
		// everyone wakes up in the white room behind Level 1's dark oak door (Kerem)
		List<Level1Layout.Spot> spots = Level1Arrival.spots(server, 0, Math.max(1, players.size()));
		for (int i = 0; i < players.size(); i++) {
			Level1Layout.Spot s = spots.get(i);
			Backrooms.sendToLevel1(server, players.get(i), new Vec3(s.x() + 0.5, Level1Layout.FLOOR_Y + 1, s.z() + 0.5), s.yaw(), true);
		}
	}

	/** Someone who was dead while the others went through: into Level 1 beside them. */
	public static void arriveLate(MinecraftServer server, ServerPlayer player) {
		ServerLevel level1 = server.getLevel(Backrooms.LEVEL_1);
		int already = 0;
		if (level1 != null) for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.level() == level1) already++;
		Level1Layout.Spot s = Level1Arrival.spots(server, already, 1).get(0);
		Backrooms.sendToLevel1(server, player, new Vec3(s.x() + 0.5, Level1Layout.FLOOR_Y + 1, s.z() + 0.5), s.yaw(), true);
	}

	/** Testing: start the transition for these players right now. */
	public static void forceStart(MinecraftServer server, List<ServerPlayer> players) {
		if (moving == null && !players.isEmpty()) start(server, players);
	}
}
