package com.kskeskin.backrooms.event;

import java.util.List;
import java.util.Random;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.ModAttachments;
import com.kskeskin.backrooms.world.LayoutHolder;
import com.kskeskin.backrooms.world.Level0ChunkGenerator;
import com.kskeskin.backrooms.world.MeetingPoint;
import com.kskeskin.backrooms.net.WakeUpPayload;
import com.kskeskin.backrooms.net.TransitionPayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/** Helpers for moving players into Level 0. */
public final class Backrooms {
	public static final ResourceKey<Level> LEVEL_0 = ResourceKey.create(Registries.DIMENSION, BackroomsMod.id("level0"));
	public static final ResourceKey<Level> LEVEL_1 = ResourceKey.create(Registries.DIMENSION, BackroomsMod.id("level1"));
	public static final ResourceKey<Level> LEVEL_2 = ResourceKey.create(Registries.DIMENSION, BackroomsMod.id("level2"));
	public static final ResourceKey<Level> LEVEL_3 = ResourceKey.create(Registries.DIMENSION, BackroomsMod.id("level3"));
	public static final ResourceKey<Level> LEVEL_4 = ResourceKey.create(Registries.DIMENSION, BackroomsMod.id("level4"));
	public static final ResourceKey<Level> LEVEL_5 = ResourceKey.create(Registries.DIMENSION, BackroomsMod.id("level5"));
	public static final ResourceKey<Level> LEVEL_7 = ResourceKey.create(Registries.DIMENSION, BackroomsMod.id("level7"));
	public static final ResourceKey<Level> LEVEL_8 = ResourceKey.create(Registries.DIMENSION, BackroomsMod.id("level8"));
	private static final Random RANDOM = new Random();

	private Backrooms() {
	}

	public static boolean isInLevel0(ServerPlayer player) {
		return player.level().dimension() == LEVEL_0;
	}

	public static boolean isInLevel1(ServerPlayer player) {
		return player.level().dimension() == LEVEL_1;
	}

	public static boolean isInLevel2(ServerPlayer player) {
		return player.level().dimension() == LEVEL_2;
	}

	public static boolean isInLevel3(ServerPlayer player) {
		return player.level().dimension() == LEVEL_3;
	}

	public static boolean isInLevel4(ServerPlayer player) {
		return player.level().dimension() == LEVEL_4;
	}

	public static boolean isInLevel5(ServerPlayer player) {
		return player.level().dimension() == LEVEL_5;
	}

	/** Any Backrooms level (Level 0, Level 1, ...). */
	public static boolean isBackrooms(ResourceKey<Level> dimension) {
		return dimension == LEVEL_0 || dimension == LEVEL_1 || dimension == LEVEL_2 || dimension == LEVEL_3 || dimension == LEVEL_4 || dimension == LEVEL_5 || dimension == LEVEL_7 || dimension == LEVEL_8;
	}

	public static boolean isInBackrooms(ServerPlayer player) {
		return isBackrooms(player.level().dimension());
	}

	/** The level the player belongs to now (0 or 1). */
	public static int currentLevel(ServerPlayer player) {
		Integer l = player.getAttached(ModAttachments.CURRENT_LEVEL);
		return l == null ? 0 : l;
	}

	/**
	 * After slipping through reality (dying) a player wakes up again in the level they belong to:
	 * Level 0 at their first landing spot, Level 1 where they arrived from the white room.
	 */
	public static void returnToCurrentLevel(MinecraftServer server, ServerPlayer player, MeetingPoint.@Nullable Spot spot) {
		if (currentLevel(player) == 7 || currentLevel(player) == 8) {
			Pools.respawn(player, currentLevel(player));
			return;
		}
		BlockPos l5 = player.getAttached(ModAttachments.LEVEL5_SPAWN);
		if (currentLevel(player) == 5 && l5 != null) {
			Float yaw = player.getAttached(ModAttachments.LEVEL5_SPAWN_YAW);
			sendToLevel5(server, player, Vec3.atBottomCenterOf(l5), yaw == null ? 0 : yaw, false);
			return;
		}
		BlockPos l4 = player.getAttached(ModAttachments.LEVEL4_SPAWN);
		if (currentLevel(player) == 4 && l4 != null) {
			Float yaw = player.getAttached(ModAttachments.LEVEL4_SPAWN_YAW);
			sendToLevel4(server, player, Vec3.atBottomCenterOf(l4), yaw == null ? 0 : yaw, false);
			return;
		}
		BlockPos l3 = player.getAttached(ModAttachments.LEVEL3_SPAWN);
		if (currentLevel(player) == 3 && l3 != null) {
			Float yaw = player.getAttached(ModAttachments.LEVEL3_SPAWN_YAW);
			sendToLevel3(server, player, Vec3.atBottomCenterOf(l3), yaw == null ? 0 : yaw, false);
			return;
		}
		BlockPos l2 = player.getAttached(ModAttachments.LEVEL2_SPAWN);
		if (currentLevel(player) == 2 && l2 != null) {
			Float yaw = player.getAttached(ModAttachments.LEVEL2_SPAWN_YAW);
			sendToLevel2(server, player, Vec3.atBottomCenterOf(l2), yaw == null ? 0 : yaw, false);
			return;
		}
		Level1Arrival.fixSpawn(server, player);
		BlockPos l1 = player.getAttached(ModAttachments.LEVEL1_SPAWN);
		if (currentLevel(player) == 1 && l1 != null) {
			Float yaw = player.getAttached(ModAttachments.LEVEL1_SPAWN_YAW);
			sendToLevel1(server, player, Vec3.atBottomCenterOf(l1), yaw == null ? 0 : yaw, false);
		} else {
			sendToLevel0(server, player, spot);
		}
	}

	/**
	 * Puts the player into Level 1 at {@code pos}. With {@code arriving} (coming through the white room) this becomes
	 * their Level 1 spawn point and the screen fades in from white; otherwise they wake up there.
	 */
	public static void sendToLevel1(MinecraftServer server, ServerPlayer player, Vec3 pos, float yaw, boolean arriving) {
		ServerLevel level1 = server.getLevel(LEVEL_1);
		if (level1 == null) {
			BackroomsMod.LOGGER.error("Level 1 dimension is missing! Is the data pack loaded?");
			return;
		}
		bind(player);
		player.setAttached(ModAttachments.CURRENT_LEVEL, 1);
		if (arriving || player.getAttached(ModAttachments.LEVEL1_SPAWN) == null) {
			player.setAttached(ModAttachments.LEVEL1_SPAWN, BlockPos.containing(pos));
			player.setAttached(ModAttachments.LEVEL1_SPAWN_YAW, yaw);
		}
		player.teleport(new TeleportTransition(level1, pos, Vec3.ZERO, yaw, 0.0F, TeleportTransition.DO_NOTHING));
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		player.setHealth(player.getMaxHealth());
		player.clearFire();
		player.setAirSupply(player.getMaxAirSupply());
		if (arriving) {
			ServerPlayNetworking.send(player, new TransitionPayload(1));
			setRespawn(server, player, LEVEL_1, pos);
		} else {
			ServerPlayNetworking.send(player, new WakeUpPayload());
			onArrive(server, player);
		}
	}

	/**
	 * Puts the player into Level 2 at {@code pos}. With {@code arriving} (coming down the Level 1 stairwell) this
	 * becomes their Level 2 spawn point and they simply appear there; otherwise they wake up there.
	 */
	public static void sendToLevel2(MinecraftServer server, ServerPlayer player, Vec3 pos, float yaw, boolean arriving) {
		ServerLevel level2 = server.getLevel(LEVEL_2);
		if (level2 == null) {
			BackroomsMod.LOGGER.error("Level 2 dimension is missing! Is the data pack loaded?");
			return;
		}
		bind(player);
		player.setAttached(ModAttachments.CURRENT_LEVEL, 2);
		if (arriving || player.getAttached(ModAttachments.LEVEL2_SPAWN) == null) {
			player.setAttached(ModAttachments.LEVEL2_SPAWN, BlockPos.containing(pos));
			player.setAttached(ModAttachments.LEVEL2_SPAWN_YAW, yaw);
		}
		player.teleport(new TeleportTransition(level2, pos, Vec3.ZERO, yaw, 0.0F, TeleportTransition.DO_NOTHING));
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		player.setHealth(player.getMaxHealth());
		player.clearFire();
		player.setAirSupply(player.getMaxAirSupply());
		if (arriving) {
			setRespawn(server, player, LEVEL_2, pos);
		} else {
			ServerPlayNetworking.send(player, new WakeUpPayload());
			onArrive(server, player);
		}
	}

	/**
	 * Puts the player into Level 3 at {@code pos}. With {@code arriving} (coming through the Level 2 exit) this becomes
	 * their Level 3 spawn point and they simply appear there; otherwise they wake up there.
	 */
	public static void sendToLevel3(MinecraftServer server, ServerPlayer player, Vec3 pos, float yaw, boolean arriving) {
		ServerLevel level3 = server.getLevel(LEVEL_3);
		if (level3 == null) {
			BackroomsMod.LOGGER.error("Level 3 dimension is missing! Is the data pack loaded?");
			return;
		}
		bind(player);
		player.setAttached(ModAttachments.CURRENT_LEVEL, 3);
		if (arriving || player.getAttached(ModAttachments.LEVEL3_SPAWN) == null) {
			player.setAttached(ModAttachments.LEVEL3_SPAWN, BlockPos.containing(pos));
			player.setAttached(ModAttachments.LEVEL3_SPAWN_YAW, yaw);
		}
		player.teleport(new TeleportTransition(level3, pos, Vec3.ZERO, yaw, 0.0F, TeleportTransition.DO_NOTHING));
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		player.setHealth(player.getMaxHealth());
		player.clearFire();
		player.setAirSupply(player.getMaxAirSupply());
		if (arriving) {
			setRespawn(server, player, LEVEL_3, pos);
		} else {
			ServerPlayNetworking.send(player, new WakeUpPayload());
			onArrive(server, player);
		}
	}

	/**
	 * Puts the player into Level 4 at {@code pos}. With {@code arriving} (coming through the Level 3 STAFF door) this
	 * becomes their Level 4 spawn point and they simply appear there; otherwise they wake up there.
	 */
	public static void sendToLevel4(MinecraftServer server, ServerPlayer player, Vec3 pos, float yaw, boolean arriving) {
		ServerLevel level4 = server.getLevel(LEVEL_4);
		if (level4 == null) {
			BackroomsMod.LOGGER.error("Level 4 dimension is missing! Is the data pack loaded?");
			return;
		}
		bind(player);
		player.setAttached(ModAttachments.CURRENT_LEVEL, 4);
		if (arriving || player.getAttached(ModAttachments.LEVEL4_SPAWN) == null) {
			player.setAttached(ModAttachments.LEVEL4_SPAWN, BlockPos.containing(pos));
			player.setAttached(ModAttachments.LEVEL4_SPAWN_YAW, yaw);
		}
		player.teleport(new TeleportTransition(level4, pos, Vec3.ZERO, yaw, 0.0F, TeleportTransition.DO_NOTHING));
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		player.setHealth(player.getMaxHealth());
		player.clearFire();
		player.setAirSupply(player.getMaxAirSupply());
		if (arriving) {
			setRespawn(server, player, LEVEL_4, pos);
		} else {
			ServerPlayNetworking.send(player, new WakeUpPayload());
			onArrive(server, player);
		}
	}

	/**
	 * Puts the player into Level 5 at {@code pos}. With {@code arriving} (coming through the door at the bottom of the
	 * Level 4 stairwell) this becomes their Level 5 spawn point and they simply appear there; otherwise they wake up there.
	 */
	public static void sendToLevel5(MinecraftServer server, ServerPlayer player, Vec3 pos, float yaw, boolean arriving) {
		ServerLevel level5 = server.getLevel(LEVEL_5);
		if (level5 == null) {
			BackroomsMod.LOGGER.error("Level 5 dimension is missing! Is the data pack loaded?");
			return;
		}
		bind(player);
		player.setAttached(ModAttachments.CURRENT_LEVEL, 5);
		if (arriving || player.getAttached(ModAttachments.LEVEL5_SPAWN) == null) {
			player.setAttached(ModAttachments.LEVEL5_SPAWN, BlockPos.containing(pos));
			player.setAttached(ModAttachments.LEVEL5_SPAWN_YAW, yaw);
		}
		player.teleport(new TeleportTransition(level5, pos, Vec3.ZERO, yaw, 0.0F, TeleportTransition.DO_NOTHING));
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		player.setHealth(player.getMaxHealth());
		player.clearFire();
		player.setAirSupply(player.getMaxAirSupply());
		if (arriving) {
			setRespawn(server, player, LEVEL_5, pos);
		} else {
			ServerPlayNetworking.send(player, new WakeUpPayload());
			onArrive(server, player);
		}
	}

	/**
	 * Everyone must use the same exit: returns true if {@code door} (lower half) is the group's exit of {@code level},
	 * choosing it if none is chosen yet (then the other players in the level hear that {@code finder} found an exit).
	 */
	public static boolean claimExit(MinecraftServer server, ServerLevel level, BlockPos door, ServerPlayer finder) {
		BlockPos chosen = level.getAttached(ModAttachments.CHOSEN_EXIT);
		if (chosen != null) return chosen.equals(door);
		level.setAttached(ModAttachments.CHOSEN_EXIT, door);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (p == finder || p.level() != level) continue;
			Notices.send(p, net.minecraft.network.chat.Component.translatable("backrooms.exit_found", finder.getName().getString())
					.withStyle(net.minecraft.ChatFormatting.GRAY, net.minecraft.ChatFormatting.ITALIC));
		}
		return true;
	}

	/** May this exit door be used? (No other exit chosen in this level yet, or it is this one.) */
	public static boolean isExitAllowed(ServerLevel level, BlockPos door) {
		BlockPos chosen = level.getAttached(ModAttachments.CHOSEN_EXIT);
		return chosen == null || chosen.equals(door);
	}

	public static boolean isBound(ServerPlayer player) {
		return Boolean.TRUE.equals(player.getAttached(ModAttachments.BOUND_TO_BACKROOMS));
	}

	public static void bind(ServerPlayer player) {
		player.setAttached(ModAttachments.BOUND_TO_BACKROOMS, true);
	}

	public static void unbind(ServerPlayer player) {
		player.removeAttached(ModAttachments.BOUND_TO_BACKROOMS);
	}

	/** Puts the player on a random spot near the centre of Level 0 (players are scattered on purpose). */
	public static void sendToLevel0(MinecraftServer server, ServerPlayer player) {
		sendToLevel0(server, player, null);
	}

	/**
	 * Spawn spots for {@code count} players waking up together: a few rooms away from the shared
	 * meeting room, with painted arrows leading there and a suit per player in the barrel.
	 */
	public static List<MeetingPoint.Spot> gatherSpots(MinecraftServer server, List<ServerPlayer> players) {
		int newSuits = 0;
		for (ServerPlayer p : players) {
			if (!Boolean.TRUE.equals(p.getAttached(ModAttachments.GOT_SUIT))) {
				p.setAttached(ModAttachments.GOT_SUIT, true);
				newSuits++;
			}
		}
		return gatherSpots(server, players.size(), newSuits);
	}

	public static List<MeetingPoint.Spot> gatherSpots(MinecraftServer server, int count, int newSuits) {
		ServerLevel level0 = server.getLevel(LEVEL_0);
		if (level0 == null || count <= 0) return List.of();
		ServerLevel overworld = server.overworld();
		BlockPos barrel = overworld.getAttached(ModAttachments.MEETING_BARREL);
		if (barrel == null) {
			barrel = MeetingPoint.chooseBarrel(RANDOM);
			overworld.setAttached(ModAttachments.MEETING_BARREL, barrel);
		}
		return MeetingPoint.gather(level0, LayoutHolder.get(), barrel, count, newSuits, RANDOM);
	}

	/** Puts the player at {@code spot} in Level 0, or on a random spot near the centre if null. */
	public static void sendToLevel0(MinecraftServer server, ServerPlayer player, MeetingPoint.@Nullable Spot spot) {
		ServerLevel level0 = server.getLevel(LEVEL_0);
		if (level0 == null) {
			BackroomsMod.LOGGER.error("Level 0 dimension is missing! Is the data pack loaded?");
			return;
		}
		bind(player);
		if (!isInBackrooms(player)) stripItems(player);
		player.setAttached(ModAttachments.CURRENT_LEVEL, 0);
		Vec3 pos;
		float yaw;
		BlockPos saved = player.getAttached(ModAttachments.LEVEL0_SPAWN);
		if (spot != null) {
			pos = spot.pos();
			yaw = spot.yaw();
		} else if (saved != null) {
			// died in Level 0 (or came back): wake up where you first landed
			pos = Vec3.atBottomCenterOf(saved);
			Float savedYaw = player.getAttached(ModAttachments.LEVEL0_SPAWN_YAW);
			yaw = savedYaw == null ? 0 : savedYaw;
		} else {
			int[] r = LayoutHolder.get().randomSpawn(RANDOM, 2);
			pos = new Vec3(r[0] + 0.5, Level0ChunkGenerator.FLOOR_Y + 1, r[1] + 0.5);
			yaw = RANDOM.nextInt(4) * 90.0F;
		}
		if (saved == null) {
			player.setAttached(ModAttachments.LEVEL0_SPAWN, BlockPos.containing(pos));
			player.setAttached(ModAttachments.LEVEL0_SPAWN_YAW, yaw);
		}
		player.teleport(new TeleportTransition(level0, pos, Vec3.ZERO, yaw, 0.0F, TeleportTransition.DO_NOTHING));
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		player.setHealth(player.getMaxHealth());
		player.clearFire();
		player.setAirSupply(player.getMaxAirSupply());
		ServerPlayNetworking.send(player, new WakeUpPayload());
		onArrive(server, player);
	}

	/** Nothing from the outside world comes along: hands, armour, inventory, everything is gone. */
	public static void stripItems(ServerPlayer player) {
		player.getInventory().clearContent();
		for (EquipmentSlot slot : EquipmentSlot.values()) player.setItemSlot(slot, ItemStack.EMPTY);
		player.inventoryMenu.slotsChanged(player.getInventory());
		// no experience either (the XP bar would sit under the stamina bar)
		player.setExperienceLevels(0);
		player.setExperiencePoints(0);
		player.totalExperience = 0;
	}

	/** Called whenever a player wakes up (again) in a Backrooms level. */
	public static void onArrive(MinecraftServer server, ServerPlayer player) {
		String id = player.getStringUUID();
		// groggy after waking up
		SilentCommands.run(server, "effect give " + id + " minecraft:slowness 8 2 true");
		SilentCommands.run(server, "effect give " + id + " minecraft:mining_fatigue 8 2 true");
		// backup for a real respawn: the spawn point of the level they are in
		if (player.level().dimension() == LEVEL_7 || player.level().dimension() == LEVEL_8) return;
		if (isInLevel5(player)) {
			BlockPos l5 = player.getAttached(ModAttachments.LEVEL5_SPAWN);
			if (l5 != null) setRespawn(server, player, LEVEL_5, Vec3.atBottomCenterOf(l5));
			return;
		}
		if (isInLevel4(player)) {
			BlockPos l4 = player.getAttached(ModAttachments.LEVEL4_SPAWN);
			if (l4 != null) setRespawn(server, player, LEVEL_4, Vec3.atBottomCenterOf(l4));
			return;
		}
		if (isInLevel3(player)) {
			BlockPos l3 = player.getAttached(ModAttachments.LEVEL3_SPAWN);
			if (l3 != null) setRespawn(server, player, LEVEL_3, Vec3.atBottomCenterOf(l3));
			return;
		}
		if (isInLevel2(player)) {
			BlockPos l2 = player.getAttached(ModAttachments.LEVEL2_SPAWN);
			if (l2 != null) setRespawn(server, player, LEVEL_2, Vec3.atBottomCenterOf(l2));
			return;
		}
		if (isInLevel1(player)) {
			Level1Arrival.fixSpawn(server, player);
			BlockPos l1 = player.getAttached(ModAttachments.LEVEL1_SPAWN);
			if (l1 != null) setRespawn(server, player, LEVEL_1, Vec3.atBottomCenterOf(l1));
			return;
		}
		BlockPos saved = player.getAttached(ModAttachments.LEVEL0_SPAWN);
		if (saved != null) setRespawn(server, player, Vec3.atBottomCenterOf(saved));
	}

	/**
	 * A player who was dead while the others left the level (Kerem): on respawn they wake up beside the others, at the
	 * arrival of the level the others are in now. Returns whether they were moved.
	 */
	public static boolean catchUp(MinecraftServer server, ServerPlayer player) {
		int mine = currentLevel(player), group = -1;
		for (ServerPlayer q : server.getPlayerList().getPlayers()) {
			if (q == player || !isBound(q) || !q.isAlive() || q.isSpectator() || !isInBackrooms(q)) continue;
			group = Math.max(group, currentLevel(q));
		}
		if (group <= mine) return false;
		switch (group) {
			case 1 -> LevelTransition.arriveLate(server, player);
			case 2 -> Level2.arrive(server, player);
			case 3 -> Level3.arrive(server, player);
			case 4 -> Level4.arrive(server, player);
			case 5 -> Level5.arrive(server, player);
			case 7, 8 -> { return Pools.arrive(server, player, group, -1); }
			default -> {
				return false;
			}
		}
		ServerPlayNetworking.send(player, new WakeUpPayload());
		onArrive(server, player);
		return true;
	}

	/** Makes the player respawn at {@code pos} in Level 0 (a forced spawn point, like /spawnpoint). */
	public static void setRespawn(MinecraftServer server, ServerPlayer player, Vec3 pos) {
		setRespawn(server, player, LEVEL_0, pos);
	}

	public static void setRespawn(MinecraftServer server, ServerPlayer player, ResourceKey<Level> level, Vec3 pos) {
		SilentCommands.run(server, "execute in " + (level == LEVEL_8 ? "backrooms:level8" : level == LEVEL_7 ? "backrooms:level7" : level == LEVEL_5 ? "backrooms:level5" : level == LEVEL_4 ? "backrooms:level4" : level == LEVEL_3 ? "backrooms:level3" : level == LEVEL_2 ? "backrooms:level2" : level == LEVEL_1 ? "backrooms:level1" : "backrooms:level0") + " run spawnpoint " + player.getStringUUID()
				+ " " + (int) Math.floor(pos.x) + " " + (int) Math.floor(pos.y) + " " + (int) Math.floor(pos.z));
	}

	/** Teleports an entity inside its current level, keeping its rotation. */
	public static void snap(ServerPlayer player, Vec3 pos) {
		ServerLevel level = (ServerLevel) player.level();
		player.teleport(new TeleportTransition(level, pos, Vec3.ZERO, player.getYRot(), player.getXRot(), TeleportTransition.DO_NOTHING));
	}

	/** Sends the player back near the overworld origin (testing helper). */
	public static void release(MinecraftServer server, ServerPlayer player) {
		unbind(player);
		SilentCommands.run(server, "execute in minecraft:overworld run spreadplayers 0 0 0 16 false " + player.getStringUUID());
	}
}
