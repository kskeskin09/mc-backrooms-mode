package com.kskeskin.backrooms.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

import com.kskeskin.backrooms.event.Backrooms;

/**
 * Level 8's hand (Kerem's plan): a long, blood-soaked arm that bursts out of the pool next to somebody standing near
 * the edge and grabs them. It only shows itself: what it does (the short chance to get away, the pull) is in
 * {@code event.Scares}. {@code phase}: 0 rising, 1 holding, 2 sinking.
 */
public class HandEntity extends BackroomsCreature {
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(HandEntity.class, EntityDataSerializers.INT);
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
	}

	public int phase() {
		return entityData.get(PHASE);
	}

	public void setPhase(int phase) {
		entityData.set(PHASE, phase);
	}

	@Override
	public void tick() {
		if (level() instanceof ServerLevel server) {
			life++;
			if (server.dimension() != Backrooms.LEVEL_8 || life > 400) {
				discard();
				return;
			}
			setDeltaMovement(0, 0, 0);
		}
		super.tick();
	}
}
