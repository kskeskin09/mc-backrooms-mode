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

	private int stutter;

	@Override
	public void tick() {
		age++;
		// now and then the ballast chokes for a moment (random, so it never repeats with the loop)
		if (stutter <= 0 && random.nextInt(500) == 0) stutter = 4 + random.nextInt(8);
		float target = 0.55F + 0.04F * (float) Math.sin(age * 0.031) + 0.02F * (float) Math.sin(age * 0.173);
		if (stutter > 0) {
			stutter--;
			target *= random.nextBoolean() ? 0.25F : 0.8F;
			pitch = 0.97F + random.nextFloat() * 0.04F;
		} else {
			pitch = 1.0F;
		}
		float fadeIn = Math.min(1.0F, age / 60.0F);
		volume += (target * fadeIn - volume) * (stutter > 0 ? 0.8F : 0.2F);
	}
}
