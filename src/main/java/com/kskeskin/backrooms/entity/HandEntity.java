package com.kskeskin.backrooms.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

import com.kskeskin.backrooms.event.Backrooms;

/**
 * Level 7's hand (Kerem 2026-12-18): a huge blood-soaked arm, the hand about 2 blocks wide, that bursts out of the
 * pool next to somebody near the edge and keeps coming at them for a second; it stretches out of the blood towards
 * them (REACH / LIFT) and drags them back in. It only shows itself: what it does (the short chance to get away, the pull) is in
 * {@code event.Scares}. {@code phase}: 0 rising, 1 holding, 2 sinking.
 */
public class HandEntity extends BackroomsCreature {
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(HandEntity.class, EntityDataSerializers.INT);
	/** Where the hand is, from the arm's root (this entity, at the blood's surface): out (horizontal) and up, blocks. */
	private static final EntityDataAccessor<Float> REACH = SynchedEntityData.defineId(HandEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> LIFT = SynchedEntityData.defineId(HandEntity.class, EntityDataSerializers.FLOAT);
	public int life;

	public HandEntity(EntityType<? extends HandEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
		noPhysics = true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(PHASE, 0);
		builder.define(REACH, 0.0F);
		builder.define(LIFT, 0.0F);
	}

	public int phase() {
		return entityData.get(PHASE);
	}

	public void setPhase(int phase) {
		entityData.set(PHASE, phase);
	}

	public float reach() {
		return entityData.get(REACH);
	}

	public float lift() {
		return entityData.get(LIFT);
	}

	/** Points the arm: the hand {@code reach} blocks out towards {@code yaw}, {@code lift} blocks above the root. */
	public void aim(float yaw, double reach, double lift) {
		setYRot(yaw);
		setYBodyRot(yaw);
		setYHeadRot(yaw);
		entityData.set(REACH, (float) reach);
		entityData.set(LIFT, (float) lift);
	}

	@Override
	public void tick() {
		if (level() instanceof ServerLevel server) {
			life++;
			if (server.dimension() != Backrooms.LEVEL_7 || life > 400) {
				discard();
				return;
			}
			setDeltaMovement(0, 0, 0);
		}
		super.tick();
		// it points where it was aimed, never turns on its own
		setYBodyRot(getYRot());
		setYHeadRot(getYRot());
	}
}
