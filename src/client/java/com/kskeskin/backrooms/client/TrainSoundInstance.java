package com.kskeskin.backrooms.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import com.kskeskin.backrooms.ModSounds;
import com.kskeskin.backrooms.entity.TrainEntity;

/**
 * Level 4's train (Kerem 2026-12-18): one long roar that follows the train. It sits on the point of the train nearest
 * to you (so a long train passing is loud the whole way along), louder the closer that point is and faint far away,
 * a little higher while the nose comes at you and lower once it has passed (Doppler).
 */
public class TrainSoundInstance extends AbstractTickableSoundInstance {
	private final int id;
	private TrainEntity train;
	private int gone;

	public TrainSoundInstance(TrainEntity train) {
		super(ModSounds.TRAIN_PASS, SoundSource.HOSTILE, SoundInstance.createUnseededRandom());
		this.train = train;
		this.id = train.trainId();
		this.looping = true;
		this.delay = 0;
		this.volume = 0.0F;
		this.attenuation = SoundInstance.Attenuation.NONE;
		place();
	}

	private double place() {
		Minecraft client = Minecraft.getInstance();
		Vec3 me = client.player != null ? client.player.getEyePosition() : train.position();
		int dir = train.dir();
		double nose = train.noseZ(), tail = train.tailZ();
		double z = Math.max(Math.min(nose, tail), Math.min(Math.max(nose, tail), me.z));
		x = train.getX();
		y = train.getY() + 1.5;
		this.z = z;
		double dx = x - me.x, dy = y - me.y, dz = z - me.z;
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	@Override
	public void tick() {
		if (train.isRemoved()) {
			// that car left our range: follow another of the same train, if any
			Minecraft client = Minecraft.getInstance();
			TrainEntity other = null;
			if (client.level != null && client.player != null) {
				for (TrainEntity t : client.level.getEntitiesOfClass(TrainEntity.class, client.player.getBoundingBox().inflate(400),
						t -> t.trainId() == id && !t.isRemoved())) {
					other = t;
					break;
				}
			}
			if (other == null) {
				// it ran out of the station: the roar fades out over a second
				volume *= 0.85F;
				if (++gone > 20) stop();
				return;
			}
			train = other;
		}
		gone = 0;
		double d = place();
		float target = (float) Math.min(1.0, 1.15 / (1.0 + Math.pow(d / 16.0, 1.7)));
		volume += (target - volume) * 0.35F;
		// Doppler: coming (nose still ahead of you) -> higher, gone past -> lower
		Vec3 me = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.getEyePosition() : train.position();
		double ahead = (train.noseZ() - me.z) * train.dir();
		float coming = (float) Math.max(-1.0, Math.min(1.0, -ahead / 20.0));
		pitch = 1.0F - 0.06F * coming;
	}

	/** The horn, at the nose. */
	public static class Horn extends AbstractTickableSoundInstance {
		private final TrainEntity train;

		public Horn(TrainEntity train) {
			super(ModSounds.TRAIN_HORN, SoundSource.HOSTILE, SoundInstance.createUnseededRandom());
			this.train = train;
			this.volume = 8.0F;
			this.attenuation = SoundInstance.Attenuation.LINEAR;
			tick();
		}

		@Override
		public void tick() {
			if (train.isRemoved()) {
				stop();
				return;
			}
			x = train.getX();
			y = train.getY() + 3.0;
			z = train.noseZ();
		}
	}
}
