package com.kskeskin.backrooms.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * "Waking up" effect: eyelids (black areas above and below an elliptic opening) that open
 * slowly, with a couple of heavy blinks, while the view stays dim for a bit.
 */
public final class WakeUpOverlay {
	/** time (ms) -> eye openness (0 closed .. 1 fully open). */
	private static final float[][] KEYS = {
			{0, 0},
			{1467, 0F},
			{2000, 0.22F},
			{2333, 0.18F},
			{2433, 0F},
			{2867, 0F},
			{3333, 0.42F},
			{3667, 0.38F},
			{3747, 0.03F},
			{3867, 0.02F},
			{4200, 0.5F},
			{4467, 0.47F},
			{4533, 0.1F},
			{4633, 0.45F},
			{5600, 0.92F},
			{6133, 1.0F}
	};
	private static final long DURATION = 7_000;

	private static long startMillis = -1;
	private static long holdUntil = -1;

	private WakeUpOverlay() {
	}

	public static void start() {
		startMillis = System.currentTimeMillis();
		holdUntil = -1;
	}

	/** The screen is (still) black. */
	public static boolean isClosed() {
		return holdUntil > System.currentTimeMillis();
	}

	/** Keep the screen black (used while dead / respawning after the collapse). */
	public static void holdClosed() {
		holdUntil = System.currentTimeMillis() + 4000;
	}

	static void tick() {
		if (startMillis >= 0 && System.currentTimeMillis() - startMillis > DURATION) startMillis = -1;
	}

	private static float openness(long t) {
		for (int i = 1; i < KEYS.length; i++) {
			if (t <= KEYS[i][0]) {
				float t0 = KEYS[i - 1][0], t1 = KEYS[i][0];
				float f = (t - t0) / Math.max(1, t1 - t0);
				f = f * f * (3 - 2 * f); // smoothstep
				return KEYS[i - 1][1] + (KEYS[i][1] - KEYS[i - 1][1]) * f;
			}
		}
		return 1.0F;
	}

	static void extractRenderState(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
		long now = System.currentTimeMillis();
		int w = g.guiWidth(), h = g.guiHeight();
		if (startMillis < 0) {
			if (holdUntil > now) g.fill(0, 0, w, h, 0xFF000000);
			return;
		}
		long t = now - startMillis;
		float open = openness(t);

		// dim, slightly warm haze that fades out after the eyes are open
		float haze = Math.max(0, 1.0F - t / (float) DURATION);
		int hazeA = (int) (haze * 150);
		g.fill(0, 0, w, h, (hazeA << 24) | 0x0A0800);

		if (open <= 0.001F) {
			g.fill(0, 0, w, h, 0xFF000000);
			return;
		}

		float cx = w / 2.0F, cy = h / 2.0F;
		float halfH = open * h * 0.62F;
		float halfW = w * (0.55F + 0.45F * open);
		for (int y = 0; y < h; y++) {
			float dy = Math.abs(y + 0.5F - cy);
			drawRow(g, y, w, cx, dy, halfW, halfH, 1.0F, 0xFF000000);
			drawRow(g, y, w, cx, dy, halfW, halfH, 0.88F, 0x88000000);
			drawRow(g, y, w, cx, dy, halfW, halfH, 0.76F, 0x40000000);
		}
	}

	/** Fills the part of row y that lies outside an ellipse scaled by {@code scale}. */
	private static void drawRow(GuiGraphicsExtractor g, int y, int w, float cx, float dy, float halfW, float halfH, float scale, int color) {
		float hh = halfH * scale, hw = halfW * scale;
		if (dy >= hh) {
			if (scale == 1.0F) g.fill(0, y, w, y + 1, color);
			return;
		}
		float r = dy / hh;
		float xw = hw * (float) Math.sqrt(1 - r * r);
		int left = Math.round(cx - xw), right = Math.round(cx + xw);
		if (left > 0) g.fill(0, y, left, y + 1, color);
		if (right < w) g.fill(right, y, w, y + 1, color);
	}
}
