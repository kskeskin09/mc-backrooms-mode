package com.kskeskin.backrooms.client;

import java.util.Random;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Client side of the reality collapse: camera shake that grows stronger and
 * "corrupted signal" overlays (colour-split bars, black frames, static).
 */
public final class GlitchEffect {
	private static final Random RANDOM = new Random();
	private static int duration;
	private static int age = -1;
	private static long lastCollapseMillis = Long.MIN_VALUE / 2;
	private static float yawOffset, pitchOffset;

	private GlitchEffect() {
	}

	public static void start(int durationTicks) {
		duration = Math.max(1, durationTicks);
		age = 0;
		lastCollapseMillis = System.currentTimeMillis();
		Minecraft.getInstance().getMusicManager().stopPlaying();
	}

	/** The collapse is running (or the player is still falling after it). */
	public static boolean isActive() {
		return active() || System.currentTimeMillis() - lastCollapseMillis < 40_000;
	}

	public static boolean recentlyCollapsed() {
		return System.currentTimeMillis() - lastCollapseMillis < 60_000;
	}

	private static boolean active() {
		return age >= 0 && age <= duration + 20;
	}

	/** 0..1, grows during the event, maximal for the final crack. */
	private static float intensity() {
		if (!active()) return 0;
		float x = Math.min(1.0F, age / (float) duration);
		return 0.15F + 0.85F * x * x;
	}

	static void tick(Minecraft client) {
		if (client.player == null) return;
		// undo last tick's shake, then apply a new one
		if (yawOffset != 0 || pitchOffset != 0) {
			client.player.setYRot(client.player.getYRot() - yawOffset);
			client.player.setXRot(client.player.getXRot() - pitchOffset);
			yawOffset = pitchOffset = 0;
		}
		if (!active()) {
			age = -1;
			return;
		}
		age++;
		float s = intensity() * 3.0F;
		yawOffset = (RANDOM.nextFloat() - 0.5F) * s;
		pitchOffset = (RANDOM.nextFloat() - 0.5F) * s;
		client.player.setYRot(client.player.getYRot() + yawOffset);
		client.player.setXRot(client.player.getXRot() + pitchOffset);
	}

	static void extractRenderState(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
		if (!active()) return;
		float k = intensity();
		int w = g.guiWidth(), h = g.guiHeight();

		// full black frames ("signal lost")
		if (RANDOM.nextFloat() < k * 0.07F) {
			g.fill(0, 0, w, h, 0xFF000000);
			return;
		}
		// colour split bars
		int bars = (int) (k * 9);
		for (int i = 0; i < bars; i++) {
			if (RANDOM.nextFloat() > k) continue;
			int y = RANDOM.nextInt(Math.max(1, h));
			int bh = 1 + RANDOM.nextInt(2 + (int) (k * 14));
			int shift = RANDOM.nextInt(w / 3 + 1);
			int color = switch (RANDOM.nextInt(4)) {
				case 0 -> 0x55FF00FF;
				case 1 -> 0x5500FFFF;
				case 2 -> 0x66000000;
				default -> 0x33FFFFFF;
			};
			g.fill(shift, y, w, y + bh, color);
		}
		// static noise speckles
		int specks = (int) (k * 160);
		for (int i = 0; i < specks; i++) {
			int x = RANDOM.nextInt(Math.max(1, w)), y = RANDOM.nextInt(Math.max(1, h));
			int v = RANDOM.nextInt(256);
			g.fill(x, y, x + 1 + RANDOM.nextInt(3), y + 1, 0x88000000 | (v << 16) | (v << 8) | v);
		}
		// darkening vignette that grows with the intensity
		int alpha = (int) (k * 90);
		g.fill(0, 0, w, h, alpha << 24);
	}
}
