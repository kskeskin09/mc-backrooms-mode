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

	private SanityEffects() {
	}

	/** 0 = nothing, 1 = sanity gone. */
	static float strength(Minecraft client) {
		if (client.level == null || client.player == null || !Backrooms.isBackrooms(client.level.dimension())
				|| client.player.isCreative() || client.player.isSpectator()) return 0.0F;
		float s = SanityHud.sanity(client);
		return Math.max(0.0F, Math.min(1.0F, (START - s) / START));
	}

	static void tick(Minecraft client) {
		float target = strength(client);
		shown += (target - shown) * 0.05F;
		if (shown > 0.02F) {
			if (ringing == null || ringing.isStopped() || !client.getSoundManager().isActive(ringing)) {
				ringing = new Ringing();
				client.getSoundManager().play(ringing);
			}
		} else if (ringing != null) {
			ringing.end();
			ringing = null;
		}
	}

	/** The dark edges: bands from the edge inwards, fading out. */
	public static void extractRenderState(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
		if (shown <= 0.01F) return;
		int w = g.guiWidth(), h = g.guiHeight();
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
		Ringing() {
			super(ModSounds.TINNITUS, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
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
			volume = 0.001F + 0.32F * shown * shown;
		}
	}
}
