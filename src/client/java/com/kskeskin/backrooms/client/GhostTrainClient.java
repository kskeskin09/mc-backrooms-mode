package com.kskeskin.backrooms.client;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import com.kskeskin.backrooms.ModSounds;
import com.kskeskin.backrooms.event.Backrooms;
import com.kskeskin.backrooms.net.GhostTrainPayload;
import com.kskeskin.backrooms.world.Level5Layout;

/**
 * Level 5 (Kerem): the ghost train. A headlight comes out of the fog down the track, lighting up the walls, with a
 * train noise that keeps rising; at its loudest, right before it would hit you, light and sound are gone at once
 * (a few ticks). The fog itself glows as the light cuts through it.
 */
public final class GhostTrainClient {
	/** The train's nose stops this far short of the point it runs at (the player stands 2 blocks past that point). */
	private static final double END_DISTANCE = 4.0;
	/** Ticks for light and sound to vanish at the end. */
	private static final int CUT = 4;

	private static GhostTrainPayload train;
	private static int age;
	private static TrainSound sound;
	/** Some ghost trains (about one in three) have a pale face in the front window, seen in the last moments. */
	private static boolean face;

	private GhostTrainClient() {
	}

	static void receive(GhostTrainPayload payload) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || client.level.dimension() != Backrooms.LEVEL_5) return;
		if (sound != null) client.getSoundManager().stop(sound);
		train = payload;
		age = 0;
		face = Math.random() < 0.35;
		sound = new TrainSound(payload);
		client.getSoundManager().play(sound);
	}

	static void tick(Minecraft client) {
		if (train == null) return;
		if (client.level == null || client.level.dimension() != Backrooms.LEVEL_5) {
			train = null;
			ClientScares.trainFace(client.level, null);
			return;
		}
		age++;
		if (face && age > train.ticks() * 0.55 && age < train.ticks()) {
			GhostTrainPayload t = train;
			double r = distance(0.0F);
			ClientScares.trainFace(client.level, new Vec3(t.x() + 0.5 - t.dirX() * r, Level5Layout.TRACK_Y + 0.2, t.z() + 0.5 - t.dirZ() * r));
		} else {
			ClientScares.trainFace(client.level, null);
		}
		if (age > train.ticks() + CUT) train = null;
	}

	public static boolean active() {
		return train != null;
	}

	/** 0..1: how far it has come (0 = far off in the fog, 1 = right here), already times the cut-off fade. */
	private static double closeness(float partial) {
		GhostTrainPayload t = train;
		if (t == null) return 0.0;
		double a = age + partial;
		if (a >= t.ticks()) return Math.max(0.0, 1.0 - (a - t.ticks()) / CUT);
		double u = a / t.ticks();
		return Math.pow(u, 1.5);
	}

	/** Distance of the nose from the point it runs at. */
	private static double distance(float partial) {
		GhostTrainPayload t = train;
		double a = Math.min(age + partial, t.ticks());
		double u = a / t.ticks();
		return END_DISTANCE + (t.distance() - END_DISTANCE) * (1.0 - Math.pow(u, 1.5));
	}

	/** The headlights and their beam, as flashlight-style light spots (see FlashlightLight). */
	static void spots(ClientLevel level, float partial, List<float[]> out) {
		GhostTrainPayload t = train;
		if (t == null) return;
		double fade = age + partial >= t.ticks() ? closeness(partial) : 1.0;
		if (fade <= 0.0) return;
		double r = distance(partial);
		// half-block steps, so the light is only redone when it really moved
		r = Math.round(r * 2.0) / 2.0;
		double cx = t.x() + 0.5 - t.dirX() * r, cz = t.z() + 0.5 - t.dirZ() * r;
		double y = Level5Layout.TRACK_Y + 1.5;
		// two headlights either side of the track centre line
		double sideX = -t.dirZ(), sideZ = t.dirX();
		for (int s = -1; s <= 1; s += 2) {
			Vec3 at = new Vec3(cx + sideX * 1.5 * s, y, cz + sideZ * 1.5 * s);
			FlashlightLight.addSpot(out, at, BlockPos.containing(at), (float) (15.0 * fade));
		}
		for (int k = 5; k <= 30; k += 5) {
			if (k > r + 4) break;
			Vec3 at = new Vec3(cx + t.dirX() * k, y - 0.5, cz + t.dirZ() * k);
			FlashlightLight.addSpot(out, at, BlockPos.containing(at), (float) ((14.0 - 0.3 * k) * fade));
		}
	}

	/** The fog lights up as the headlight comes through it. */
	public static void fog(FogData data) {
		if (data == null || train == null) return;
		float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
		float c = (float) closeness(partial);
		if (c <= 0.0F) return;
		float glow = c * c;
		data.environmentalEnd += 40.0F * c;
		data.renderDistanceEnd += 40.0F * c;
		if (data.color != null) {
			float m = 0.85F * glow;
			data.color.set(data.color.x() + (1.0F - data.color.x()) * m, data.color.y() + (0.95F - data.color.y()) * m,
					data.color.z() + (0.80F - data.color.z()) * m, data.color.w());
		}
	}

	private static final class TrainSound extends AbstractTickableSoundInstance {
		private final GhostTrainPayload payload;

		TrainSound(GhostTrainPayload payload) {
			super(ModSounds.GHOST_TRAIN, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
			this.payload = payload;
			this.relative = true;
			this.attenuation = SoundInstance.Attenuation.NONE;
			this.volume = 1.0F;
			// from the way it comes
			this.x = -payload.dirX() * 6.0;
			this.y = 0.0;
			this.z = -payload.dirZ() * 6.0;
		}

		@Override
		public void tick() {
			if (train != payload) {
				stop();
				return;
			}
			if (age >= payload.ticks()) {
				volume = Math.max(0.0F, 1.0F - (age - payload.ticks() + 1) / (float) CUT);
				if (volume <= 0.0F) stop();
			}
		}
	}
}
