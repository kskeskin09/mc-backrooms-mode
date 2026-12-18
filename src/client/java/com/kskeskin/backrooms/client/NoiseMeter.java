package com.kskeskin.backrooms.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;

import com.kskeskin.backrooms.event.Backrooms;
import com.kskeskin.backrooms.event.Noise;

/**
 * Kerem (2026-12-18): a stepped noise meter in the top-right corner, 15 bars from yellow (quiet) to red (loud),
 * showing how much noise you make right now: sneaking 1-2 bars, walking 3-4, running 7-8, a jump 6-7, a running
 * jump 10-11, and your voice by its loudness. It is the same scale the Watchman hears by ({@link Noise}).
 */
public final class NoiseMeter {
	private static final int BAR_W = 3, GAP = 1, MIN_H = 3, MARGIN = 6;
	private static final int YELLOW = 0xFFE03A, RED = 0xFF2A2A;

	private static boolean active;
	private static float shown, shownBefore;
	private static boolean wasOnGround = true;
	private static int jumpTicks;
	private static boolean runJump;
	private static float wobble;
	private static int wobbleTimer;
	/** Voice: blocks it carries (Noise scale) and when it was measured (ms). */
	private static volatile float voiceBlocks;
	private static volatile long voiceAt;

	private NoiseMeter() {
	}

	/** From the capture thread: the loudness of the frame just sent, as hearing blocks. */
	public static void voice(float blocks) {
		if (blocks > voiceBlocks || System.currentTimeMillis() - voiceAt > 120) voiceBlocks = blocks;
		voiceAt = System.currentTimeMillis();
	}

	static void tick(Minecraft client) {
		LocalPlayer p = client.player;
		active = p != null && client.level != null && Backrooms.isBackrooms(client.level.dimension())
				&& !p.isCreative() && !p.isSpectator();
		shownBefore = shown;
		if (!active) {
			shown = shownBefore = 0.0F;
			jumpTicks = 0;
			return;
		}
		double dx = p.getX() - p.xo, dz = p.getZ() - p.zo, dy = p.getY() - p.yo;
		double speed = Math.sqrt(dx * dx + dz * dz);
		boolean onGround = p.onGround();
		if (wasOnGround && !onGround && dy > 0.05 && !p.isInWater()) {
			jumpTicks = Noise.JUMP_TICKS;
			runJump = p.isSprinting();
		} else if (jumpTicks > 0) {
			jumpTicks--;
		}
		wasOnGround = onGround;
		// each pair (1-2, 3-4 ...) flickers between its two values
		if (--wobbleTimer <= 0) {
			wobbleTimer = 3 + p.getRandom().nextInt(5);
			wobble = p.getRandom().nextBoolean() ? 1.0F : 0.0F;
		}
		float target = Noise.movement(p.isCrouching(), p.isSprinting(), speed, jumpTicks, runJump, wobble);
		if (System.currentTimeMillis() - voiceAt < 250) target = Math.max(target, Math.round(Noise.bars(voiceBlocks)));
		target = Math.min(Noise.MAX, target);
		// up at once, down smoothly
		shown = target >= shown ? target : Math.max(target, shown - 0.6F);
	}

	static void extractRenderState(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
		if (!active) return;
		float pt = deltaTracker.getGameTimeDeltaPartialTick(false);
		float value = shownBefore + (shown - shownBefore) * pt;
		int lit = Math.round(value);
		int width = Noise.MAX * (BAR_W + GAP) - GAP;
		int x0 = g.guiWidth() - MARGIN - width;
		int bottom = MARGIN + MIN_H + Noise.MAX - 1;
		for (int i = 0; i < Noise.MAX; i++) {
			int x = x0 + i * (BAR_W + GAP);
			int top = bottom - (MIN_H + i);
			int color;
			if (i < lit) {
				float t = i / (float) (Noise.MAX - 1);
				color = 0xFF000000 | lerp(YELLOW, RED, t);
			} else {
				color = 0x70303030;
			}
			g.fill(x, top, x + BAR_W, bottom, color);
		}
	}

	private static int lerp(int a, int b, float t) {
		int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
		int gr = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
		int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
		return r << 16 | gr << 8 | bl;
	}
}
