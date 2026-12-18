package com.kskeskin.backrooms.event;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import com.kskeskin.backrooms.ModAttachments;
import com.kskeskin.backrooms.ModBlocks;
import com.kskeskin.backrooms.ModEntities;
import com.kskeskin.backrooms.block.BunkerLightBlock;
import com.kskeskin.backrooms.block.FireDoorBlock;
import com.kskeskin.backrooms.entity.WeeperEntity;
import com.kskeskin.backrooms.flashlight.Flashlight;
import com.kskeskin.backrooms.flashlight.FlashlightContent;
import com.kskeskin.backrooms.ModItems;
import com.kskeskin.backrooms.net.CaughtPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import com.kskeskin.backrooms.net.Level3LightsPayload;
import com.kskeskin.backrooms.net.WakeUpPayload;
import com.kskeskin.backrooms.world.LayoutHolder;
import com.kskeskin.backrooms.world.Level3Layout;

/**
 * Level 3, the shelter.
 * <ul>
 *   <li><b>Power cuts:</b> the lights stay on for about a minute (30-100 s, usually around 60), then flicker and go
 *       out with a heavy "pat". They stay out for about 20 s (10-40 s), then come back. While they are on: the
 *       fluorescent hum, and sanity does not drop. In the dark: no hum, 5 blocks of sight without a flashlight, and
 *       sanity drops 5 % a minute (1 point, half a brain).</li>
 *   <li><b>The Weeping</b> (WeeperEntity): a region (grid cell) is home to one with a chance of 40 %, none in the
 *       3x3 regions around the arrival. They are put into the world when a player comes within a region of their home
 *       (out of sight, at least 40 blocks away), taken out again when nobody is within 200 blocks, and come back where
 *       they were left. Catching (within 2 blocks): see WeeperEntity; the caught player wakes up at the level's spawn
 *       point with only their worn hazmat suit, one flashlight and their fullest battery.</li>
 *   <li><b>Exit:</b> a steel door in the side wall of some tunnel, never inside the 800x800 square around the
 *       arrival. Whoever opens it first chooses it for everyone ("x bir çıkış buldu"). Inside a small bright room: x/n;
 *       when the last one is in, the door shuts by itself and locks, and the second door (STAFF) opens: through it
 *       the players come out of a STAFF door in Level 4, the train station.</li>
 *   <li><b>Arrival:</b> side by side across the tunnel, a barrel with STAY TOGETHER and two batteries per player.</li>
 * </ul>
 */
public final class Level3 {
	/** Lamps within this many blocks of a player are switched with the power. */
	private static final int LAMP_RANGE = 64;
	/** 5 % of 20 sanity points a minute, applied every second. */
	private static final float DARK_DRAIN_PER_SECOND = 1.0F / 60.0F;

	private static final Random RANDOM = new Random();

	private enum Phase { ON, SIREN, OFF, RESTORE }
	/** The air-raid siren starts this long after the lights go out (Kerem: lights first, siren 0.5 s later). */
	private static final int SIREN_DELAY = 10;
	/** The siren is sounding (from the warning until the power is back). */
	private static boolean siren;

	private static Phase phase = Phase.ON;
	private static int phaseLeft = -1;
	/** Alternating on/off durations of the restore stutter (starts with on). */
	private static int[] pattern = new int[0];
	private static int patternIndex;
	private static boolean lightsOn = true;
	private static final Set<BlockPos> DARK_LAMPS = new HashSet<>();

	private static final Map<UUID, Integer> SENT = new HashMap<>();
	private static final Set<UUID> SHOWING_COUNTER = new HashSet<>();
	private static final Map<UUID, Integer> TOLD_SOON = new HashMap<>();
	/** Players a Weeping is holding right now -> where they were caught. */
	private static final Map<UUID, Vec3> CATCHES = new HashMap<>();
	private static final Map<Long, Weeper> WEEPERS = new HashMap<>();

	private static final class Weeper {
		double x, y, z;
		float yaw;
		WeeperEntity entity;

		Weeper(double x, double y, double z, float yaw) {
			this.x = x;
			this.y = y;
			this.z = z;
			this.yaw = yaw;
		}
	}

	private Level3() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Level3::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			phase = Phase.ON;
			phaseLeft = -1;
			lightsOn = true;
			siren = false;
			DARK_LAMPS.clear();
			SENT.clear();
			SHOWING_COUNTER.clear();
			TOLD_SOON.clear();
			CATCHES.clear();
			WEEPERS.clear();
		});
	}

	/** Are the tunnel lights on at this moment (false during a power cut and in the dark moments of a flicker)? */
	public static boolean lightsOn() {
		return lightsOn;
	}

	// ---------------------------------------------------------------- arrival

	/** Through the open bottom door of the Level 2 exit: appear in Level 3, side by side. */
	public static void arrive(MinecraftServer server, ServerPlayer player) {
		ServerLevel level3 = server.getLevel(Backrooms.LEVEL_3);
		if (level3 == null) return;
		int already = 0;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.level() == level3) already++;
		placeBarrel(server, level3);
		int[] s = LayoutHolder.level3().arrival(already);
		Backrooms.sendToLevel3(server, player, new Vec3(s[0] + 0.5, Level3Layout.FLOOR_Y + 1, s[1] + 0.5), Level3Layout.ARRIVAL_YAW, true);
	}

	/** Once: a barrel in front of the arrival spots, STAY TOGETHER on it, two batteries per player inside. */
	private static void placeBarrel(MinecraftServer server, ServerLevel level) {
		if (Boolean.TRUE.equals(level.getAttached(ModAttachments.LEVEL3_BARREL))) return;
		level.setAttached(ModAttachments.LEVEL3_BARREL, true);
		int players = 0;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (Backrooms.isBound(p) && (Backrooms.isInLevel2(p) || Backrooms.isInLevel3(p))) players++;
		}
		players = Math.max(1, players);
		int[] b = LayoutHolder.level3().barrel();
		BlockPos barrel = new BlockPos(b[0], Level3Layout.FLOOR_Y + 1, b[1]);
		level.setBlockAndUpdate(barrel, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
		if (level.getBlockEntity(barrel) instanceof BarrelBlockEntity box) {
			List<Integer> slots = new ArrayList<>();
			for (int i = 0; i < box.getContainerSize(); i++) slots.add(i);
			Collections.shuffle(slots, RANDOM);
			for (int i = 0; i < 2 * players && i < slots.size(); i++) box.setItem(slots.get(i), new ItemStack(FlashlightContent.BATTERY));
			box.setChanged();
		}
		// "STAY TOGETHER" on the side facing the arrival spots (east of the barrel)
		BlockPos signPos = barrel.east();
		BlockState sign = Blocks.SPRUCE_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.EAST);
		level.setBlockAndUpdate(signPos, sign);
		if (level.getBlockEntity(signPos) instanceof SignBlockEntity be) {
			List<Component> lines = List.of(Component.empty(), Component.literal("STAY"), Component.literal("TOGETHER"), Component.empty());
			SignText text = new SignText(lines, lines, DyeColor.WHITE, false);
			be.setText(text, SignTextSlot.FRONT);
			be.setWaxed(true);
			be.setChanged();
			level.sendBlockUpdated(signPos, sign, sign, 3);
		}
	}

	// ---------------------------------------------------------------- exit doors

	private static BlockPos doorPos(Level3Layout.Exit e) {
		return new BlockPos(e.x(), Level3Layout.FLOOR_Y + 1, e.z());
	}

	public static boolean isLocked(ServerLevel level, BlockPos top) {
		List<BlockPos> locked = level.getAttached(ModAttachments.LOCKED_STAIRWELLS);
		return locked != null && locked.contains(top);
	}

	/** Is this the first door of an exit? */
	public static boolean isTopDoor(BlockPos lower) {
		return lower.getY() == Level3Layout.FLOOR_Y + 1 && LayoutHolder.level3().exitWithDoor(lower.getX(), lower.getZ()) != null;
	}

	/** May the fire door whose lower half is at {@code lower} be opened now? */
	public static boolean canOpen(ServerLevel level, BlockPos lower) {
		Level3Layout layout = LayoutHolder.level3();
		if (lower.getY() != Level3Layout.FLOOR_Y + 1) return false;
		if (layout.exitWithDoor(lower.getX(), lower.getZ()) != null) return !isLocked(level, lower) && Backrooms.isExitAllowed(level, lower);
		Level3Layout.Exit e = layout.exitWithBottomDoor(lower.getX(), lower.getZ());
		return e != null && isLocked(level, doorPos(e));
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
		ServerLevel level = server.getLevel(Backrooms.LEVEL_3);
		if (level == null) return;
		List<ServerPlayer> inLevel = new ArrayList<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (Backrooms.isInLevel3(p) && !p.isSpectator() && p.isAlive()) inLevel.add(p);
		}
		int now = server.getTickCount();
		trackMovement(inLevel, now);

		power(server, level, inLevel);
		sendState(server, level);
		holdCaught(server);
		if (now % 20 == 0) {
			sanity(level, inLevel);
			weepers(level, inLevel);
			if (lightsOn && !DARK_LAMPS.isEmpty()) applyLamps(level, inLevel, true, true);
		}
		if (now % 4 == 0) exits(server, level, inLevel);
	}

	/** Where each player was last tick, and the last tick they moved (the Weeping can't hear someone standing still). */
	private static final Map<UUID, double[]> LAST_POS = new HashMap<>();
	private static final Map<UUID, Integer> LAST_MOVED = new HashMap<>();
	private static int trackedTick;

	private static void trackMovement(List<ServerPlayer> inLevel, int now) {
		trackedTick = now;
		Set<UUID> present = new HashSet<>();
		for (ServerPlayer p : inLevel) {
			UUID id = p.getUUID();
			present.add(id);
			double[] last = LAST_POS.get(id);
			if (last != null) {
				double dx = p.getX() - last[0], dz = p.getZ() - last[1], dy = p.getY() - last[2];
				if (dx * dx + dz * dz + dy * dy > 0.01 * 0.01) LAST_MOVED.put(id, now);
			}
			LAST_POS.put(id, new double[]{p.getX(), p.getZ(), p.getY()});
		}
		LAST_POS.keySet().retainAll(present);
		LAST_MOVED.keySet().retainAll(present);
	}

	/** Did this player move within the last half second? (Turning the head doesn't count.) */
	public static boolean isMoving(ServerPlayer p) {
		Integer t = LAST_MOVED.get(p.getUUID());
		return t != null && trackedTick - t <= 10;
	}

	// ---------------------------------------------------------------- power cuts

	private static int seconds(double mean, double sd, int min, int max) {
		double v = mean + sd * RANDOM.nextGaussian();
		return 20 * (int) Math.round(Math.max(min, Math.min(max, v)));
	}

	private static List<ServerPlayer> playersIn(MinecraftServer server, ServerLevel level) {
		List<ServerPlayer> list = new ArrayList<>();
		for (ServerPlayer q : server.getPlayerList().getPlayers()) if (q.level() == level) list.add(q);
		return list;
	}

	/** The catch is over: the siren stops and the power stays on (a fresh lit stretch); the Weeping freezes in the light. */
	private static void endCatchPower(MinecraftServer server) {
		if (!CATCHES.isEmpty()) return;
		ServerLevel level = server.getLevel(Backrooms.LEVEL_3);
		if (level == null) return;
		siren = false;
		phase = Phase.ON;
		phaseLeft = seconds(60, 15, 30, 100);
		setLights(level, playersIn(server, level), true);
	}

	private static void power(MinecraftServer server, ServerLevel level, List<ServerPlayer> inLevel) {
		// while a Weeping is eating someone the lights stay on and the siren goes on: nothing changes until it's over
		if (!CATCHES.isEmpty() && !inLevel.isEmpty()) return;
		if (inLevel.isEmpty()) {
			// nobody here: everything back to normal for whoever comes next
			if (phase != Phase.ON || !lightsOn || siren) {
				phase = Phase.ON;
				phaseLeft = -1;
				siren = false;
				setLights(level, inLevel, true);
			}
			return;
		}
		if (phaseLeft < 0) phaseLeft = seconds(60, 15, 30, 100);
		switch (phase) {
			case ON -> {
				if (--phaseLeft > 0) return;
				// "pat": everything goes dark first ...
				phase = Phase.SIREN;
				phaseLeft = SIREN_DELAY;
				setLights(level, inLevel, false);
				sound(level, inLevel, "backrooms:power_cut", 1.0F, false);
			}
			case SIREN -> {
				if (--phaseLeft > 0) return;
				// ... and half a second later the air-raid siren starts, until the power is back
				phase = Phase.OFF;
				phaseLeft = seconds(25, 5, 20, 40);
				siren = true;
			}
			case OFF -> {
				if (--phaseLeft > 0) {
					// lamps that come into range in the dark go dark too
					if (phaseLeft % 10 == 0) applyLamps(level, inLevel, false, false);
					return;
				}
				// the power comes back: a thunk, the tubes strike (one quick stutter), the hum returns
				pattern = new int[]{3, 2};
				patternIndex = 0;
				phase = Phase.RESTORE;
				phaseLeft = pattern[0];
				siren = false;
				setLights(level, inLevel, true);
				sound(level, inLevel, "backrooms:power_on", 1.0F, false);
			}
			case RESTORE -> {
				if (--phaseLeft > 0) return;
				patternIndex++;
				if (patternIndex >= pattern.length) {
					phase = Phase.ON;
					phaseLeft = seconds(60, 15, 30, 100);
					setLights(level, inLevel, true);
					return;
				}
				phaseLeft = pattern[patternIndex];
				setLights(level, inLevel, patternIndex % 2 == 0);
			}
		}
	}

	private static void setLights(ServerLevel level, List<ServerPlayer> inLevel, boolean on) {
		lightsOn = on;
		applyLamps(level, inLevel, on, on);
	}

	/**
	 * Switches the lamps within range of the players; with {@code restoreAll} also every lamp still dark from before
	 * (anywhere, if its chunk is loaded).
	 */
	private static void applyLamps(ServerLevel level, List<ServerPlayer> inLevel, boolean on, boolean restoreAll) {
		Level3Layout layout = LayoutHolder.level3();
		if (on && restoreAll) {
			for (Iterator<BlockPos> it = DARK_LAMPS.iterator(); it.hasNext(); ) {
				BlockPos pos = it.next();
				if (!level.isLoaded(pos)) continue;
				switchLamp(level, pos, true);
				it.remove();
			}
		}
		Set<BlockPos> done = new HashSet<>();
		for (ServerPlayer p : inLevel) {
			for (int[] l : layout.lampsNear(p.getBlockX(), p.getBlockZ(), LAMP_RANGE)) {
				BlockPos pos = new BlockPos(l[0], Level3Layout.CEILING_Y, l[1]);
				if (!done.add(pos) || !level.isLoaded(pos)) continue;
				if (switchLamp(level, pos, on)) {
					if (on) DARK_LAMPS.remove(pos);
					else DARK_LAMPS.add(pos);
				}
			}
		}
	}

	private static boolean switchLamp(ServerLevel level, BlockPos pos, boolean on) {
		BlockState s = level.getBlockState(pos);
		if (!(s.getBlock() instanceof BunkerLightBlock)) return false;
		if (s.getValue(BunkerLightBlock.LIT) != on) level.setBlock(pos, s.setValue(BunkerLightBlock.LIT, on), Block.UPDATE_CLIENTS);
		return true;
	}

	/** A sound for every player in the level: at the ceiling right above them (lamp clicks), or all around (power). */
	private static void sound(ServerLevel level, List<ServerPlayer> inLevel, String name, float volume, boolean overhead) {
		for (ServerPlayer p : inLevel) {
			if (LayoutHolder.level3().roomAt(p.getBlockX(), p.getBlockZ()) != null) continue;
			double y = overhead ? Level3Layout.CEILING_Y - 0.5 : p.getEyeY();
			String pitch = String.valueOf(0.95F + RANDOM.nextFloat() * 0.1F);
			SilentCommands.run(level.getServer(), "playsound " + name + " ambient " + p.getStringUUID() + " "
					+ p.getX() + " " + y + " " + p.getZ() + " " + volume + " " + pitch);
		}
	}

	/** Is the player inside an exit corridor (past its first door)? Nothing from the tunnels reaches in there. */
	public static boolean inExitRoom(ServerPlayer p) {
		return LayoutHolder.level3().roomAt(p.getBlockX(), p.getBlockZ()) != null;
	}

	/** Tell each client whether the lights are on and whether its own flashlight is (only when that changes). */
	private static void sendState(MinecraftServer server, ServerLevel level) {
		Set<UUID> present = new HashSet<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!Backrooms.isInLevel3(p)) continue;
			present.add(p.getUUID());
			boolean torch = Flashlight.isOn(p);
			boolean inRoom = inExitRoom(p);
			int state = (lightsOn ? 1 : 0) | (torch ? 2 : 0) | (siren ? 4 : 0) | (inRoom ? 8 : 0);
			Integer old = SENT.get(p.getUUID());
			if (old != null && old == state) continue;
			SENT.put(p.getUUID(), state);
			ServerPlayNetworking.send(p, new Level3LightsPayload(lightsOn, torch, siren, inRoom));
		}
		SENT.keySet().retainAll(present);
	}

	private static void sanity(ServerLevel level, List<ServerPlayer> inLevel) {
		if (lightsOn) return;
		for (ServerPlayer p : inLevel) {
			if (LayoutHolder.level3().roomAt(p.getBlockX(), p.getBlockZ()) != null) continue;
			addSanity(p, -DARK_DRAIN_PER_SECOND);
		}
	}

	private static void addSanity(ServerPlayer p, float delta) {
		Float v = p.getAttached(ModAttachments.SANITY);
		float s = v == null ? 20.0F : v;
		p.setAttached(ModAttachments.SANITY, Math.max(0.0F, Math.min(20.0F, s + delta)));
	}

	// ---------------------------------------------------------------- the Weeping

	private static long key(long i, long j) {
		return (i << 32) ^ (j & 0xffffffffL);
	}

	private static void weepers(ServerLevel level, List<ServerPlayer> inLevel) {
		Level3Layout layout = LayoutHolder.level3();
		// keep track of where they are; take out the ones nobody is near
		for (Weeper w : WEEPERS.values()) {
			if (w.entity == null) continue;
			if (!w.entity.isRemoved()) {
				w.x = w.entity.getX();
				w.y = w.entity.getY();
				w.z = w.entity.getZ();
				w.yaw = w.entity.getYRot();
			}
			boolean near = false;
			for (ServerPlayer p : inLevel) near |= p.distanceToSqr(w.x, w.y, w.z) < 200 * 200;
			if (w.entity.isRemoved()) {
				w.entity = null;
			} else if (!near) {
				w.entity.discard();
				w.entity = null;
			}
		}
		// regions around each player: put their Weeping (back) into the world, out of sight
		for (ServerPlayer p : inLevel) {
			long[] r = layout.regionOf(p.getBlockX(), p.getBlockZ());
			for (long i = r[0] - 1; i <= r[0] + 1; i++) {
				for (long j = r[1] - 1; j <= r[1] + 1; j++) {
					int[] home = layout.weeperHome(i, j);
					if (home == null) continue;
					Weeper w = WEEPERS.computeIfAbsent(key(i, j), k -> new Weeper(home[0] + 0.5, Level3Layout.FLOOR_Y + 1, home[1] + 0.5, RANDOM.nextInt(4) * 90.0F));
					if (w.entity != null) continue;
					BlockPos pos = BlockPos.containing(w.x, w.y, w.z);
					if (!level.isLoaded(pos) || !level.isPositionEntityTicking(pos)) continue;
					boolean tooClose = false;
					for (ServerPlayer q : inLevel) tooClose |= q.distanceToSqr(w.x, w.y, w.z) < 40 * 40;
					if (tooClose) continue;
					WeeperEntity e = new WeeperEntity(ModEntities.WEEPER, level);
					e.snapTo(w.x, w.y, w.z, w.yaw, 0.0F);
					e.setYHeadRot(w.yaw);
					e.setYBodyRot(w.yaw);
					if (level.addFreshEntity(e)) w.entity = e;
				}
			}
		}
	}

	private static final Identifier CAUGHT_MODIFIER = com.kskeskin.backrooms.BackroomsMod.id("caught");

	/** Is a Weeping holding this player right now? */
	public static boolean isBeingCaught(ServerPlayer p) {
		return CATCHES.containsKey(p.getUUID());
	}

	/** A Weeping got the player: they can't move or jump; the client turns them to it and the black dust pours. */
	public static void startCatch(MinecraftServer server, ServerPlayer p, WeeperEntity by) {
		CATCHES.put(p.getUUID(), p.position());
		setHeld(p, true);
		// the lights come on at once so the victim sees it, but the siren keeps wailing while it eats them (Kerem);
		// the power cycle waits until the catch is over (see power, endCatchPower)
		ServerLevel level = server.getLevel(Backrooms.LEVEL_3);
		if (level != null && !lightsOn) setLights(level, playersIn(server, level), true);
		ServerPlayNetworking.send(p, new CaughtPayload(CaughtPayload.START, by.getId()));
	}

	/** The lights came on in time: the player is free again. */
	public static void rescue(MinecraftServer server, ServerPlayer p, WeeperEntity by) {
		if (CATCHES.remove(p.getUUID()) == null) return;
		setHeld(p, false);
		ServerPlayNetworking.send(p, new CaughtPayload(CaughtPayload.RESCUED, by.getId()));
		endCatchPower(server);
	}

	/** Death by a Weeping (its own death message). */
	public static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> WEEPING =
			net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE, com.kskeskin.backrooms.BackroomsMod.id("weeping"));
	/** What a player taken by a Weeping keeps, given back when they respawn: head, chest, legs, feet, slot 0, slot 1. */
	private static final Map<UUID, List<ItemStack>> KEPT = new HashMap<>();
	private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	/**
	 * Taken (Kerem, v0.12.1): the dust has covered the face, the screen is black and the player dies for real (death
	 * screen, own death message). When they respawn at their Level 3 spawn point they have only the hazmat suit pieces
	 * they wore, one flashlight (if they had one) and their fullest battery (if any); everything else is gone for good.
	 * If the others leave Level 3 meanwhile, they wake up next to them in the next level instead.
	 */
	public static void finishCatch(MinecraftServer server, ServerPlayer p, WeeperEntity by) {
		if (CATCHES.remove(p.getUUID()) == null) return;
		setHeld(p, false);
		keepOnlyEssentials(p);
		List<ItemStack> kept = new ArrayList<>();
		for (EquipmentSlot slot : ARMOR) kept.add(p.getItemBySlot(slot).copy());
		kept.add(p.getInventory().getItem(0).copy());
		kept.add(p.getInventory().getItem(1).copy());
		KEPT.put(p.getUUID(), kept);
		// nothing to drop: it is kept aside until the respawn
		p.getInventory().clearContent();
		for (EquipmentSlot slot : EquipmentSlot.values()) p.setItemSlot(slot, ItemStack.EMPTY);
		ServerPlayNetworking.send(p, new CaughtPayload(CaughtPayload.TAKEN, by.getId()));
		ServerLevel level = (ServerLevel) p.level();
		net.minecraft.world.damagesource.DamageSource source = new net.minecraft.world.damagesource.DamageSource(
				level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getOrThrow(WEEPING), by);
		p.hurtServer(level, source, Float.MAX_VALUE);
		if (p.isAlive()) {
			// could not be killed (creative...): just give the things back
			restoreKept(p);
		}
		// it has eaten: now the siren stops (and in the light it freezes)
		endCatchPower(server);
	}

	/** After the respawn: the things a Weeping left them. Returns whether there were any (they died to one). */
	public static boolean restoreKept(ServerPlayer p) {
		List<ItemStack> kept = KEPT.remove(p.getUUID());
		if (kept == null) return false;
		for (int i = 0; i < ARMOR.length; i++) if (!kept.get(i).isEmpty()) p.setItemSlot(ARMOR[i], kept.get(i));
		if (!kept.get(4).isEmpty()) p.getInventory().setItem(0, kept.get(4));
		if (!kept.get(5).isEmpty()) p.getInventory().setItem(1, kept.get(5));
		p.inventoryMenu.slotsChanged(p.getInventory());
		p.containerMenu.broadcastChanges();
		return true;
	}

	private static void setHeld(ServerPlayer p, boolean held) {
		for (var attr : List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH)) {
			AttributeInstance inst = p.getAttribute(attr);
			if (inst == null) continue;
			inst.removeModifier(CAUGHT_MODIFIER);
			if (held) inst.addTransientModifier(new AttributeModifier(CAUGHT_MODIFIER, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
		if (held) p.setDeltaMovement(Vec3.ZERO);
	}

	/** Worn hazmat pieces, one flashlight, the fullest battery: nothing else stays. */
	private static void keepOnlyEssentials(ServerPlayer p) {
		Inventory inv = p.getInventory();
		Map<EquipmentSlot, ItemStack> suit = new HashMap<>();
		for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			ItemStack worn = p.getItemBySlot(slot);
			if (worn.is(ModItems.HAZMAT_HELMET) || worn.is(ModItems.HAZMAT_CHESTPLATE) || worn.is(ModItems.HAZMAT_LEGGINGS) || worn.is(ModItems.HAZMAT_BOOTS)) {
				suit.put(slot, worn.copy());
			}
		}
		ItemStack flashlight = ItemStack.EMPTY, battery = ItemStack.EMPTY;
		List<ItemStack> all = new ArrayList<>();
		for (int i = 0; i < inv.getContainerSize(); i++) all.add(inv.getItem(i));
		all.add(p.getOffhandItem());
		for (ItemStack s : all) {
			if (s.isEmpty()) continue;
			if (flashlight.isEmpty() && s.is(FlashlightContent.FLASHLIGHT)) flashlight = s.copyWithCount(1);
			if (s.is(FlashlightContent.BATTERY) && s.getDamageValue() < s.getMaxDamage()
					&& (battery.isEmpty() || s.getDamageValue() < battery.getDamageValue())) battery = s.copyWithCount(1);
		}
		inv.clearContent();
		for (EquipmentSlot slot : EquipmentSlot.values()) p.setItemSlot(slot, ItemStack.EMPTY);
		for (Map.Entry<EquipmentSlot, ItemStack> e : suit.entrySet()) p.setItemSlot(e.getKey(), e.getValue());
		if (!flashlight.isEmpty()) inv.setItem(0, flashlight);
		if (!battery.isEmpty()) inv.setItem(1, battery);
		p.inventoryMenu.slotsChanged(inv);
		p.containerMenu.broadcastChanges();
	}

	/** Held players stay where they were caught. */
	private static void holdCaught(MinecraftServer server) {
		for (Iterator<Map.Entry<UUID, Vec3>> it = CATCHES.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<UUID, Vec3> e = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			if (p == null || !Backrooms.isInLevel3(p)) {
				if (p != null) setHeld(p, false);
				it.remove();
				continue;
			}
			p.setDeltaMovement(Vec3.ZERO);
			if (p.position().distanceToSqr(e.getValue()) > 0.04) Backrooms.snap(p, e.getValue());
		}
	}

	// ---------------------------------------------------------------- exit rooms

	private static void exits(MinecraftServer server, ServerLevel level, List<ServerPlayer> inLevel) {
		Level3Layout layout = LayoutHolder.level3();
		Map<BlockPos, List<ServerPlayer>> inside = new HashMap<>();
		for (ServerPlayer p : inLevel) {
			int y = p.getBlockY();
			if (y < Level3Layout.FLOOR_Y + 1 || y > Level3Layout.FLOOR_Y + Level3Layout.ROOM_HEIGHT) continue;
			Level3Layout.Exit e = layout.roomAt(p.getBlockX(), p.getBlockZ());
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

	/** Through the open STAFF door: on to Level 4, one by one (out of the STAFF door of the station). */
	private static void atBottomDoor(MinecraftServer server, Level3Layout.Exit e, ServerPlayer p) {
		int[] b = e.bottomDoor();
		int d = (p.getBlockX() - e.x()) * e.intoX() + (p.getBlockZ() - e.z()) * e.intoZ();
		boolean inLine = p.getBlockX() * Math.abs(e.intoZ()) + p.getBlockZ() * Math.abs(e.intoX()) == b[0] * Math.abs(e.intoZ()) + b[2] * Math.abs(e.intoX());
		if (!inLine || d < Level3Layout.ROOM_DEPTH + 1) return;
		ServerLevel l3 = server.getLevel(Backrooms.LEVEL_3);
		if (l3 == null || !isLocked(l3, doorPos(e))) return;
		Level4.arrive(server, p);
	}

	// ---------------------------------------------------------------- testing

	/** Checks for the CI smoke test (/backrooms debug check 3). Needs the area around the arrival loaded. */
	static String report(MinecraftServer server) {
		ServerLevel l3 = server.getLevel(Backrooms.LEVEL_3);
		if (l3 == null) return "L3_MISSING";
		Level3Layout layout = LayoutHolder.level3();
		StringBuilder sb = new StringBuilder();
		boolean spawnOk = true;
		for (int n = 0; n < 6; n++) {
			int[] s = layout.arrival(n);
			BlockPos p = new BlockPos(s[0], Level3Layout.FLOOR_Y + 1, s[1]);
			spawnOk &= l3.getBlockState(p).isAir() && l3.getBlockState(p.above()).isAir() && l3.getBlockState(p.below()).is(ModBlocks.BUNKER_FLOOR);
		}
		sb.append(spawnOk ? "L3_SPAWN_OK; " : "L3_SPAWN_BAD; ");
		// tunnel cross-section at the arrival: 5 wide, 5 high, walls and ceiling around it
		int ax = layout.arrivalX() + 1, az = layout.rowZ(0);
		boolean shape = true;
		for (int dz = -2; dz <= 2; dz++) for (int y = 2; y <= 6; y++) shape &= l3.getBlockState(new BlockPos(ax, y, az + dz)).isAir();
		shape &= l3.getBlockState(new BlockPos(ax, 2, az - 3)).is(ModBlocks.BUNKER_WALL) && l3.getBlockState(new BlockPos(ax, 5, az + 3)).is(ModBlocks.BUNKER_WALL_UPPER);
		sb.append(shape ? "L3_TUNNEL_OK; " : "L3_TUNNEL_BAD; ");
		// lamps: 1 of 4 rows along the tunnel, 3 tubes across, the middle one gives light
		int lamps = 0, lit = 0;
		for (int[] l : layout.lampsNear(ax, az, 24)) {
			BlockState s = l3.getBlockState(new BlockPos(l[0], Level3Layout.CEILING_Y, l[1]));
			if (s.getBlock() instanceof BunkerLightBlock) lamps++;
			if (s.is(ModBlocks.BUNKER_LIGHT) && s.getLightEmission() == 15) lit++;
		}
		sb.append(lamps > 10 && lit > 3 ? "L3_LAMPS_OK " : "L3_LAMPS_BAD ").append(lamps).append('/').append(lit).append("; ");
		// switching the power: the lamps go dark (no light) and come back
		BlockPos one = null;
		for (int[] l : layout.lampsNear(ax, az, 24)) {
			BlockPos pos = new BlockPos(l[0], Level3Layout.CEILING_Y, l[1]);
			if (l3.getBlockState(pos).is(ModBlocks.BUNKER_LIGHT)) {
				one = pos;
				break;
			}
		}
		boolean power = one != null && switchLamp(l3, one, false) && l3.getBlockState(one).getLightEmission() == 0
				&& switchLamp(l3, one, true) && l3.getBlockState(one).getLightEmission() == 15;
		sb.append(power ? "L3_POWER_OK; " : "L3_POWER_BAD; ");
		// the barrel: two batteries for one player
		placeBarrel(server, l3);
		int[] b = layout.barrel();
		BlockPos barrel = new BlockPos(b[0], Level3Layout.FLOOR_Y + 1, b[1]);
		int items = 0;
		if (l3.getBlockEntity(barrel) instanceof BarrelBlockEntity box) {
			for (int i = 0; i < box.getContainerSize(); i++) items += box.getItem(i).getCount();
		}
		sb.append(items == 2 ? "L3_BARREL_OK; " : "L3_BARREL_BAD " + items + "; ");
		// the writing on the wall the arrivals face
		BlockPos wall = new BlockPos(layout.arrivalX() + 2, Level3Layout.TEXT_Y, layout.rowZ(0) - Level3Layout.HALF - 1);
		BlockState ws = l3.getBlockState(wall);
		sb.append(ws.is(ModBlocks.BUNKER_WRITING) && ws.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING) == Direction.SOUTH
				&& Level3Layout.TOTAL_TILES == com.kskeskin.backrooms.world.Level3WritingFrames.PLACED_TILES
				&& com.kskeskin.backrooms.world.Level3WritingFrames.FRAMES.length == Level3Layout.TEXTS.length
				? "L3_WRITING_OK; " : "L3_WRITING_BAD " + ws + "; ");
		// the Weeping: can be created, frozen in the light, takes no damage
		WeeperEntity w = new WeeperEntity(ModEntities.WEEPER, l3);
		w.snapTo(ax + 0.5, Level3Layout.FLOOR_Y + 1, az + 0.5, 0, 0);
		boolean added = l3.addFreshEntity(w);
		boolean hurt = w.hurtServer(l3, l3.damageSources().generic(), 10);
		sb.append(added && !hurt && w.isFrozen() ? "L3_WEEPER_OK; " : "L3_WEEPER_BAD added=" + added + " hurt=" + hurt + "; ");
		w.discard();
		// the nearest exit: outside the 800x800 square, door + room + second door generated
		Level3Layout.Exit e = layout.nearestExit(layout.arrivalX(), layout.arrivalZ(), 10);
		if (e == null) return sb.append("L3_NO_EXIT").toString();
		boolean far = Math.abs(e.x() - layout.arrivalX()) >= Level3Layout.EXIT_FREE_HALF || Math.abs(e.z() - layout.arrivalZ()) >= Level3Layout.EXIT_FREE_HALF;
		sb.append(far ? "L3_EXIT_FAR_OK " : "L3_EXIT_FAR_BAD ").append(e);
		return sb.toString();
	}

	/** Testing: the nearest exit's first door, as x y z (to load and check it). */
	static BlockPos debugExit() {
		Level3Layout layout = LayoutHolder.level3();
		Level3Layout.Exit e = layout.nearestExit(layout.arrivalX(), layout.arrivalZ(), 10);
		return e == null ? null : doorPos(e);
	}

	static String exitReport(MinecraftServer server) {
		ServerLevel l3 = server.getLevel(Backrooms.LEVEL_3);
		BlockPos top = debugExit();
		if (l3 == null || top == null) return "L3_EXITROOM_NONE";
		Level3Layout.Exit e = LayoutHolder.level3().exitWithDoor(top.getX(), top.getZ());
		int[] bd = e.bottomDoor();
		BlockPos bottom = new BlockPos(bd[0], bd[1], bd[2]);
		BlockPos inRoom = top.offset(2 * e.intoX(), 0, 2 * e.intoZ());
		boolean ok = l3.getBlockState(top).is(ModBlocks.FIRE_DOOR) && l3.getBlockState(bottom).is(ModBlocks.STAFF_DOOR)
				&& l3.getBlockState(inRoom).isAir() && l3.getBlockState(top.offset(-e.intoX(), 0, -e.intoZ())).isAir()
				&& l3.getBlockState(inRoom.above(Level3Layout.ROOM_HEIGHT)).is(ModBlocks.WHITE_ROOM_LIGHT)
				&& l3.getBlockState(top.above(2)).is(ModBlocks.BUNKER_EXIT_LIGHT)
				&& canOpen(l3, top) && !canOpen(l3, bottom);
		return (ok ? "L3_EXITROOM_OK " : "L3_EXITROOM_BAD ") + top + " " + l3.getBlockState(top) + " bottom " + l3.getBlockState(bottom) + " room " + l3.getBlockState(inRoom);
	}
}
