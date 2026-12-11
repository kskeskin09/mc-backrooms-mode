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
		// fade in, then a tiny unsteady wobble like a tired ballast
		float target = 0.55F + 0.05F * (float) Math.sin(age * 0.07) + (random.nextFloat() < 0.01F ? -0.25F : 0);
		volume += (Math.min(target, age / 60.0F * 0.55F) - volume) * 0.2F;
	}
}
