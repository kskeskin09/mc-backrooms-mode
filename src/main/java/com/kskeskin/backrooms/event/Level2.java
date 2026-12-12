package com.kskeskin.backrooms.event;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import com.kskeskin.backrooms.ModBlocks;
import com.kskeskin.backrooms.block.ExitDoorBlock;
import com.kskeskin.backrooms.world.CitySchematic;
import com.kskeskin.backrooms.world.LayoutHolder;
import com.kskeskin.backrooms.world.Level2City;

/**
 * Level 2, the endless snowy city.
 * <ul>
 *   <li>Players come down the Level 1 stairwell and simply appear on the road (side by side).</li>
 *   <li>Building entrance and stairwell doors, trapdoors and gates work. Apartment (spruce) doors are locked,
 *       except the exit: one apartment door per world, a dark oak exit door, at the same spot in every copy of the city.</li>
 *   <li>Beds, levers, buttons, furnaces ... can't be used, so nothing changes the city (see also the Level 2 mixins).</li>
 *   <li>Exit: the first player to step into the apartment behind it chooses it for the group ("x bir çıkış buldu");
 *       the others see x/n while they wait inside. Level 3 doesn't exist yet: once everyone is in, they are told so.</li>
 * </ul>
 */
public final class Level2 {
	private static final Set<UUID> SHOWING_COUNTER = new HashSet<>();

	private Level2() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Level2::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> SHOWING_COUNTER.clear());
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
		if (block instanceof ExitDoorBlock) return InteractionResult.PASS;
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

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 4 != 0) return;
		ServerLevel level = server.getLevel(Backrooms.LEVEL_2);
		if (level == null) return;
		Level2City city = LayoutHolder.level2();
		List<ServerPlayer> inLevel = new ArrayList<>();
		List<ServerPlayer> inside = new ArrayList<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!Backrooms.isInLevel2(p) || p.isSpectator() || !p.isAlive()) continue;
			inLevel.add(p);
			if (!city.inExitApartment(p.getBlockX(), p.getBlockY(), p.getBlockZ())) continue;
			int[] d = city.exitDoorNear(p.getBlockX(), p.getBlockZ());
			if (d != null && Backrooms.claimExit(server, level, new BlockPos(d[0], d[1], d[2]), p)) inside.add(p);
		}
		boolean all = !inside.isEmpty() && inside.size() == inLevel.size();
		Set<UUID> now = new HashSet<>();
		for (ServerPlayer p : inside) {
			now.add(p.getUUID());
			if (all) {
				if (server.getTickCount() % 80 == 0) {
					SilentCommands.run(server, "title " + p.getStringUUID() + " actionbar {\"translate\":\"backrooms.level3.soon\"}");
				}
			} else if (inLevel.size() > 1) {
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
		CitySchematic.Exit e = LayoutHolder.level2().exit();
		if (e != null) {
			BlockPos d = new BlockPos(e.x(), e.y(), e.z());
			boolean ok = l2.getBlockState(d).is(ModBlocks.EXIT_DOOR) && l2.getBlockState(d.above()).is(ModBlocks.EXIT_DOOR)
					&& LayoutHolder.level2().inExitApartment(e.x() + e.intoX(), e.y(), e.z() + e.intoZ());
			sb.append(ok ? "L2_EXIT_OK " : "L2_EXIT_BAD ").append(d).append(' ').append(l2.getBlockState(d));
		} else {
			sb.append("L2_NO_EXIT");
		}
		return sb.toString();
	}
}
