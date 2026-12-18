package com.kskeskin.backrooms.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.kskeskin.backrooms.ModSounds;
import com.kskeskin.backrooms.event.Backrooms;
import com.kskeskin.backrooms.event.Stairwell;
import com.kskeskin.backrooms.world.LayoutHolder;
import com.kskeskin.backrooms.world.Level1Layout;

/**
 * Level 1's Watchman (Kerem's plan): a man-sized figure in black clothes and a fedora, carrying an old lantern. It
 * walks the garage roads; the motion sensor lights come on for it too, so a far light switching on by itself is the
 * warning. If it sees you (in front of it, nothing solid in between; a crouching player only from close by) it runs
 * at you, and if it reaches you, you die. Hide behind a column (break the line of sight) and it loses you after a while.
 */
public class WatchmanEntity extends BackroomsCreature {
	/** How far it sees a standing / a crouching player, and the half angle of its view (degrees). */
	public static final double SIGHT = 30.0, SIGHT_CROUCHING = 12.0, VIEW_HALF_ANGLE = 70.0;
	/** Right next to it, it notices you whatever you do. */
	public static final double FEEL = 4.5;
	public static final double CATCH_RANGE = 1.3;
	/** Ticks out of sight before it gives up the chase. */
	public static final int LOSE_TICKS = 120;
	private static final double WALK = 0.75, RUN = 2.05;

	private static final EntityDataAccessor<Boolean> RUNNING = SynchedEntityData.defineId(WatchmanEntity.class, EntityDataSerializers.BOOLEAN);

	private ServerPlayer target;
	private Vec3 lastSeen;
	private int lostTicks;
	private int creakTimer;
	private int repath;
	private int growlTimer;
	/** Caught: the victim sees its face for half a second, then dies. */
	private ServerPlayer victim;
	private int victimTicks;
	/** Players' positions at the last listen, to tell walking from running. */
	private final java.util.Map<java.util.UUID, Vec3> lastPos = new java.util.HashMap<>();
	/**
	 * Kerem (2026-12-18): it hears. Running 18 blocks, walking 10, sneaking 4; talking 5 (whisper) .. 20 (loud), by
	 * the voice's loudness ({@link com.kskeskin.backrooms.event.Voice#hearRange}). Heard within {@link #HEAR_CHASE} it
	 * runs at you; farther it walks to where the noise came from.
	 */
	public static final double HEAR_RUN = 18.0, HEAR_WALK = 10.0, HEAR_SNEAK = 4.0, HEAR_CHASE = 12.0;
	/** Where it last heard something (it walks there), and how long it keeps at it. */
	private Vec3 noise;
	private int noiseTicks;
	/** Ticks it has been around (the level code sends it away after a while). */
	public int age;

	public WatchmanEntity(EntityType<? extends WatchmanEntity> type, Level level) {
		super(type, level);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(RUNNING, false);
	}

	public boolean isRunning() {
		return entityData.get(RUNNING);
	}

	public ServerPlayer target() {
		return target;
	}

	public boolean isChasing() {
		return target != null;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel server)) return;
		if (server.dimension() != Backrooms.LEVEL_1) {
			discard();
			return;
		}
		age++;
		serverTick(server);
	}

	private void serverTick(ServerLevel level) {
		if (victim != null) {
			getNavigation().stop();
			if (++victimTicks >= 10) {
				if (huntable(victim, level)) kill(level, victim, WATCHMAN, this);
				victim = null;
			}
			return;
		}
		ServerPlayer seen = null;
		double best = Double.MAX_VALUE;
		for (ServerPlayer p : level.players()) {
			if (!huntable(p, level) || Stairwell.isInside(p)) continue;
			double d = p.distanceTo(this);
			if (d < best && sees(level, p, d)) {
				best = d;
				seen = p;
			}
		}
		// it hears: close by it turns on you; farther it comes to look where the noise was
		if (seen == null && target == null && level.getGameTime() % 5 == 0) {
			ServerPlayer heard = null;
			double hd = Double.MAX_VALUE;
			for (ServerPlayer p : level.players()) {
				Vec3 was = lastPos.put(p.getUUID(), p.position());
				if (!huntable(p, level) || Stairwell.isInside(p)) continue;
				double d = p.distanceTo(this);
				double speed = was == null ? 0.0 : p.position().subtract(was).horizontalDistance() / 5.0;
				boolean loud = d < com.kskeskin.backrooms.event.Voice.hearRange(p, 10)
						|| !p.isCrouching() && speed > 0.2 && d < HEAR_RUN
						|| !p.isCrouching() && speed > 0.05 && d < HEAR_WALK
						|| p.isCrouching() && speed > 0.02 && d < HEAR_SNEAK;
				if (loud && d < hd) {
					hd = d;
					heard = p;
				}
			}
			if (heard != null) {
				if (hd < HEAR_CHASE) {
					seen = heard;
				} else {
					// walk to the spot the noise came from (not to the player: it only knows where it heard it)
					noise = heard.position();
					noiseTicks = 0;
					repath = 0;
					getLookControl().setLookAt(heard, 30.0F, 30.0F);
				}
			}
		}
		if (seen != null) {
			if (target == null) {
				// it has seen you: the sting, for everybody around
				level.playSound(null, getX(), getY(), getZ(), ModSounds.WATCHMAN_SPOT, SoundSource.HOSTILE, 2.0F, 0.9F + random.nextFloat() * 0.2F);
			}
			target = seen;
			noise = null;
			lastSeen = seen.position();
			lostTicks = 0;
		} else if (target != null) {
			if (++lostTicks > LOSE_TICKS || !huntable(target, level) || Stairwell.isInside(target)) {
				target = null;
				lastSeen = null;
				getNavigation().stop();
			}
		}
		entityData.set(RUNNING, target != null);
		if (target != null && ++growlTimer >= 60) {
			growlTimer = 0;
			level.playSound(null, getX(), getY() + 1.5, getZ(), ModSounds.WATCHMAN_SPOT, SoundSource.HOSTILE, 1.2F, 0.8F + random.nextFloat() * 0.2F);
		}

		if (target != null) {
			if (--repath <= 0) {
				repath = 5;
				Vec3 to = lostTicks == 0 ? target.position() : lastSeen;
				getNavigation().moveTo(to.x, to.y, to.z, RUN);
			}
			if (lostTicks == 0 && distanceTo(target) <= CATCH_RANGE && Math.abs(target.getY() - getY()) < 1.5) {
				victim = target;
				victimTicks = 0;
				target = null;
				level.playSound(null, getX(), getY(), getZ(), ModSounds.WATCHMAN_SPOT, SoundSource.HOSTILE, 3.0F, 0.6F);
				// Kerem: a jumpscare of its own, then death
				com.kskeskin.backrooms.event.Scares.sendTo(victim, com.kskeskin.backrooms.scare.Scare.WATCHMAN_JUMPSCARE);
				getNavigation().stop();
			}
		} else if (noise != null) {
			// going to the noise; it gives up after 30 s, or looks around a little once there
			if (++noiseTicks > 600 || position().distanceTo(noise) < 2.0) {
				noise = null;
				repath = 0;
				getNavigation().stop();
			} else if (--repath <= 0) {
				repath = 20;
				if (!getNavigation().moveTo(noise.x, noise.y, noise.z, WALK * 1.5)) {
					// no path right to it: get as near as it can
					Vec3 step = position().add(noise.subtract(position()).normalize().scale(8.0));
					if (!getNavigation().moveTo(step.x, noise.y, step.z, WALK * 1.5)) noise = null;
				}
			}
		} else if (getNavigation().isDone() || --repath <= -200) {
			repath = 0;
			wander(level);
		}

		if (getDeltaMovement().horizontalDistanceSqr() > 0.0004 && ++creakTimer >= (isRunning() ? 8 : 18)) {
			creakTimer = 0;
			level.playSound(null, getX(), getY() + 1.0, getZ(), ModSounds.LANTERN_CREAK, SoundSource.HOSTILE, 0.8F, 0.9F + random.nextFloat() * 0.2F);
		}
	}

	/** A random spot on a road or a parking spot 10..40 blocks away. */
	private void wander(ServerLevel level) {
		Level1Layout layout = LayoutHolder.level1();
		for (int tries = 0; tries < 20; tries++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = 10 + random.nextDouble() * 30;
			int x = Mth.floor(getX() + Math.cos(a) * r), z = Mth.floor(getZ() + Math.sin(a) * r);
			Level1Layout.Column c = layout.column(x, z);
			if (c != Level1Layout.Column.FLOOR && c != Level1Layout.Column.LINE) continue;
			if (getNavigation().moveTo(x + 0.5, Level1Layout.FLOOR_Y + 1, z + 0.5, WALK)) return;
		}
	}

	/** In front of it (or right next to it), close enough, and nothing solid in between. */
	public boolean sees(ServerLevel level, ServerPlayer p, double distance) {
		if (distance > (p.isCrouching() ? SIGHT_CROUCHING : SIGHT)) return false;
		if (distance > FEEL) {
			Vec3 look = Vec3.directionFromRotation(0.0F, getYRot());
			Vec3 to = p.position().subtract(position()).multiply(1, 0, 1).normalize();
			double cos = look.x * to.x + look.z * to.z;
			if (cos < Math.cos(Math.toRadians(VIEW_HALF_ANGLE))) return false;
		}
		Vec3 eye = getEyePosition();
		return clear(level, eye, p.getEyePosition()) || clear(level, eye, p.position().add(0, 0.4, 0));
	}

	private boolean clear(ServerLevel level, Vec3 from, Vec3 to) {
		return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
	}

	/** For the lights: its lantern makes the motion sensors see it like a player. */
	public Vec3 lanternPosition() {
		return getEyePosition();
	}
}
