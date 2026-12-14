package com.kskeskin.backrooms.client;

import java.util.Random;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import com.kskeskin.backrooms.net.CaughtPayload;

/**
 * Caught by a Weeping (Kerem, v0.12.1), all within about 1.2 s: with its scream the picture starts to crawl, hardest
 * at the edges (like at low sanity); it throws black dust all over the screen, not only the middle, and the light
 * turns red; the view shakes, harder the more dust there is and the redder it gets. When the dust has covered the
 * whole face the screen is black, and the player dies (the death screen follows; it stays black behind it).
 * Rescued (it was removed): the dust clears quickly.
 */
public final class CaughtOverlay {
	/** Time until the dust has covered everything (ms). */
	private static final long FILL_MS = 1200;
	private static final long CLEAR_MS = 500;
	private static final int SPECKS = 900;

	private static int entityId = -1;
	private static long start = -1;
	private static long clearStart = -1;
	private static float clearFrom;
	/** Taken: black until the player is alive again (respawned). */
	private static long takenAt = -1;
	private static boolean sawDead;
	private static final Random NOISE = new Random();

	private CaughtOverlay() {
	}

	static void receive(CaughtPayload payload) {
		if (payload.state() == CaughtPayload.START) {
			entityId = payload.entityId();
			start = System.currentTimeMillis();
			clearStart = -1;
			takenAt = -1;
		} else if (payload.state() == CaughtPayload.RESCUED) {
			clearFrom = progress();
			clearStart = System.currentTimeMillis();
			entityId = -1;
			start = -1;
		} else {
			// taken: stays black, the player dies
			entityId = -1;
			start = -1;
			clearStart = -1;
			takenAt = System.currentTimeMillis();
			sawDead = false;
		}
	}

	private static float progress() {
		if (start < 0) return 0;
		return Math.min(1.0F, (System.currentTimeMillis() - start) / (float) FILL_MS);
	}

	/** How hard the view shakes now (degrees), for HeadMotion. */
	public static float shake() {
		if (start < 0) return 0.0F;
		float p = progress();
		return 0.3F + 4.5F * p * p;
	}

	/** Each tick while caught: turn the view to the creature's face. */
	static void tick(Minecraft client) {
		if (takenAt >= 0 && client.player != null) {
			if (!client.player.isAlive()) sawDead = true;
			else if (sawDead || System.currentTimeMillis() - takenAt > 8000) takenAt = -1;   // respawned
		}
		if (start < 0 || client.player == null || client.level == null) return;
		Entity e = client.level.getEntity(entityId);
		if (e == null) return;
		Vec3 eye = client.player.getEyePosition();
		Vec3 to = e.getEyePosition().subtract(eye);
		float yaw = (float) (Mth.atan2(to.z, to.x) * (180.0 / Math.PI)) - 90.0F;
		float pitch = (float) -(Mth.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)) * (180.0 / Math.PI));
		float cy = client.player.getYRot(), cp = client.player.getXRot();
		float ny = cy + Mth.wrapDegrees(yaw - cy) * 0.45F;
		float np = cp + (pitch - cp) * 0.45F;
		client.player.setYRot(ny);
		client.player.setXRot(np);
		client.player.setYHeadRot(ny);
		client.player.yRotO = ny;
		client.player.xRotO = np;
	}

	static void extractRenderState(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
		int w = g.guiWidth(), h = g.guiHeight();
		if (takenAt >= 0) {
			g.fill(0, 0, w, h, 0xFF000000);
			return;
		}
		float p;
		if (start >= 0) {
			p = progress();
		} else if (clearStart >= 0) {
			float t = (System.currentTimeMillis() - clearStart) / (float) CLEAR_MS;
			if (t >= 1) {
				clearStart = -1;
				return;
			}
			p = clearFrom * (1 - t);
		} else {
			return;
		}
		// the light turns red
		int red = (int) (170 * Math.pow(p, 1.1));
		if (red > 0) g.fill(0, 0, w, h, red << 24 | 0x900000);
		// the picture crawls, hardest at the edges
		int dots = (int) ((0.25F + 0.75F * p) * w * h / 14);
		for (int i = 0; i < dots; i++) {
			int x, y;
			if (NOISE.nextFloat() < 0.75F) {
				// near an edge: the closer to it, the more
				float in = (float) Math.pow(NOISE.nextFloat(), 2.5) * (0.2F + 0.3F * p);
				switch (NOISE.nextInt(4)) {
					case 0 -> { x = (int) (in * w); y = NOISE.nextInt(h); }
					case 1 -> { x = w - 1 - (int) (in * w); y = NOISE.nextInt(h); }
					case 2 -> { x = NOISE.nextInt(w); y = (int) (in * h); }
					default -> { x = NOISE.nextInt(w); y = h - 1 - (int) (in * h); }
				}
			} else {
				x = NOISE.nextInt(w);
				y = NOISE.nextInt(h);
			}
			int a = (int) ((0.35F + 0.6F * p) * (60 + NOISE.nextInt(120)));
			int c = NOISE.nextBoolean() ? 0xFFFFFF : (NOISE.nextBoolean() ? 0x000000 : 0x700000);
			g.fill(x, y, x + 1, y + 1, Math.min(255, a) << 24 | c);
		}
		// black dust thrown out of it (the middle of the view) towards every part of the screen; it stays where it lands
		Random r = new Random(1234);
		float cx = w / 2.0F, cy = h / 2.0F;
		for (int i = 0; i < SPECKS; i++) {
			float tx = r.nextFloat() * w, ty = r.nextFloat() * h;
			float launch = r.nextFloat() * 0.75F;           // when it is thrown (in p)
			float size0 = 3 + r.nextFloat() * 5;
			float wobble = r.nextFloat() * 6.28F;
			if (p < launch) continue;
			float f = Math.min(1.0F, (p - launch) / 0.18F);  // flight
			f = 1 - (1 - f) * (1 - f);
			float x = cx + (tx - cx) * f + (float) Math.sin(wobble + p * 20) * 2;
			float y = cy + (ty - cy) * f + (float) Math.cos(wobble + p * 17) * 2;
			// it spreads where it lands, more and more
			int s = (int) (size0 + (w / 9.0F) * Math.max(0.0F, p - launch) * (0.6F + r.nextFloat()));
			int alpha = (int) (255 * Math.min(1.0F, 0.6F + 0.5F * f));
			g.fill((int) x - s / 2, (int) y - s / 2, (int) x + s / 2 + 1, (int) y + s / 2 + 1, alpha << 24 | 0x050303);
		}
		// the last gaps close: the whole face is covered
		int veil = (int) (255 * Math.max(0.0F, Math.min(1.0F, (p - 0.85F) / 0.15F)));
		if (veil > 0) g.fill(0, 0, w, h, veil << 24);
	}
}
