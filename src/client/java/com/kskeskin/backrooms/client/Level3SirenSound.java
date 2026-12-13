package com.kskeskin.backrooms.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

import com.kskeskin.backrooms.ModSounds;
import com.kskeskin.backrooms.event.Backrooms;

/**
 * The Level 3 air-raid siren: starts half a second after the lights go out and goes on until the power is back. It comes from
 * nowhere in particular, equally loud everywhere in the shelter.
 */
public class Level3SirenSound extends AbstractTickableSoundInstance {
	private static final float LOUDNESS = 0.8F;
	private static Level3SirenSound current;
	private boolean fading;

	private Level3SirenSound() {
		super(ModSounds.SIREN, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
		this.looping = true;
		this.delay = 0;
		this.volume = 0.3F;
		this.relative = true;
		this.x = 0.0;
		this.y = 0.0;
		this.z = 0.0;
		this.attenuation = SoundInstance.Attenuation.NONE;
	}

	public boolean canStartSilent() {
		return true;
	}

	static void tickSiren(Minecraft client, boolean on) {
		if (on) {
			if (current == null || current.isStopped() || current.fading || !client.getSoundManager().isActive(current)) {
				if (current != null) current.stop();
				current = new Level3SirenSound();
				client.getSoundManager().play(current);
			}
		} else if (current != null) {
			current.fading = true;
			if (current.isStopped()) current = null;
		}
	}

	@Override
	public void tick() {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || client.level.dimension() != Backrooms.LEVEL_3) {
			stop();
			return;
		}
		if (fading) {
			// the siren winds down over about a second and a half once the power is back
			volume -= LOUDNESS / 30.0F;
			if (volume <= 0.01F) stop();
		} else {
			volume = Math.min(LOUDNESS, volume + 0.05F);
		}
	}
}
