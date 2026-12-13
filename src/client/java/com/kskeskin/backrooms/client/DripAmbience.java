package com.kskeskin.backrooms.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import com.kskeskin.backrooms.ModSounds;

/**
 * Level 1: water dripping somewhere far away in the garage, muffled, about once every two seconds (never on a
 * steady beat), each drop from a slightly different direction.
 */
public final class DripAmbience {
	private static final RandomSource RANDOM = RandomSource.create();
	private static int wait = 20;
	/** Inside the exit stairwell: no drips (the server says when). */
	private static boolean muted;

	public static void setMuted(boolean m) {
		muted = m;
	}

	private DripAmbience() {
	}

	static void tick(Minecraft client, boolean inLevel1) {
		if (!inLevel1) muted = false;
		if (!inLevel1 || muted || TransitionOverlay.whiteness() > 0.5F) return;
		if (--wait > 0) return;
		// ~1 per second on average: 0.55 .. 1.5 s, sometimes a quick double drop
		wait = RANDOM.nextFloat() < 0.12F ? 8 + RANDOM.nextInt(10) : 22 + RANDOM.nextInt(40);   // Kerem: half as often as before
		client.getSoundManager().play(new Drop());
	}

	private static final class Drop extends AbstractSoundInstance {
		Drop() {
			super(ModSounds.WATER_DRIP, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
			this.relative = true;
			this.attenuation = SoundInstance.Attenuation.NONE;
			this.volume = 0.18F + RANDOM.nextFloat() * 0.22F;
			this.pitch = 0.85F + RANDOM.nextFloat() * 0.3F;
			// a direction around the listener (for left/right panning)
			double a = RANDOM.nextDouble() * Math.PI * 2;
			this.x = Math.cos(a) * 6;
			this.y = 1;
			this.z = Math.sin(a) * 6;
		}
	}
}
