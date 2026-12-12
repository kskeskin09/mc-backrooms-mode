package com.kskeskin.backrooms.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

import com.kskeskin.backrooms.ModSounds;
import com.kskeskin.backrooms.event.Backrooms;
import com.kskeskin.backrooms.net.SirenPayload;

/**
 * The Level 2 air-raid siren. It sounds from the exit flat of the nearest copy of the city, so it is heard from
 * everywhere: very faint far away, louder (and from the right direction) as you get closer.
 */
public class SirenSoundInstance extends AbstractTickableSoundInstance {
	/** Beyond this distance the siren is only a whisper. */
	private static final double RANGE = 450.0;
	private static SirenPayload state;
	private static SirenSoundInstance current;
	private int age;

	private SirenSoundInstance() {
		super(ModSounds.SIREN, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
		this.looping = true;
		this.delay = 0;
		// never 0 at the start: the sound engine skips sounds that start silent
		this.volume = 0.02F;
		this.relative = false;
		this.attenuation = SoundInstance.Attenuation.NONE;
	}

	public boolean canStartSilent() {
		return true;
	}

	static void receive(SirenPayload payload) {
		state = payload;
	}

	static void tickSiren(Minecraft client, boolean inLevel2) {
		boolean on = inLevel2 && state != null && state.on();
		if (on) {
			if (current == null || current.isStopped() || !client.getSoundManager().isActive(current)) {
				current = new SirenSoundInstance();
				current.place(client.player);
				client.getSoundManager().play(current);
			}
		} else {
			if (current != null) {
				current.stop();
				current = null;
			}
			if (!inLevel2) state = null;
		}
	}

	/** Moves the sound to the exit flat of the copy of the city nearest to the player. */
	private double place(LocalPlayer player) {
		SirenPayload s = state;
		if (player == null || s == null) return RANGE;
		double kx = Math.round((player.getX() - s.x()) / s.width());
		double kz = Math.round((player.getZ() - s.z()) / s.length());
		x = s.x() + kx * s.width();
		y = s.y();
		z = s.z() + kz * s.length();
		double dx = x - player.getX(), dy = y - player.getY(), dz = z - player.getZ();
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	@Override
	public void tick() {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.level == null || client.level.dimension() != Backrooms.LEVEL_2) {
			stop();
			return;
		}
		age++;
		double d = place(client.player);
		double near = Math.max(0.0, 1.0 - d / RANGE);
		float target = (float) (0.02 + 0.98 * Math.pow(near, 2.5));
		float fadeIn = Math.min(1.0F, age / 80.0F);
		volume += (target * fadeIn - volume) * 0.1F;
	}
}
