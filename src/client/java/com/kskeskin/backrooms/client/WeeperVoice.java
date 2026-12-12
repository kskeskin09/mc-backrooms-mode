package com.kskeskin.backrooms.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

import com.kskeskin.backrooms.ModSounds;
import com.kskeskin.backrooms.entity.WeeperEntity;

/**
 * The Weeping's weeping / scream, bound to the creature. It stops dead the moment the creature stops voicing it
 * (frozen by the light, someone came close, the catch is over).
 */
public class WeeperVoice extends AbstractTickableSoundInstance {
	private final WeeperEntity entity;
	private final int kind;

	private WeeperVoice(WeeperEntity entity, int kind) {
		super(kind == WeeperEntity.VOICE_SCREAM ? ModSounds.WEEPER_SCREAM : ModSounds.WEEPER_CRY, SoundSource.HOSTILE, SoundInstance.createUnseededRandom());
		this.entity = entity;
		this.kind = kind;
		this.looping = false;
		this.delay = 0;
		this.volume = Level3Client.inExitRoom() ? 0.001F : 1.0F;
		this.pitch = 0.94F + entity.getRandom().nextFloat() * 0.12F;
		this.x = entity.getX();
		this.y = entity.getEyeY();
		this.z = entity.getZ();
	}

	static void changed(WeeperEntity entity) {
		int v = entity.voice();
		if (v == WeeperEntity.VOICE_NONE) return; // a playing voice notices it by itself and stops
		Minecraft.getInstance().getSoundManager().play(new WeeperVoice(entity, v));
	}

	@Override
	public void tick() {
		if (entity.isRemoved() || entity.voice() != kind) {
			stop();
			return;
		}
		x = entity.getX();
		y = entity.getEyeY();
		z = entity.getZ();
		// inside an exit corridor nothing from the tunnels is heard (the voice goes on, just silenced)
		volume = Level3Client.inExitRoom() ? 0.001F : 1.0F;
	}

	public boolean canStartSilent() {
		return true;
	}
}
