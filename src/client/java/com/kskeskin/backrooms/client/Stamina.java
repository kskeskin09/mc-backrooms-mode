package com.kskeskin.backrooms.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import com.kskeskin.backrooms.ModSounds;
import com.kskeskin.backrooms.event.Backrooms;

/**
 * Stamina in the Backrooms: enough for 10 s of non-stop sprinting (walking costs nothing), back to full in 5 s.
 * Run dry and you can't sprint again until it is above 30 %. A bar shows over the experience bar while you sprint
 * or it refills (red for the last 3 s of running). While it refills you are out of breath: one breathing cycle after
 * another, heavier the lower it is; once full, the last breath ends and it is quiet.
 */
public final class Stamina {
	private static final float DRAIN = 1.0F / 200.0F;   // 10 s (Kerem)
	private static final float REFILL = 1.0F / 100.0F;  // 5 s
	private static final float RED_BELOW = 0.3F;        // 3 s of running left
	private static final float RUN_AGAIN_ABOVE = 0.3F;

	private static final int BAR_WIDTH = 182;
	private static final int FADE_TICKS = 10;

	private static float stamina = 1.0F;
	private static float shown = 1.0F, shownBefore = 1.0F;
	private static boolean exhausted;
	/** Ticks the bar stays at 0 after running dry, before it starts to refill (Kerem: 1 s). */
	private static int emptyHold;
	private static final int EMPTY_HOLD_TICKS = 20;
	private static int visible;          // ticks of bar left (always shown in the Backrooms now)
	private static int breathLeft;       // ticks until the current breath ends
	private static boolean active;

	private Stamina() {
	}

	/** How tired: 0 rested (full stamina) .. 1 worn out (empty or exhausted). */
	public static float tiredness() {
		if (!active) return 0.0F;
		return exhausted ? 1.0F : 1.0F - stamina;
	}

	/** Must the player stop / not start sprinting? */
	public static boolean blocked() {
		return active && exhausted;
	}

	static void tick(Minecraft client) {
		LocalPlayer p = client.player;
		active = p != null && client.level != null && Backrooms.isBackrooms(client.level.dimension())
				&& !p.isCreative() && !p.isSpectator();
		if (!active) {
			stamina = shown = shownBefore = 1.0F;
			exhausted = false;
			emptyHold = 0;
			visible = 0;
			breathLeft = 0;
			return;
		}
		double dx = p.getX() - p.xo, dz = p.getZ() - p.zo;
		boolean running = p.isSprinting() && dx * dx + dz * dz > 1.0E-4;
		if (running) {
			stamina = Math.max(0.0F, stamina - DRAIN);
			if (stamina <= 0.0F) {
				exhausted = true;
				emptyHold = EMPTY_HOLD_TICKS;
				p.setSprinting(false);
			}
		} else if (emptyHold > 0) {
			emptyHold--;
		} else {
			stamina = Math.min(1.0F, stamina + REFILL);
		}
		if (exhausted && stamina > RUN_AGAIN_ABOVE) exhausted = false;
		shownBefore = shown;
		shown = stamina;
		// Kerem: the bar never hides, a full one is shown as a full white bar
		visible = FADE_TICKS;
		breathe(client, p, running);
	}

	/** Out of breath while it refills; a breath that has started always ends (no cut-off). */
	private static void breathe(Minecraft client, LocalPlayer p, boolean running) {
		if (breathLeft > 0) {
			breathLeft--;
			return;
		}
		if (running || stamina >= 1.0F) return;
		SoundEvent sound;
		float volume;
		if (stamina < 0.4F) {
			sound = ModSounds.BREATH_HEAVY;
			breathLeft = 21;
			volume = 0.85F + (0.4F - stamina) * 0.4F;
		} else if (stamina < 0.7F) {
			sound = ModSounds.BREATH_MEDIUM;
			breathLeft = 29;
			volume = 0.5F + (0.7F - stamina) * 0.8F;
		} else {
			sound = ModSounds.BREATH_LIGHT;
			breathLeft = 42;
			volume = 0.2F + (1.0F - stamina) * 0.8F;
		}
		volume *= 1.0F / 3.0F;   // Kerem: a third of the original
		client.getSoundManager().play(new SimpleSoundInstance(sound, SoundSource.PLAYERS, volume, 1.0F,
				RandomSource.create(), p.getX(), p.getEyeY() - 0.2, p.getZ()));
	}

	static void extractRenderState(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
		if (!active || visible <= 0) return;
		float pt = deltaTracker.getGameTimeDeltaPartialTick(false);
		float value = shownBefore + (shown - shownBefore) * pt;
		int alpha = (int) (255 * Math.min(1.0F, (visible - (visible < FADE_TICKS ? pt : 0)) / FADE_TICKS));
		if (alpha <= 4) return;
		int x = g.guiWidth() / 2 - BAR_WIDTH / 2;
		int y = g.guiHeight() - 29;
		boolean red = value <= RED_BELOW || exhausted;
		int fill = red ? 0xD83A3A : 0xE6E6E6;
		g.fill(x - 1, y - 1, x + BAR_WIDTH + 1, y + 4, (Math.min(alpha, 200) << 24) | 0x101010);
		g.fill(x, y, x + Math.round(BAR_WIDTH * value), y + 3, (alpha << 24) | fill);
	}
}
