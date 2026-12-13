package com.kskeskin.backrooms.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.kskeskin.backrooms.ModBlocks;
import com.kskeskin.backrooms.entity.WeeperEntity;

import com.kskeskin.backrooms.event.Backrooms;
import com.kskeskin.backrooms.net.Level3LightsPayload;

/**
 * Level 3 on the client: are the tunnel lights on (the hum only plays then), and how far you can see in the dark:
 * 5 blocks without a flashlight, further with your own flashlight on.
 */
public final class Level3Client {
	/** Sight in the dark without / with a flashlight (blocks). */
	public static final float DARK_SIGHT = 5.0F;
	public static final float TORCH_SIGHT = 22.0F;

	private static boolean lightsOn = true;
	private static boolean torch;
	private static boolean siren;
	private static boolean inRoom;
	/** The green EXIT light over an exit door can be seen from this far (Kerem: 10) in the dark. */
	public static final float EXIT_SIGHT = 10.0F;
	/** Distance to an EXIT light in view (or -1), and the smoothed fog that lets it show through the dark. */
	private static float exitDistance = -1.0F;
	private static float exitFog = -1.0F;

	private Level3Client() {
	}

	static void receive(Level3LightsPayload payload) {
		lightsOn = payload.on();
		torch = payload.torch();
		siren = payload.siren();
		inRoom = payload.inRoom();
	}

	static boolean inLevel3() {
		Minecraft client = Minecraft.getInstance();
		return client.level != null && client.level.dimension() == Backrooms.LEVEL_3;
	}

	/** Lights on (true outside Level 3 as well). */
	public static boolean lightsOn() {
		return !inLevel3() || lightsOn;
	}

	/** Inside an exit corridor: bright, and no sound from the tunnels gets in. */
	public static boolean inExitRoom() {
		return inLevel3() && inRoom;
	}

	/** Fog end distance to force, or -1 for none. */
	public static float fogEnd() {
		if (!inLevel3() || lightsOn || inRoom) return -1.0F;
		float base = torch ? TORCH_SIGHT : DARK_SIGHT;
		return exitFog > 0 ? Math.max(base, exitFog + 8.0F) : base;
	}

	/**
	 * Fog start: normally right at the eye; with an EXIT light in view it starts just short of it, so the light (and
	 * whatever it lights up) shows through the dark while unlit tunnel stays black.
	 */
	public static float fogStart() {
		if (!inLevel3() || lightsOn || inRoom || exitFog <= 0) return 0.0F;
		return Math.max(0.0F, exitFog - 3.0F);
	}

	/** The nearest EXIT light within sight range that the player can see (not behind a wall), or -1. */
	private static float findExitLight(Minecraft client) {
		LocalPlayer player = client.player;
		if (player == null || client.level == null) return -1.0F;
		Vec3 eye = player.getEyePosition();
		BlockPos c = player.blockPosition();
		int r = (int) EXIT_SIGHT;
		float best = -1.0F;
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-r, -3, -r), c.offset(r, 4, r))) {
			if (!client.level.getBlockState(pos).is(ModBlocks.BUNKER_EXIT_LIGHT)) continue;
			Vec3 target = Vec3.atCenterOf(pos);
			float d = (float) eye.distanceTo(target);
			if (d > EXIT_SIGHT || (best >= 0 && d >= best)) continue;
			// aim just short of the light's front: the light block itself is solid
			Vec3 to = target.add(eye.subtract(target).normalize().scale(0.6));
			BlockHitResult hit = client.level.clip(new ClipContext(eye, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
			if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos)) best = d;
		}
		return best;
	}

	/**
	 * The nearest Weeping within EXIT_SIGHT whose glowing eyes the player can see (facing the player, nothing in the
	 * way), or -1. The fog then opens up to it like to an EXIT light, so the eyes show through the dark (Kerem).
	 */
	private static float findWeeperEyes(Minecraft client) {
		LocalPlayer player = client.player;
		if (player == null || client.level == null) return -1.0F;
		Vec3 eye = player.getEyePosition();
		float best = -1.0F;
		for (WeeperEntity w : client.level.getEntitiesOfClass(WeeperEntity.class, player.getBoundingBox().inflate(EXIT_SIGHT))) {
			Vec3 face = w.getEyePosition();
			float d = (float) eye.distanceTo(face);
			if (d > EXIT_SIGHT || (best >= 0 && d >= best)) continue;
			Vec3 toPlayer = eye.subtract(face).normalize();
			if (Vec3.directionFromRotation(0.0F, w.getYHeadRot()).dot(toPlayer) < 0.1) continue; // eyes turned away
			BlockHitResult hit = client.level.clip(new ClipContext(eye, face, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
			if (hit.getType() == HitResult.Type.MISS) best = d;
		}
		return best;
	}

	static void tick(Minecraft client) {
		if (!inLevel3()) {
			lightsOn = true;
			torch = false;
			siren = false;
			inRoom = false;
		}
		Level3SirenSound.tickSiren(client, inLevel3() && siren && !inRoom);
		if (!inLevel3() || lightsOn || inRoom) {
			exitDistance = -1.0F;
			exitFog = -1.0F;
			return;
		}
		if (client.player != null && client.player.tickCount % 5 == 0) {
			float exit = findExitLight(client), eyes = findWeeperEyes(client);
			exitDistance = exit < 0 ? eyes : eyes < 0 ? exit : Math.min(exit, eyes);
		}
		// ease the fog towards the light instead of jumping
		if (exitDistance < 0) {
			exitFog = -1.0F;
		} else {
			exitFog = exitFog < 0 ? exitDistance : exitFog + (exitDistance - exitFog) * 0.3F;
		}
	}
}
