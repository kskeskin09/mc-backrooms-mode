package com.kskeskin.backrooms.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import com.kskeskin.backrooms.event.Backrooms;

/**
 * Level 5's runner (Kerem's plan): something that comes running out of the fog straight down the middle of the track,
 * much faster than anyone can run; the lamps die behind it (client side). Whoever is on the middle of the track when
 * it passes dies; up on a ledge, in a door recess or pressed to the outermost rail / the gravel by the wall it
 * runs past. It never turns: after {@link #RUN_LENGTH} blocks it is gone.
 */
public class RunnerEntity extends BackroomsCreature {
	/** Blocks per tick (12 blocks a second). */
	public static final double SPEED = 0.6;
	public static final double RUN_LENGTH = 130.0;
	/** Sideways from the centre line, closer than this is hit (the outermost rail is at 3). */
	public static final double REACH_SIDE = 2.2;
	private double dirX, dirZ, run;

	public RunnerEntity(EntityType<? extends RunnerEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
		noPhysics = true;
	}

	public void start(double x, double y, double z, int dirX, int dirZ) {
		this.dirX = dirX;
		this.dirZ = dirZ;
		float yaw = (float) (Mth.atan2(dirZ, dirX) * (180.0 / Math.PI)) - 90.0F;
		snapTo(x, y, z, yaw, 0.0F);
		setYHeadRot(yaw);
		setYBodyRot(yaw);
	}

	@Override
	public void tick() {
		if (level() instanceof ServerLevel server) {
			if (server.dimension() != Backrooms.LEVEL_5 || (dirX == 0 && dirZ == 0) || run > RUN_LENGTH) {
				discard();
				return;
			}
			double nx = getX() + dirX * SPEED, nz = getZ() + dirZ * SPEED;
			setDeltaMovement(dirX * SPEED, 0, dirZ * SPEED);
			setPos(nx, getY(), nz);
			run += SPEED;
			float yaw = (float) (Mth.atan2(dirZ, dirX) * (180.0 / Math.PI)) - 90.0F;
			setYRot(yaw);
			setYHeadRot(yaw);
			setYBodyRot(yaw);
			for (ServerPlayer p : server.players()) {
				if (!huntable(p, server)) continue;
				Vec3 d = p.position().subtract(position());
				double along = d.x * dirX + d.z * dirZ;
				double side = Math.abs(d.x * dirZ - d.z * dirX);
				// passed through them this tick (or about to): along within one step, close to the centre line, down on the track
				if (along > -SPEED - 0.4 && along < 0.8 && side < REACH_SIDE && p.getY() < getY() + 1.2) kill(server, p, RUNNER, this);
			}
		}
		super.tick();
	}
}
