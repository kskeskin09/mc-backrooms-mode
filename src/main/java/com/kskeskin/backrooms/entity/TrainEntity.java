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
 * The 270-block train is {@link #SEGMENTS} entities of {@link #SEG_CARS} cars each running together (one entity
 * would drop out of the clients' tracking range while its far end is still passing you): same train id, index 0 is
 * the front. Each one's position is its own middle. It runs along z, {@code dir} = +1 / -1.
 */
public class TrainEntity extends BackroomsCreature {
	/** Blocks per tick: 90 blocks a second (Kerem 2026-12-18: 3-4 times faster than the old 25). */
	public static final double SPEED = 4.5;
	/** 18 cars of 15 blocks, 270 blocks (Kerem 2026-12-18: 4-5 times the old four-car train), in 6 entities of 3. */
	public static final int SEG_CARS = 3, SEGMENTS = 6, CAR = 15, CARS = SEG_CARS * SEGMENTS, LENGTH = CARS * CAR,
			SEG_LEN = SEG_CARS * CAR;
	public static final double RUN_LENGTH = 700.0;

	private static final EntityDataAccessor<Integer> DIR = SynchedEntityData.defineId(TrainEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> TRAIN_ID = SynchedEntityData.defineId(TrainEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> INDEX = SynchedEntityData.defineId(TrainEntity.class, EntityDataSerializers.INT);
	private int trackWest;
	/** Where and when this segment started: its place follows the clock (a segment in a chunk that was not
	 * ticking catches up at once, so the train never comes apart). 0 = loaded from disk: gone. */
	private double startZ;
	private long startTime;

	public TrainEntity(EntityType<? extends TrainEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
		noPhysics = true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DIR, 1);
		builder.define(TRAIN_ID, 0);
		builder.define(INDEX, 0);
	}

	public int dir() {
		return entityData.get(DIR);
	}

	public int trainId() {
		return entityData.get(TRAIN_ID);
	}

	public int index() {
		return entityData.get(INDEX);
	}

	/** This segment's front and back. */
	public double frontZ() {
		return getZ() + dir() * SEG_LEN / 2.0;
	}

	public double backZ() {
		return getZ() - dir() * SEG_LEN / 2.0;
	}

	/** The whole train's nose and tail, worked out from this segment. */
	public double noseZ() {
		return frontZ() + dir() * index() * (double) SEG_LEN;
	}

	public double tailZ() {
		return noseZ() - dir() * (double) LENGTH;
	}

	/**
	 * Segment {@code index} of train {@code id} on track starting at x {@code trackWest} (Level4Layout.TRACKS), the
	 * whole train's nose at z, heading dir (+1 south / -1 north).
	 */
	public void start(int trackWest, double z, int dir, int id, int index) {
		this.trackWest = trackWest;
		entityData.set(DIR, dir);
		entityData.set(TRAIN_ID, id);
		entityData.set(INDEX, index);
		z -= dir * (index * (double) SEG_LEN + SEG_LEN / 2.0);
		float yaw = dir > 0 ? 0.0F : 180.0F;
		snapTo(trackWest + 3.5, Level4Layout.TRACK_Y + 1.0, z, yaw, 0.0F);
		startZ = z;
		startTime = level().getGameTime();
		setYHeadRot(yaw);
		setYBodyRot(yaw);
	}

	@Override
	public void tick() {
		if (level() instanceof ServerLevel server) {
			double run = (server.getGameTime() - startTime) * SPEED;
			if (server.dimension() != Backrooms.LEVEL_4 || startTime == 0 || run > RUN_LENGTH) {
				discard();
				return;
			}
			int dir = dir();
			setDeltaMovement(0, 0, dir * SPEED);
			setPos(getX(), getY(), startZ + dir * run);
			float yaw = dir > 0 ? 0.0F : 180.0F;
			setYRot(yaw);
			setYHeadRot(yaw);
			setYBodyRot(yaw);
			double nose = frontZ() + dir * 0.5, tail = backZ();
			double zMin = Math.min(nose, tail), zMax = Math.max(nose, tail);
			for (ServerPlayer p : server.players()) {
				if (!huntable(p, server)) continue;
				// Kerem 2026-12-18: the outermost strips of the track, outside the anvil rails (columns 0 and 6), are safe
				if (p.getX() > trackWest + 1.0 && p.getX() < trackWest + 6.0 && p.getY() < Level4Layout.TRACK_Y + 3.5
						&& p.getZ() > zMin && p.getZ() < zMax) {
					kill(server, p, TRAIN, this);
				}
			}
		}
		super.tick();
	}

	/** The whole train, for the renderer's culling. */
	public AABB fullBox() {
		double nose = frontZ(), tail = backZ();
		return new AABB(getX() - 2.0, getY() - 0.5, Math.min(nose, tail) - 1.0, getX() + 2.0, getY() + 4.0, Math.max(nose, tail) + 1.0);
	}
}
