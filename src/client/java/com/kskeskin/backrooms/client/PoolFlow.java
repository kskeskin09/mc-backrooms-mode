package com.kskeskin.backrooms.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

import com.kskeskin.backrooms.ModSounds;

/** Non-positional loop. The server sends the same occupancy-based volume to each listener. */
public final class PoolFlow extends AbstractTickableSoundInstance {
	private static PoolFlow current;
	private float target;

	private PoolFlow() {
		super(ModSounds.POOL_FLOW, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
		this.looping = true;
		this.delay = 0;
		this.volume = 0.01F;
		this.relative = true;
		this.attenuation = SoundInstance.Attenuation.NONE;
	}

	static void tick(Minecraft client) {
		Float value = client.player == null || client.level == null ? null :
				client.player.getAttached(com.kskeskin.backrooms.ModAttachments.POOL_FLOW);
		if (value != null && value > 0) {
			if (current == null || current.isStopped() || !client.getSoundManager().isActive(current)) {
				current = new PoolFlow();
				client.getSoundManager().play(current);
			}
			current.target = value;
		} else if (current != null) {
			current.stop();
			current = null;
		}
	}

	@Override
	public void tick() {
		volume += (target - volume) * 0.25F;
	}
}
