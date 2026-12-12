package com.kskeskin.backrooms.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The white room transition on screen: the room glows brighter until everything is white (while the
 * hum rises, see HumSoundInstance), then, in the new level, the white slowly fades away.
 */
public final class TransitionOverlay {
	/** Matches LevelTransition.RISE_TICKS (3 s). */
	private static final long RISE = 3_000;
	private static final long HOLD = 800;
	private static final long FADE = 2_800;
	/** If the server never says we arrived, fade anyway. */
	private static final long GIVE_UP = 8_000;

	private static long riseStart = -1;
	private static long arrived = -1;

	private TransitionOverlay() {
	}

	public static void startRise() {
		riseStart = System.currentTimeMillis();
		arrived = -1;
	}

	public static void arrive() {
		arrived = System.currentTimeMillis();
		riseStart = -1;
	}

	/** 0..1: how far the glow has risen (for the hum). */
	public static float rise() {
		if (riseStart < 0) return 0;
		float f = Math.min(1F, (System.currentTimeMillis() - riseStart) / (float) RISE);
		return f;
	}

	/** Current whiteness of the screen, 0..1. */
	public static float whiteness() {
		long now = System.currentTimeMillis();
		if (riseStart >= 0) {
			long t = now - riseStart;
			if (t > GIVE_UP) {
				arrived = riseStart + RISE;
				riseStart = -1;
			} else {
				float f = Math.min(1F, t / (float) RISE);
				return f * f * f; // slow at first, then fast
			}
		}
		if (arrived >= 0) {
			long t = now - arrived;
			if (t < HOLD) return 1F;
			float f = (t - HOLD) / (float) FADE;
			if (f >= 1F) {
				arrived = -1;
				return 0F;
			}
			float k = 1F - f;
			return k * k;
		}
		return 0F;
	}

	public static boolean isActive() {
		return riseStart >= 0 || arrived >= 0;
	}

	static void extractRenderState(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
		float w = whiteness();
		if (w <= 0) return;
		int alpha = Math.min(255, (int) (w * 255));
		g.fill(0, 0, g.guiWidth(), g.guiHeight(), (alpha << 24) | 0xFFFFFF);
	}
}
