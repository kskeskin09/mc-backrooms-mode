package com.kskeskin.backrooms.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import com.kskeskin.backrooms.ModSounds;

/**
 * Level 4 (Kerem): every now and then, far off somewhere in the empty station, the PA chimes and a muffled voice makes
 * an announcement nobody can understand. Never on a steady beat; each time from a different direction.
 */
public final class StationAnnouncements {
	private static final RandomSource RANDOM = RandomSource.create();
	private static int wait = -1;

	private StationAnnouncements() {
	}

	static void tick(Minecraft client, boolean inLevel4) {
		if (!inLevel4) {
			wait = -1;
			return;
		}
		if (TransitionOverlay.whiteness() > 0.5F) return;
		// the first one 40..90 s after arriving, then every 1.5..3 min
		if (wait < 0) wait = 800 + RANDOM.nextInt(1000);
		if (--wait > 0) return;
		wait = 1800 + RANDOM.nextInt(1800);   // 1.5 .. 3 min (Kerem)
		client.getSoundManager().play(new Announcement());
	}

	private static final class Announcement extends AbstractSoundInstance {
		Announcement() {
			super(ModSounds.STATION_ANNOUNCE, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
			this.relative = true;
			this.attenuation = SoundInstance.Attenuation.NONE;
			this.volume = 0.55F + RANDOM.nextFloat() * 0.2F;
			this.pitch = 0.96F + RANDOM.nextFloat() * 0.08F;
			double a = RANDOM.nextDouble() * Math.PI * 2;
			this.x = Math.cos(a) * 8;
			this.y = 3;
			this.z = Math.sin(a) * 8;
		}
	}
}
