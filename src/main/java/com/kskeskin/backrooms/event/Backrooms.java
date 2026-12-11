package com.kskeskin.backrooms.event;

import java.util.Random;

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
		ServerLevel level0 = server.getLevel(LEVEL_0);
		if (level0 == null) {
			BackroomsMod.LOGGER.error("Level 0 dimension is missing! Is the data pack loaded?");
			return;
		}
		bind(player);
		int[] spot = LayoutHolder.get().randomSpawn(RANDOM, 2);
		Vec3 pos = new Vec3(spot[0] + 0.5, Level0ChunkGenerator.FLOOR_Y + 1, spot[1] + 0.5);
		float yaw = RANDOM.nextInt(4) * 90.0F;
		player.teleport(new TeleportTransition(level0, pos, Vec3.ZERO, yaw, 0.0F, TeleportTransition.DO_NOTHING));
		player.setDeltaMovement(Vec3.ZERO);
		// groggy after waking up
		SilentCommands.run(server, "effect give " + player.getStringUUID() + " minecraft:slowness 8 2 true");
		SilentCommands.run(server, "effect give " + player.getStringUUID() + " minecraft:mining_fatigue 8 2 true");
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
