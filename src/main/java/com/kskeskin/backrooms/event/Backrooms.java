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

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/** Helpers for moving players into Level 0. */
public final class Backrooms {
	public static final ResourceKey<Level> LEVEL_0 = ResourceKey.create(Registries.DIMENSION, BackroomsMod.id("level0"));
	private static final Random RANDOM = new Random();

	private Backrooms() {
	}

	public static boolean isInLevel0(ServerPlayer player) {
		return player.level().dimension() == LEVEL_0;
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
		if (!isInLevel0(player)) stripItems(player);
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
	}

	/** Called whenever a player (re)appears in Level 0. */
	public static void onArrive(MinecraftServer server, ServerPlayer player) {
		String id = player.getStringUUID();
		// groggy after waking up
		SilentCommands.run(server, "effect give " + id + " minecraft:slowness 8 2 true");
		SilentCommands.run(server, "effect give " + id + " minecraft:mining_fatigue 8 2 true");
		// backup for a real respawn: the Level 0 spawn point (where you first landed)
		BlockPos saved = player.getAttached(ModAttachments.LEVEL0_SPAWN);
		if (saved != null) setRespawn(server, player, Vec3.atBottomCenterOf(saved));
	}

	/** Makes the player respawn at {@code pos} in Level 0 (a forced spawn point, like /spawnpoint). */
	public static void setRespawn(MinecraftServer server, ServerPlayer player, Vec3 pos) {
		SilentCommands.run(server, "execute in backrooms:level0 run spawnpoint " + player.getStringUUID()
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
