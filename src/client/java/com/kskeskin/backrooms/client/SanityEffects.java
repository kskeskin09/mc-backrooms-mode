package com.kskeskin.backrooms.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

import com.kskeskin.backrooms.ModSounds;
import com.kskeskin.backrooms.event.Backrooms;

/**
 * Low sanity (Kerem): the edges of the screen darken and a thin ringing in the ears grows, both the stronger the
 * lower it gets. Nothing below 70 %; the most at 0.
 */
public final class SanityEffects {
	/** Sanity (out of 20) where it starts. */
	private static final float START = 14.0F;
	private static final int BANDS = 24;
	private static float shown;
	private static Ringing ringing;
	/** Below half (Kerem): static in the ears and a grain on the picture, growing slowly. */
	private static final float HALF = 10.0F;
	private static float grain;
	private static Ringing hiss;
	private static final java.util.Random NOISE = new java.util.Random();

	private SanityEffects() {
	}

	/** 0 = nothing, 1 = sanity gone. */
	static float strength(Minecraft client) {
		if (client.level == null || client.player == null || !Backrooms.isBackrooms(client.level.dimension())
				|| client.player.isCreative() || client.player.isSpectator()) return 0.0F;
		float s = SanityHud.sanity(client);
		return Math.max(0.0F, Math.min(1.0F, (START - s) / START));
	}

	/** 0 above half sanity, 1 at none. */
	static float belowHalf(Minecraft client) {
		if (strength(client) <= 0.0F) return 0.0F;
		float s = SanityHud.sanity(client);
		return Math.max(0.0F, Math.min(1.0F, (HALF - s) / HALF));
	}

	static void tick(Minecraft client) {
		float target = strength(client);
		shown += (target - shown) * 0.05F;
		// slowly: the grain creeps in over ~10 s rather than snapping on
		grain += (belowHalf(client) - grain) * 0.01F;
		if (grain > 0.01F) {
			if (hiss == null || hiss.isStopped() || !client.getSoundManager().isActive(hiss)) {
				hiss = new Ringing(com.kskeskin.backrooms.ModSounds.STATIC, true);
				client.getSoundManager().play(hiss);
			}
		} else if (hiss != null) {
			hiss.end();
			hiss = null;
		}
		if (shown > 0.02F) {
			if (ringing == null || ringing.isStopped() || !client.getSoundManager().isActive(ringing)) {
				ringing = new Ringing(ModSounds.TINNITUS, false);
				client.getSoundManager().play(ringing);
			}
		} else if (ringing != null) {
			ringing.end();
			ringing = null;
		}
	}

	/** The dark edges: bands from the edge inwards, fading out. */
	public static void extractRenderState(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
		int w = g.guiWidth(), h = g.guiHeight();
		if (grain > 0.01F) {
			// the picture "crawls": fine specks, light and dark, new every frame
			int dots = (int) (grain * w * h / 30);
			for (int i = 0; i < dots; i++) {
				int x = NOISE.nextInt(w), y = NOISE.nextInt(h);
				int a = (int) (grain * (20 + NOISE.nextInt(50)));
				int c = NOISE.nextBoolean() ? 0xFFFFFF : 0x000000;
				g.fill(x, y, x + 1, y + 1, a << 24 | c);
			}
		}
		if (shown <= 0.01F) return;
		float reach = 0.12F + 0.16F * shown;    // how far in from the edges
		float maxAlpha = 0.25F + 0.4F * shown;
		int depthX = Math.max(1, (int) (w * reach)), depthY = Math.max(1, (int) (h * reach));
		for (int i = 0; i < BANDS; i++) {
			float f = 1.0F - (float) i / BANDS;
			int alpha = (int) (255 * maxAlpha * shown * f * f / 6.0F);
			if (alpha <= 0) continue;
			int color = alpha << 24;
			int x1 = depthX * (i + 1) / BANDS, y1 = depthY * (i + 1) / BANDS;
			// each band is one ring; the rings overlap, so the edge gets the darkest
			g.fill(0, 0, w, y1, color);
			g.fill(0, h - y1, w, h, color);
			g.fill(0, y1, x1, h - y1, color);
			g.fill(w - x1, y1, w, h - y1, color);
		}
	}

	private static final class Ringing extends AbstractTickableSoundInstance {
		private final boolean isStatic;

		Ringing(net.minecraft.sounds.SoundEvent sound, boolean isStatic) {
			super(sound, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
			this.isStatic = isStatic;
			this.looping = true;
			this.delay = 0;
			this.volume = 0.001F;
			this.relative = true;
			this.attenuation = SoundInstance.Attenuation.NONE;
		}

		void end() {
			stop();
		}

		@Override
		public void tick() {
			// faint: at most about a third of full volume, and only really there when sanity is low
			volume = isStatic ? 0.001F + 0.28F * grain : 0.001F + 0.32F * shown * shown;
		}
	}
}
