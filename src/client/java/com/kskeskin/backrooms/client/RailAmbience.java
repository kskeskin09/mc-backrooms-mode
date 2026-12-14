package com.kskeskin.backrooms.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

import com.kskeskin.backrooms.ModSounds;

/** Level 5 (Kerem): a constant faint rail and train clatter in the background, the same everywhere (no direction). */
public final class RailAmbience extends AbstractTickableSoundInstance {
	private static final float VOLUME = 0.28F;
	private static RailAmbience current;
	private int age;

	private RailAmbience() {
		super(ModSounds.RAIL_AMBIENCE, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
		this.looping = true;
		this.delay = 0;
		this.volume = 0.01F;
		this.relative = true;
		this.attenuation = SoundInstance.Attenuation.NONE;
	}

	static void tick(Minecraft client, boolean inLevel5) {
		if (inLevel5) {
			if (current == null || current.isStopped() || !client.getSoundManager().isActive(current)) {
				current = new RailAmbience();
				client.getSoundManager().play(current);
			}
		} else if (current != null) {
			current.stop();
			current = null;
		}
	}

	@Override
	public void tick() {
		age++;
		float fadeIn = Math.min(1.0F, age / 80.0F);
		float target = VOLUME * fadeIn * (1.0F - TransitionOverlay.whiteness());
		volume += (Math.max(0.001F, target) - volume) * 0.2F;
	}
}
