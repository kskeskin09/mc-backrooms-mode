package com.kskeskin.backrooms.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

import com.kskeskin.backrooms.ModSounds;

/** The ever present fluorescent light hum of Level 0 (looping, follows the player). */
public class HumSoundInstance extends AbstractTickableSoundInstance {
	private static HumSoundInstance current;
	private int age;
	/** A scare cut the power (Level 0's dark corridor): silent until it comes back. */
	static boolean muted;

	private HumSoundInstance() {
		super(ModSounds.FLUORESCENT_HUM, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
		this.looping = true;
		this.delay = 0;
		this.volume = 0.01F;
		this.relative = true;
		this.attenuation = SoundInstance.Attenuation.NONE;
	}

	static void tickAmbience(Minecraft client, boolean inLevel0) {
		if (inLevel0) {
			if (current == null || current.isStopped() || !client.getSoundManager().isActive(current)) {
				current = new HumSoundInstance();
				client.getSoundManager().play(current);
			}
		} else if (current != null) {
			current.stopHum();
			current = null;
		}
	}

	private void stopHum() {
		stop();
	}

	@Override
	public void tick() {
		age++;
		// steady hum (like real tubes); only a very slow, barely audible swell
		float target = 0.55F + 0.03F * (float) Math.sin(age * 0.031);
		float fadeIn = Math.min(1.0F, age / 60.0F);
		// white room: the hum swells and rises in pitch until the screen is white
		float rise = TransitionOverlay.rise();
		target += 0.45F * rise;
		pitch = 1.0F + 0.7F * rise * rise;
		if (muted) volume *= 0.2F;
		else volume += (target * fadeIn - volume) * 0.2F;
	}
}
