package com.kskeskin.backrooms.event;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import java.util.Collections;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import com.kskeskin.backrooms.flashlight.FlashlightContent;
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
 *   <li>The dark oak entrance doors open and close freely (into a one block vestibule); every other door, trapdoor and gate is locked.
 *       The exit's fire doors and the supply barrel can be used. Nothing changes the city (see the Level 2 mixins).</li>
 *   <li>At the arrival point: a barrel with "STAY TOGETHER" on it, a flashlight and a battery per player inside.</li>
 *   <li>Once everybody has arrived, an air-raid siren wails from the exit; it is heard all over the city, very
 *       faint far away and louder closer by. Down the exit's stairs it is at its loudest, and only stops in Level 3.</li>
 *   <li>Behind one dark oak door, the vestibule has a fire door. Whoever opens it first chooses this exit for the
 *       group ("x bir çıkış buldu"); other exits stay shut. A spiral staircase goes down into a 3x3 basement. Players
 *       down there see x/n; when the last one is in, the top door shuts by itself (silently) and is locked for good.
 *       Only then does the fire door at the bottom open; through it, one by one, into Level 3.</li>
 * </ul>
 */
public final class Level2 {
	/** Ticks after the last player has arrived before the siren starts. */
	private static final int SIREN_DELAY = 40;

	private static final java.util.Random RANDOM = new java.util.Random();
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
		if (level2 != null) placeBarrel(server, level2);
		Level2City.Spot s = Level2City.arrival(already);
		Backrooms.sendToLevel2(server, player, new Vec3(s.x() + 0.5, s.y(), s.z() + 0.5), s.yaw(), true);
	}

	/**
	 * The first time anyone arrives: a barrel right in front of the arrival spots with "STAY TOGETHER" on it and a
	 * flashlight and a battery for every player (scattered over the slots). Only at the real arrival point.
	 */
	private static void placeBarrel(MinecraftServer server, ServerLevel level) {
		if (Boolean.TRUE.equals(level.getAttached(ModAttachments.LEVEL2_BARREL))) return;
		level.setAttached(ModAttachments.LEVEL2_BARREL, true);
		int players = 0;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (Backrooms.isBound(p) && (Backrooms.isInLevel1(p) || Backrooms.isInLevel2(p))) players++;
		}
		players = Math.max(1, players);
		BlockPos barrel = new BlockPos(Level2City.BARREL_X, Level2City.SPAWN_Y, Level2City.BARREL_Z);
		level.setBlockAndUpdate(barrel, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		if (level.getBlockEntity(barrel) instanceof BarrelBlockEntity box) {
			List<ItemStack> items = new ArrayList<>();
			for (int i = 0; i < players; i++) {
				items.add(new ItemStack(FlashlightContent.FLASHLIGHT));
				items.add(new ItemStack(FlashlightContent.BATTERY));
			}
			List<Integer> slots = new ArrayList<>();
			for (int i = 0; i < box.getContainerSize(); i++) slots.add(i);
			Collections.shuffle(slots, RANDOM);
			for (int i = 0; i < items.size() && i < slots.size(); i++) box.setItem(slots.get(i), items.get(i));
			box.setChanged();
		}
		// "STAY TOGETHER" on a sign on top of the barrel, turned to face the arrival spots (Kerem), white glowing text
		BlockPos signPos = barrel.above();
		double dx = Level2City.SPAWN_X + 1.0 - Level2City.BARREL_X, dz = Level2City.SPAWN_Z - Level2City.BARREL_Z;
		int rotation = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 22.5), 16);
		BlockState sign = Blocks.SPRUCE_SIGN.defaultBlockState().setValue(net.minecraft.world.level.block.StandingSignBlock.ROTATION, rotation);
		level.setBlockAndUpdate(signPos, sign);
		if (level.getBlockEntity(signPos) instanceof SignBlockEntity be) {
			List<Component> lines = List.of(Component.empty(), Component.literal("STAY"), Component.literal("TOGETHER"), Component.empty());
			SignText text = new SignText(lines, lines, DyeColor.WHITE, true);
			be.setText(text, SignTextSlot.FRONT);
			be.setWaxed(true);
			be.setChanged();
			level.sendBlockUpdated(signPos, sign, sign, 3);
		}
	}

	/** Right-clicking a block in Level 2. */
	public static InteractionResult useBlock(Player player, Level level, BlockHitResult hit) {
		BlockState state = level.getBlockState(hit.getBlockPos());
		Block block = state.getBlock();
		if (block instanceof FireDoorBlock || block instanceof BarrelBlock) return InteractionResult.PASS;
		// the dark oak doors of the entrances open AND close freely (Kerem: only the game's exit doors stay open);
		// one of them hides the exit. Every other door stays locked
		if (block == Blocks.DARK_OAK_DOOR) return InteractionResult.PASS;
		if (block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof FenceGateBlock) {
			// every door of the city is locked; only the fire doors of the exit lead anywhere
			if (!level.isClientSide() && level.getServer() != null) {
				BlockPos p = hit.getBlockPos();
				if (player instanceof ServerPlayer sp) Notices.translated(sp, "block.backrooms.exit_door.locked");
				SilentCommands.run(level.getServer(), "playsound minecraft:block.wooden_door.close block " + player.getStringUUID()
						+ " " + p.getX() + " " + p.getY() + " " + p.getZ() + " 0.6 1.6");
			}
			return InteractionResult.FAIL;
		}
		InteractionResult torch = com.kskeskin.backrooms.flashlight.Flashlight.useInsteadOfBlock(player);
		return torch != null ? torch : InteractionResult.FAIL;
	}

	private static BlockPos pos(int[] p) {
		return new BlockPos(p[0], p[1], p[2]);
	}

	public static boolean isLocked(ServerLevel level, BlockPos top) {
		List<BlockPos> locked = level.getAttached(ModAttachments.LOCKED_STAIRWELLS);
		return locked != null && locked.contains(top);
	}

	/** Is this the top fire door of the exit (the first door of the way out)? */
	public static boolean isTopDoor(BlockPos lower) {
		int[] t = LayoutHolder.level2().topDoorNear(lower.getX(), lower.getZ());
		return t != null && lower.equals(pos(t));
	}

	/** May the fire door whose lower half is at {@code lower} be opened now? */
	public static boolean canOpen(ServerLevel level, BlockPos lower) {
		Level2City city = LayoutHolder.level2();
		int[] t = city.topDoorNear(lower.getX(), lower.getZ());
		if (t == null) return false;
		BlockPos top = pos(t);
		if (lower.equals(top)) return !isLocked(level, top) && Backrooms.isExitAllowed(level, top);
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
			if (city.inStairwell(x, y, z)) {
				// everybody leaves through the same stairwell: the one whose door was opened first
				BlockPos top = pos(city.topDoorNear(x, z));
				if (Backrooms.claimExit(server, level, top, p)) down.computeIfAbsent(top, k -> new ArrayList<>()).add(p);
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

	/** Through the open bottom door: on to Level 3, one by one. */
	private static void atBottomDoor(MinecraftServer server, ServerLevel level, Level2City city, ServerPlayer p) {
		int[] b = city.bottomDoorNear(p.getBlockX(), p.getBlockZ());
		if (b == null || p.getBlockX() != b[0] || p.getBlockZ() != b[2] || Math.abs(p.getBlockY() - b[1]) > 1) return;
		if (!isLocked(level, pos(city.topDoorNear(p.getBlockX(), p.getBlockZ())))) return;
		Level3.arrive(server, p);
	}

	/** The siren: on once everybody is in Level 2 (after a short pause), until they leave for Level 3. */
	private static void siren(Level2City city, List<ServerPlayer> inLevel, boolean othersBehind) {
		allArrivedFor = !inLevel.isEmpty() && !othersBehind ? allArrivedFor + 4 : 0;
		double[] src = city.sirenSource();
		Set<UUID> present = new HashSet<>();
		for (ServerPlayer p : inLevel) {
			present.add(p.getUUID());
			// (Kerem: it goes on in the exit stairwell too, right next to it, until Level 3)
			boolean on = src != null && allArrivedFor >= SIREN_DELAY;
			if (Boolean.valueOf(on).equals(SIREN_SENT.get(p.getUUID()))) continue;
			SIREN_SENT.put(p.getUUID(), on);
			CitySchematic c = CitySchematic.get();
			ServerPlayNetworking.send(p, src == null ? new SirenPayload(false, 0, 0, 0, 1, 1)
					: new SirenPayload(on, src[0], src[1], src[2], c.width, c.length));
		}
		// left the level (or logged out): send again next time
		SIREN_SENT.keySet().retainAll(present);
	}

	/** Checks for the CI smoke test (/backrooms debug check 2). */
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
		BlockPos flat = pos(city.entranceNear(0, 0));
		BlockPos top = pos(city.topDoorNear(0, 0));
		BlockPos bottom = pos(city.bottomDoorNear(0, 0));
		boolean doors = l2.getBlockState(flat).is(Blocks.DARK_OAK_DOOR) && l2.getBlockState(top).is(ModBlocks.FIRE_DOOR)
				&& l2.getBlockState(bottom).is(ModBlocks.FIRE_DOOR) && city.inStairwell(top.getX() + e.roomIntoX(), top.getY(), top.getZ() + e.roomIntoZ());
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
		sb.append(canOpen(l2, top) && !canOpen(l2, bottom) && useBlock(null, l2, new BlockHitResult(Vec3.atCenterOf(flat), Direction.UP, flat, false)) == InteractionResult.PASS
				? " L2_LOCKS_OK" : " L2_LOCKS_BAD");
		// the vestibule between the dark oak door and the fire door is free, the stairwell is walled in and roofed
		BlockPos vest = flat.offset(e.intoX(), 0, e.intoZ());
		BlockPos roof = top.offset(e.roomIntoX(), 2, e.roomIntoZ());
		boolean steps = l2.getBlockState(vest).isAir() && l2.getBlockState(vest.above()).isAir() && l2.getBlockState(roof).is(ModBlocks.GARAGE_CEILING)
				&& l2.getBlockState(top.offset(3 * e.roomIntoX(), 0, 3 * e.roomIntoZ())).is(ModBlocks.GARAGE_WALL);
		sb.append(steps ? " L2_STEPS_OK" : " L2_STEPS_BAD " + l2.getBlockState(vest) + " " + l2.getBlockState(roof));
		// the barrel at the arrival point: a flashlight and a battery (one player), STAY TOGETHER on the sign
		placeBarrel(server, l2);
		BlockPos barrel = new BlockPos(Level2City.BARREL_X, Level2City.SPAWN_Y, Level2City.BARREL_Z);
		int items = 0;
		if (l2.getBlockEntity(barrel) instanceof BarrelBlockEntity box) {
			for (int i = 0; i < box.getContainerSize(); i++) items += box.getItem(i).getCount();
		}
		boolean signOk = l2.getBlockEntity(barrel.above()) instanceof SignBlockEntity sbe
				&& sbe.getText(SignTextSlot.FRONT).getMessages(false).get(2).getString().equals("TOGETHER");
		sb.append(items == 2 && signOk ? " L2_BARREL_OK" : " L2_BARREL_BAD items=" + items + " sign=" + signOk);
		// a flashlight spot: the invisible light block gives light
		BlockPos lp = new BlockPos(Level2City.SPAWN_X, Level2City.SPAWN_Y + 1, Level2City.SPAWN_Z);
		l2.setBlockAndUpdate(lp, FlashlightContent.BEAM_LIGHT.defaultBlockState().setValue(com.kskeskin.backrooms.flashlight.FlashlightLightBlock.LEVEL, 11));
		boolean lightOk = l2.getBlockState(lp).getLightEmission() == 11 && l2.getBlockState(lp).getCollisionShape(l2, lp).isEmpty();
		l2.setBlockAndUpdate(lp, Blocks.AIR.defaultBlockState());
		sb.append(lightOk ? " L2_FLASHLIGHT_OK" : " L2_FLASHLIGHT_BAD");
		return sb.toString();
	}
}
