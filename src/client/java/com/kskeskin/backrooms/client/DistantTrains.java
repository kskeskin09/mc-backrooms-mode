package com.kskeskin.backrooms.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import com.kskeskin.backrooms.ModSounds;

/** Level 5 (Kerem): now and then a train rumbles past somewhere far away in the tunnels, each time from elsewhere. */
public final class DistantTrains {
	private static final RandomSource RANDOM = RandomSource.create();
	private static int wait = -1;

	private DistantTrains() {
	}

	static void tick(Minecraft client, boolean inLevel5) {
		if (!inLevel5) {
			wait = -1;
			return;
		}
		if (TransitionOverlay.whiteness() > 0.5F) return;
		// the first one 20..40 s after arriving, then every 40 s..2 min (Kerem)
		if (wait < 0) wait = 400 + RANDOM.nextInt(401);
		if (--wait > 0) return;
		wait = 800 + RANDOM.nextInt(1601);
		if (GhostTrainClient.active()) return;
		client.getSoundManager().play(new Far());
	}

	private static final class Far extends AbstractSoundInstance {
		Far() {
			super(ModSounds.DISTANT_TRAIN, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
			this.relative = true;
			this.attenuation = SoundInstance.Attenuation.NONE;
			this.volume = 0.45F + RANDOM.nextFloat() * 0.3F;
			this.pitch = 0.9F + RANDOM.nextFloat() * 0.15F;
			double a = RANDOM.nextDouble() * Math.PI * 2;
			this.x = Math.cos(a) * 10;
			this.y = -1;
			this.z = Math.sin(a) * 10;
		}
	}
}
