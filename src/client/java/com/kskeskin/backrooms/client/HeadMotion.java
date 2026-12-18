package com.kskeskin.backrooms.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

import com.kskeskin.backrooms.event.Backrooms;

/**
 * In the Backrooms the head moves like a real one (Kerem): looking around, it leans a little into the turn and settles
 * back; walking and running it sways side to side with the steps (more when running). All small, a few degrees at most.
 * Applied to the first-person camera only (Camera mixin).
 */
public final class HeadMotion {
	private static long lastNanos;
	private static float lastYaw = Float.NaN, lastPitch;
	private static float roll, lean, pitchOff, yawOff;
	private static float stepPhase;
	/** Smoothed turning speed (degrees per second), for the motion blur. */
	private static float turnSpeed, tiltSpeed;

	private static final java.util.Random SHAKE = new java.util.Random();

	private HeadMotion() {
	}

	private static boolean active(Minecraft client) {
		LocalPlayer p = client.player;
		return p != null && client.level != null && Backrooms.isBackrooms(client.level.dimension()) && !p.isSpectator()
				&& client.options.getCameraType().isFirstPerson();
	}

	/** Called once per frame from the camera, before it sets its rotation; returns {yaw offset, pitch offset}. */
	public static float[] frame(float yaw, float pitch) {
		Minecraft client = Minecraft.getInstance();
		long now = System.nanoTime();
		float dt = lastNanos == 0 ? 0.016F : Math.min(0.1F, (now - lastNanos) / 1.0e9F);
		lastNanos = now;
		if (!active(client)) {
			roll = lean = pitchOff = yawOff = turnSpeed = tiltSpeed = 0.0F;
			lastYaw = Float.NaN;
			return new float[]{0.0F, 0.0F};
		}
		LocalPlayer p = client.player;
		// how fast the view turns (degrees per second)
		float turn = Float.isNaN(lastYaw) || dt <= 0 ? 0.0F : wrap(yaw - lastYaw) / dt;
		float tilt = Float.isNaN(lastYaw) || dt <= 0 ? 0.0F : (pitch - lastPitch) / dt;
		lastYaw = yaw;
		lastPitch = pitch;
		turnSpeed += (Math.abs(turn) - turnSpeed) * Math.min(1.0F, dt * 12.0F);
		tiltSpeed += (Math.abs(tilt) - tiltSpeed) * Math.min(1.0F, dt * 12.0F);
		// lean into the turn, eased in and out
		float leanTarget = clamp(turn * 0.015F, -3.6F, 3.6F); // a bit more since 0.14.4 (Kerem)
		lean += (leanTarget - lean) * Math.min(1.0F, dt * 6.0F);
		// steps: the head rocks side to side once per two steps, nods once per step
		double speed = Math.sqrt(p.getDeltaMovement().x * p.getDeltaMovement().x + p.getDeltaMovement().z * p.getDeltaMovement().z);
		boolean moving = p.onGround() && speed > 0.03;
		// the more tired from running, the more the head rolls and nods (Kerem), up to about twice as much
		float tired = Stamina.tiredness();
		float amp = (!moving ? 0.0F : p.isSprinting() ? 2.1F : 1.0F) * (1.0F + 1.2F * tired);
		stepPhase += dt * (p.isSprinting() ? 7.6F : 5.4F);
		float sway = (float) Math.sin(stepPhase) * amp;
		float nod = (float) Math.abs(Math.sin(stepPhase)) * amp * 0.45F;
		// a slow, barely-there drift even standing still, like a real head never holds perfectly still
		float idle = (float) Math.sin(now / 1.0e9 * 0.7) * (0.35F + 1.1F * tired * tired);   // panting: sways even standing
		float rollTarget = lean + sway + idle;
		roll += (rollTarget - roll) * Math.min(1.0F, dt * 8.0F);
		pitchOff += ((nod + clamp(-tilt * 0.004F, -0.8F, 0.8F)) - pitchOff) * Math.min(1.0F, dt * 8.0F);
		yawOff += ((sway * 0.35F) - yawOff) * Math.min(1.0F, dt * 8.0F);
		// caught by a Weeping: the view trembles, harder and harder (Kerem)
		float shake = Math.max(CaughtOverlay.shake(), ClientScares.shake());
		if (shake > 0.0F) {
			float sy = (SHAKE.nextFloat() - 0.5F) * 2 * shake, sp = (SHAKE.nextFloat() - 0.5F) * 2 * shake;
			roll += (SHAKE.nextFloat() - 0.5F) * shake;
			return new float[]{yawOff + sy, pitchOff + sp};
		}
		return new float[]{yawOff, pitchOff};
	}

	/**
	 * The slight motion blur while looking around (Kerem): which of the post effects motion_blur_{x,y}{1,2,3}, or null.
	 * Only when the view turns fast; a few pixels at most, along the way it turns.
	 */
	public static net.minecraft.resources.Identifier blur() {
		boolean x = turnSpeed >= tiltSpeed;
		float v = Math.max(turnSpeed, tiltSpeed);
		int r = v > 420 ? 3 : v > 240 ? 2 : v > 120 ? 1 : 0;
		if (r == 0) return null;
		return com.kskeskin.backrooms.BackroomsMod.id("motion_blur_" + (x ? "x" : "y") + r);
	}

	/** Roll (degrees) for this frame. */
	public static float roll() {
		return roll;
	}

	private static float wrap(float a) {
		a %= 360.0F;
		if (a >= 180.0F) a -= 360.0F;
		if (a < -180.0F) a += 360.0F;
		return a;
	}

	private static float clamp(float v, float lo, float hi) {
		return Math.max(lo, Math.min(hi, v));
	}
}
