package com.kskeskin.backrooms.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import com.kskeskin.backrooms.event.Backrooms;
import com.kskeskin.backrooms.world.Level4Layout;

/**
 * Level 4's train (Kerem's plan): after the broken "train is coming" announcement a real train rushes along one of
 * the tracks through the station and is gone at the other end. Whoever is down on that track when it passes dies.
 * Its position is the nose; the cars trail {@link #LENGTH} blocks behind it. It runs along z, {@code dir} = +1 / -1.
 */
public class TrainEntity extends BackroomsCreature {
	/** Blocks per tick (25 blocks a second). */
	public static final double SPEED = 1.25;
	/** Eight cars of 15 blocks (Kerem 2026-12-18: longer; was four). */
	public static final int CARS = 8, CAR = 15, LENGTH = CARS * CAR;
	public static final double RUN_LENGTH = 480.0;

	private static final EntityDataAccessor<Integer> DIR = SynchedEntityData.defineId(TrainEntity.class, EntityDataSerializers.INT);
	private int trackWest;
	private double run;

	public TrainEntity(EntityType<? extends TrainEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
		noPhysics = true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DIR, 1);
	}

	public int dir() {
		return entityData.get(DIR);
	}

	/** On track starting at x {@code trackWest} (Level4Layout.TRACKS), nose at z, heading dir (+1 south / -1 north). */
	public void start(int trackWest, double z, int dir) {
		this.trackWest = trackWest;
		entityData.set(DIR, dir);
		float yaw = dir > 0 ? 0.0F : 180.0F;
		snapTo(trackWest + 3.5, Level4Layout.TRACK_Y + 1.0, z, yaw, 0.0F);
		setYHeadRot(yaw);
		setYBodyRot(yaw);
	}

	@Override
	public void tick() {
		if (level() instanceof ServerLevel server) {
			if (server.dimension() != Backrooms.LEVEL_4 || run > RUN_LENGTH) {
				discard();
				return;
			}
			int dir = dir();
			setDeltaMovement(0, 0, dir * SPEED);
			setPos(getX(), getY(), getZ() + dir * SPEED);
			run += SPEED;
			float yaw = dir > 0 ? 0.0F : 180.0F;
			setYRot(yaw);
			setYHeadRot(yaw);
			setYBodyRot(yaw);
			double nose = getZ() + dir * 0.5, tail = getZ() - dir * LENGTH;
			double zMin = Math.min(nose, tail), zMax = Math.max(nose, tail);
			for (ServerPlayer p : server.players()) {
				if (!huntable(p, server)) continue;
				if (p.getX() > trackWest - 0.3 && p.getX() < trackWest + 7.3 && p.getY() < Level4Layout.TRACK_Y + 3.5
						&& p.getZ() > zMin && p.getZ() < zMax) {
					kill(server, p, TRAIN, this);
				}
			}
		}
		super.tick();
	}

	/** The whole train, for the renderer's culling. */
	public AABB fullBox() {
		int dir = dir();
		double tail = getZ() - dir * LENGTH;
		return new AABB(getX() - 2.0, getY() - 0.5, Math.min(getZ(), tail) - 1.0, getX() + 2.0, getY() + 4.0, Math.max(getZ(), tail) + 1.0);
	}
}
