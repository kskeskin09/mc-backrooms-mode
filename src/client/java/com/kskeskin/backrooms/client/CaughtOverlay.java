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
 * Caught by a Weeping: the view turns to it, and black dust pours out of it until the whole screen is black.
 * Rescued: the dust clears quickly. Taken: the wake-up effect takes over.
 */
public final class CaughtOverlay {
	/** Time until the screen is completely black (ms); the catch itself lasts 3 s. */
	private static final long FILL_MS = 2600;
	private static final long CLEAR_MS = 500;
	private static final int SPECKS = 700;

	private static int entityId = -1;
	private static long start = -1;
	private static long clearStart = -1;
	private static float clearFrom;

	private CaughtOverlay() {
	}

	static void receive(CaughtPayload payload) {
		if (payload.state() == CaughtPayload.START) {
			entityId = payload.entityId();
			start = System.currentTimeMillis();
			clearStart = -1;
		} else if (payload.state() == CaughtPayload.RESCUED) {
			clearFrom = progress();
			clearStart = System.currentTimeMillis();
			entityId = -1;
			start = -1;
		} else {
			// taken: the eyes-opening effect (already started) covers the screen from here on
			entityId = -1;
			start = -1;
			clearStart = -1;
		}
	}

	private static float progress() {
		if (start < 0) return 0;
		return Math.min(1.0F, (System.currentTimeMillis() - start) / (float) FILL_MS);
	}

	/** Each tick while caught: turn the view to the creature's face. */
	static void tick(Minecraft client) {
		if (start < 0 || client.player == null || client.level == null) return;
		Entity e = client.level.getEntity(entityId);
		if (e == null) return;
		Vec3 eye = client.player.getEyePosition();
		Vec3 to = e.getEyePosition().subtract(eye);
		float yaw = (float) (Mth.atan2(to.z, to.x) * (180.0 / Math.PI)) - 90.0F;
		float pitch = (float) -(Mth.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)) * (180.0 / Math.PI));
		float cy = client.player.getYRot(), cp = client.player.getXRot();
		float ny = cy + Mth.wrapDegrees(yaw - cy) * 0.35F;
		float np = cp + (pitch - cp) * 0.35F;
		client.player.setYRot(ny);
		client.player.setXRot(np);
		client.player.setYHeadRot(ny);
		client.player.yRotO = ny;
		client.player.xRotO = np;
	}

	static void extractRenderState(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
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
		int w = g.guiWidth(), h = g.guiHeight();
		float cx = w / 2.0F, cy = h / 2.0F;
		float maxR = (float) Math.sqrt(cx * cx + cy * cy) * 1.1F;
		// a cloud of black specks bursting out of the creature (the middle of the view), thicker and wider over time
		Random r = new Random(1234);
		long now = System.currentTimeMillis();
		int count = (int) (SPECKS * Math.min(1.0F, p * 1.6F));
		for (int i = 0; i < count; i++) {
			double ang = r.nextDouble() * Math.PI * 2 + (now % 100000) / 4000.0 * (r.nextBoolean() ? 1 : -1) * 0.2;
			float spread = (float) Math.pow(r.nextDouble(), 0.6);
			float rad = maxR * spread * Math.min(1.0F, p * 1.3F + 0.05F);
			int x = (int) (cx + Math.cos(ang) * rad);
			int y = (int) (cy + Math.sin(ang) * rad * 0.8F);
			int s = 2 + (int) (r.nextFloat() * (6 + 30 * p));
			int alpha = (int) (255 * Math.min(1.0F, 0.5F + p));
			g.fill(x - s / 2, y - s / 2, x + s / 2, y + s / 2, (alpha << 24));
		}
		// and underneath, the whole screen darkens until it is black
		int veil = (int) (255 * Math.max(0.0F, Math.min(1.0F, (p - 0.35F) / 0.65F)));
		if (veil > 0) g.fill(0, 0, w, h, veil << 24);
	}
}
