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
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import com.kskeskin.backrooms.ModAttachments;
import com.kskeskin.backrooms.ModBlocks;
import com.kskeskin.backrooms.block.FireDoorBlock;
import com.kskeskin.backrooms.net.SirenPayload;
import com.kskeskin.backrooms.world.CitySchematic;
import com.kskeskin.backrooms.world.LayoutHolder;
import com.kskeskin.backrooms.world.Level2City;

/**
 * Level 2, the endless snowy city.
 * <ul>
 *   <li>Players come down the Level 1 stairwell and simply appear at the arrival point (side by side).</li>
 *   <li>Building entrance and stairwell doors, trapdoors and gates work. Flat (spruce) doors are locked.
 *       Beds, levers, buttons, furnaces ... can't be used, so nothing changes the city (see also the Level 2 mixins).</li>
 *   <li>Once everybody has arrived, an air-raid siren wails from the exit flat; it is heard all over the city, very
 *       faint far away and louder closer by. It stops for whoever has stepped into the flat.</li>
 *   <li>The exit flat has a fire door. The first player to step in chooses it for the group ("x bir çıkış buldu").
 *       In it, the bathroom's fire door leads to a spiral staircase down into a basement. Players down there see x/n;
 *       when the last one is in, the bathroom door shuts by itself (silently) and is locked for good. Only then does
 *       the fire door at the bottom open. Level 3 does not exist yet: behind it there is only a wall.</li>
 * </ul>
 */
public final class Level2 {
	/** Ticks after the last player has arrived before the siren starts. */
	private static final int SIREN_DELAY = 100;

	private static final Set<UUID> SHOWING_COUNTER = new HashSet<>();
	private static final Map<UUID, Boolean> SIREN_SENT = new HashMap<>();
	private static final Map<UUID, Integer> TOLD_SOON = new HashMap<>();
	private static int allArrivedFor;

	private Level2() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Level2::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			SHOWING_COUNTER.clear();
			SIREN_SENT.clear();
			TOLD_SOON.clear();
			allArrivedFor = 0;
		});
	}

	/** Through the open lower door of the Level 1 stairwell: appear in Level 2. */
	public static void arrive(MinecraftServer server, ServerPlayer player) {
		ServerLevel level2 = server.getLevel(Backrooms.LEVEL_2);
		int already = 0;
		if (level2 != null) {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.level() == level2) already++;
		}
		Level2City.Spot s = Level2City.arrival(already);
		Backrooms.sendToLevel2(server, player, new Vec3(s.x() + 0.5, s.y(), s.z() + 0.5), s.yaw(), true);
	}

	/** Right-clicking a block in Level 2. */
	public static InteractionResult useBlock(Player player, Level level, BlockHitResult hit) {
		BlockState state = level.getBlockState(hit.getBlockPos());
		Block block = state.getBlock();
		if (block instanceof FireDoorBlock) return InteractionResult.PASS;
		if (block instanceof DoorBlock) {
			if (!state.is(Blocks.SPRUCE_DOOR)) return InteractionResult.PASS;
			// somebody's flat: locked
			if (!level.isClientSide() && level.getServer() != null) {
				BlockPos p = hit.getBlockPos();
				SilentCommands.run(level.getServer(), "title " + player.getStringUUID()
						+ " actionbar {\"translate\":\"block.backrooms.exit_door.locked\"}");
				SilentCommands.run(level.getServer(), "playsound minecraft:block.wooden_door.close block " + player.getStringUUID()
						+ " " + p.getX() + " " + p.getY() + " " + p.getZ() + " 0.6 1.6");
			}
			return InteractionResult.FAIL;
		}
		if (block instanceof TrapDoorBlock || block instanceof FenceGateBlock) return InteractionResult.PASS;
		return InteractionResult.FAIL;
	}

	private static BlockPos pos(int[] p) {
		return new BlockPos(p[0], p[1], p[2]);
	}

	public static boolean isLocked(ServerLevel level, BlockPos top) {
		List<BlockPos> locked = level.getAttached(ModAttachments.LOCKED_STAIRWELLS);
		return locked != null && locked.contains(top);
	}

	/** May the fire door whose lower half is at {@code lower} be opened now? */
	public static boolean canOpen(ServerLevel level, BlockPos lower) {
		Level2City city = LayoutHolder.level2();
		int[] flat = city.flatDoorNear(lower.getX(), lower.getZ());
		if (flat == null) return false;
		BlockPos flatDoor = pos(flat);
		BlockPos top = pos(city.topDoorNear(lower.getX(), lower.getZ()));
		if (lower.equals(flatDoor)) return Backrooms.isExitAllowed(level, flatDoor);
		if (lower.equals(top)) return !isLocked(level, top) && Backrooms.isExitAllowed(level, flatDoor);
		if (lower.equals(pos(city.bottomDoorNear(lower.getX(), lower.getZ())))) return isLocked(level, top);
		return false;
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 4 != 0) return;
		ServerLevel level = server.getLevel(Backrooms.LEVEL_2);
		if (level == null) return;
		Level2City city = LayoutHolder.level2();
		List<ServerPlayer> inLevel = new ArrayList<>();
		Map<BlockPos, List<ServerPlayer>> down = new HashMap<>();
		boolean othersBehind = false;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (Backrooms.isBound(p) && (Backrooms.isInLevel0(p) || Backrooms.isInLevel1(p))) othersBehind = true;
			if (!Backrooms.isInLevel2(p) || p.isSpectator() || !p.isAlive()) continue;
			inLevel.add(p);
			int x = p.getBlockX(), y = p.getBlockY(), z = p.getBlockZ();
			boolean inFlat = city.inExitApartment(x, y, z);
			boolean inStairs = city.inStairwell(x, y, z);
			if (inFlat || inStairs) {
				if (!Boolean.TRUE.equals(p.getAttached(ModAttachments.SIREN_SILENCED))) p.setAttached(ModAttachments.SIREN_SILENCED, true);
				// everybody leaves through the same flat: the first one somebody steps into
				BlockPos flat = pos(city.flatDoorNear(x, z));
				if (Backrooms.claimExit(server, level, flat, p) && inStairs) {
					down.computeIfAbsent(pos(city.topDoorNear(x, z)), k -> new ArrayList<>()).add(p);
				}
			}
			atBottomDoor(server, level, city, p);
		}

		// counter for the people in the stairwell; when everyone is in, the bathroom door shuts and locks
		Set<UUID> now = new HashSet<>();
		for (Map.Entry<BlockPos, List<ServerPlayer>> e : down.entrySet()) {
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

		siren(city, inLevel, othersBehind);
	}

	/** Everyone is down: the bathroom door swings shut without a sound and is locked from now on. */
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

	/** Through the open bottom door: Level 3 is not there yet. */
	private static void atBottomDoor(MinecraftServer server, ServerLevel level, Level2City city, ServerPlayer p) {
		int[] b = city.bottomDoorNear(p.getBlockX(), p.getBlockZ());
		if (b == null || p.getBlockX() != b[0] || p.getBlockZ() != b[2] || Math.abs(p.getBlockY() - b[1]) > 1) return;
		int now = server.getTickCount();
		Integer last = TOLD_SOON.get(p.getUUID());
		if (last != null && now - last < 100) return;
		TOLD_SOON.put(p.getUUID(), now);
		SilentCommands.run(server, "title " + p.getStringUUID() + " actionbar {\"translate\":\"backrooms.level3.soon\"}");
	}

	/** The siren: on once everybody is in Level 2 (after a short pause), off for whoever has found the flat. */
	private static void siren(Level2City city, List<ServerPlayer> inLevel, boolean othersBehind) {
		allArrivedFor = !inLevel.isEmpty() && !othersBehind ? allArrivedFor + 4 : 0;
		double[] src = city.sirenSource();
		Set<UUID> present = new HashSet<>();
		for (ServerPlayer p : inLevel) {
			present.add(p.getUUID());
			boolean on = src != null && allArrivedFor >= SIREN_DELAY && !Boolean.TRUE.equals(p.getAttached(ModAttachments.SIREN_SILENCED));
			if (Boolean.valueOf(on).equals(SIREN_SENT.get(p.getUUID()))) continue;
			SIREN_SENT.put(p.getUUID(), on);
			CitySchematic c = CitySchematic.get();
			ServerPlayNetworking.send(p, src == null ? new SirenPayload(false, 0, 0, 0, 1, 1)
					: new SirenPayload(on, src[0], src[1], src[2], c.width, c.length));
		}
		// left the level (or logged out): send again next time
		SIREN_SENT.keySet().retainAll(present);
	}

	/** Checks for the CI smoke test (/backrooms debug level2). */
	static String report(MinecraftServer server) {
		ServerLevel l2 = server.getLevel(Backrooms.LEVEL_2);
		if (l2 == null) return "L2_MISSING";
		StringBuilder sb = new StringBuilder();
		CitySchematic c = CitySchematic.get();
		sb.append("L2_CITY ").append(c.width).append('x').append(c.height).append('x').append(c.length)
				.append(" exits=").append(c.exits.size()).append("; ");
		boolean spawnOk = true;
		for (int i = 0; i < 3; i++) {
			Level2City.Spot s = Level2City.arrival(i);
			BlockPos p = new BlockPos(s.x(), s.y(), s.z());
			spawnOk &= l2.getBlockState(p).isAir() && l2.getBlockState(p.above()).isAir() && !l2.getBlockState(p.below()).isAir();
		}
		sb.append(spawnOk ? "L2_SPAWN_OK; " : "L2_SPAWN_BAD; ");
		// the city repeats: the same block one city-width further east
		BlockPos a = new BlockPos(Level2City.SPAWN_X, 3, Level2City.SPAWN_Z);
		boolean wraps = !l2.getBlockState(a).isAir() && l2.getBlockState(a).equals(l2.getBlockState(a.offset(-c.width, 0, 0)));
		sb.append(wraps ? "L2_WRAP_OK; " : "L2_WRAP_BAD " + l2.getBlockState(a) + "; ");
		// signs and beds need their block entity, or they are invisible (a wall sign stands at 386 14 67 in the city)
		BlockPos sign = new BlockPos(386, 14, 67);
		sb.append(l2.getBlockEntity(sign) != null ? "L2_BE_OK; " : "L2_BE_BAD " + l2.getBlockState(sign) + "; ");
		Level2City city = LayoutHolder.level2();
		CitySchematic.Exit e = city.exit();
		if (e == null) return sb.append("L2_NO_EXIT").toString();
		BlockPos flat = pos(city.flatDoorNear(0, 0));
		BlockPos top = pos(city.topDoorNear(0, 0));
		BlockPos bottom = pos(city.bottomDoorNear(0, 0));
		boolean doors = l2.getBlockState(flat).is(ModBlocks.FIRE_DOOR) && l2.getBlockState(top).is(ModBlocks.FIRE_DOOR)
				&& l2.getBlockState(bottom).is(ModBlocks.FIRE_DOOR)
				&& city.inExitApartment(e.x() + e.intoX(), e.y(), e.z() + e.intoZ());
		sb.append(doors ? "L2_EXIT_OK " : "L2_EXIT_BAD ").append(flat).append(' ').append(l2.getBlockState(flat))
				.append(" top=").append(top).append(' ').append(l2.getBlockState(top)).append(" bottom=").append(bottom).append(' ').append(l2.getBlockState(bottom)).append("; ");
		// walk the spiral: every step a stair with 3 blocks of air above it, ending on the basement floor
		boolean stairs = true;
		int[][] cyc = {{1, 0}, {2, 0}, {2, 1}, {1, 1}};
		for (int k = 1; k <= Level2City.STEPS; k++) {
			int[] o = cyc[(k - 1) % 4];
			BlockPos s = new BlockPos(e.roomX() + o[0] * e.roomIntoX() + o[1] * e.sideX(), e.y() - 1 - k,
					e.roomZ() + o[0] * e.roomIntoZ() + o[1] * e.sideZ());
			stairs &= l2.getBlockState(s).is(ModBlocks.GARAGE_STAIRS) && l2.getBlockState(s.above()).getCollisionShape(l2, s.above()).isEmpty()
					&& l2.getBlockState(s.above(2)).getCollisionShape(l2, s.above(2)).isEmpty() && l2.getBlockState(s.above(3)).getCollisionShape(l2, s.above(3)).isEmpty();
		}
		BlockPos floor = new BlockPos(e.roomX() - e.roomIntoX(), Level2City.BASEMENT_FLOOR, e.roomZ() - e.roomIntoZ());
		stairs &= l2.getBlockState(floor).is(ModBlocks.GARAGE_FLOOR) && l2.getBlockState(floor.above()).isAir();
		sb.append(stairs ? "L2_STAIRS_OK" : "L2_STAIRS_BAD");
		sb.append(canOpen(l2, flat) && canOpen(l2, top) && !canOpen(l2, bottom) ? " L2_LOCKS_OK" : " L2_LOCKS_BAD");
		return sb.toString();
	}
}
