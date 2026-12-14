package com.kskeskin.backrooms.entity;

import java.util.List;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.kskeskin.backrooms.ModSounds;
import com.kskeskin.backrooms.event.Backrooms;
import com.kskeskin.backrooms.event.Level3;
import com.kskeskin.backrooms.flashlight.Flashlight;
import com.kskeskin.backrooms.world.LayoutHolder;
import com.kskeskin.backrooms.world.Level3Layout;

/**
 * The Weeping, Level 3's entity: a tall grey figure in a white mask with tear stains. It can only move in the dark.
 * <ul>
 *   <li>Lit (the tunnel lights are on, or a flashlight beam is on it) it is frozen solid, mid-step: it does not
 *       vanish, so you can walk up to it and look at it. A weak flashlight that wavers lets it move in the dim moments,
 *       and so do the off moments of the lights flickering before a power cut.</li>
 *   <li>In the dark it moves at {@link #SPEED} blocks a second. It hears walking players within {@link #HEARING} blocks, running ones within
 *       {@link #HEARING_SPRINT}, sneaking ones within {@link #HEARING_SNEAK}, and players standing still not at all
 *       (only right next to it, {@link #CATCH_RANGE}), and
 *       goes for the nearest one; otherwise it wanders the tunnels: it walks a tunnel to its end and takes another
 *       one there (never straight back).</li>
 *   <li>While it can move it now and then weeps (4-5 s, heard {@link #CRY_RANGE} blocks away; never while anyone is
 *       within {@link #QUIET_RANGE} blocks), and its steps crackle like dry twigs (heard 24 blocks away, louder closer).</li>
 *   <li>Within {@link #CATCH_RANGE} blocks it catches the player: it screams (much louder), the player can't move
 *       and is turned towards it, black dust pours over their eyes; then they wake up at the level's spawn point with
 *       almost nothing left (see Level3.finishCatch). If the lights come on (or another player's flashlight hits it)
 *       before that, the player is free, it freezes and the scream stops dead.</li>
 * </ul>
 * It never takes damage, can't be pushed, and is not saved with the world (Level3 keeps track of where it is).
 */
public class WeeperEntity extends PathfinderMob {
	public static final double SPEED = 6.0 / 20.0;   // a bit faster than sprinting (5.6): only sprint-jumping gets away
	/** Hearing range (blocks): walking, running, sneaking. Someone standing still is only noticed within CATCH_RANGE. */
	public static final double HEARING = 16.0;
	public static final double HEARING_SPRINT = 28.0;
	public static final double HEARING_SNEAK = 8.0;
	public static final double CRY_RANGE = 80.0;
	/** It does not weep (and stops weeping) while anyone is this close. */
	public static final double QUIET_RANGE = 15.0;
	/** Catches a player this close (blocks). */
	public static final double CATCH_RANGE = 2.0;
	/** Ticks of the catch (scream + black dust filling the screen) before the player dies (Kerem: 1-1.5 s). */
	public static final int CATCH_TICKS = 26;
	private static final int CRY_TICKS = 90;

	/** What it is voicing (synced; the client plays it bound to the entity and cuts it the moment this changes). */
	public static final int VOICE_NONE = 0, VOICE_CRY = 1, VOICE_SCREAM = 2;
	private static final EntityDataAccessor<Integer> VOICE = SynchedEntityData.defineId(WeeperEntity.class, EntityDataSerializers.INT);
	/** Client hook: called when the voice changes (set by the client initialiser). */
	public static java.util.function.Consumer<WeeperEntity> voiceChanged = w -> {
	};
	/** Half the beam cone (degrees) that counts as "the flashlight is on it". */
	private static final double BEAM_HALF_ANGLE = 14.0;

	private static final EntityDataAccessor<Boolean> FROZEN = SynchedEntityData.defineId(WeeperEntity.class, EntityDataSerializers.BOOLEAN);

	/** Wandering: from node -> to node (grid indices). */
	private long[] fromNode, goalNode;
	private int cryCooldown = 100;
	private int cryLeft;
	/** The player it is catching right now, and for how long. */
	private ServerPlayer victim;
	private int catchTicks;
	private int stepTimer;
	private boolean chasing;

	public WeeperEntity(EntityType<? extends WeeperEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 100.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.FOLLOW_RANGE, 32.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(FROZEN, true);
		builder.define(VOICE, VOICE_NONE);
	}

	public boolean isFrozen() {
		return entityData.get(FROZEN);
	}

	public int voice() {
		return entityData.get(VOICE);
	}

	private void setVoice(int v) {
		if (voice() != v) entityData.set(VOICE, v);
	}

	@Override
	public void onSyncedDataUpdated(net.minecraft.network.syncher.EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (VOICE.equals(accessor) && level().isClientSide()) voiceChanged.accept(this);
	}

	private void setFrozen(boolean frozen) {
		if (isFrozen() != frozen) entityData.set(FROZEN, frozen);
	}

	// ---------------------------------------------------------------- not a normal mob

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity entity) {
	}

	@Override
	public void push(double x, double y, double z) {
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean isAffectedByPotions() {
		return false;
	}

	/** Frozen: the limbs stay exactly where they were (mid-step), like a statue. */
	@Override
	public void calculateEntityAnimation(boolean flying) {
		if (isFrozen()) return;
		super.calculateEntityAnimation(flying);
	}

	// ---------------------------------------------------------------- behaviour

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel server && server.dimension() == Backrooms.LEVEL_3) serverTick(server);
	}

	private void serverTick(ServerLevel level) {
		setDeltaMovement(Vec3.ZERO);
		if (victim != null) {
			catching(level);
			return;
		}
		boolean lit = Level3.lightsOn() || litByFlashlight(level, null);
		setFrozen(lit);
		if (lit) {
			// frozen: whatever it was voicing stops dead
			setVoice(VOICE_NONE);
			cryLeft = 0;
			return;
		}

		Level3Layout layout = LayoutHolder.level3();
		ServerPlayer target = nearestHeard(level, layout);
		boolean someoneClose = anyPlayerWithin(level, QUIET_RANGE);
		if (voice() == VOICE_CRY && (--cryLeft <= 0 || someoneClose)) setVoice(VOICE_NONE);
		if (--cryCooldown <= 0) {
			cryCooldown = 200 + random.nextInt(260);
			if (!someoneClose && anyPlayerWithin(level, CRY_RANGE)) {
				setVoice(VOICE_CRY);
				cryLeft = CRY_TICKS;
			}
		}

		Vec3 dest;
		if (target != null) {
			chasing = true;
			if (sees(level, target)) {
				dest = target.position();
			} else {
				long[] e = layout.edgeAt(getBlockX(), getBlockZ());
				if (e == null) {
					int[] n = layout.nearestNode(getBlockX(), getBlockZ());
					dest = new Vec3(n[0] + 0.5, getY(), n[1] + 0.5);
				} else {
					int[] a = layout.node(e[0], e[1]), b = layout.node(e[2], e[3]);
					double da = target.distanceToSqr(a[0] + 0.5, target.getY(), a[1] + 0.5);
					double db = target.distanceToSqr(b[0] + 0.5, target.getY(), b[1] + 0.5);
					int[] n = da <= db ? a : b;
					dest = new Vec3(n[0] + 0.5, getY(), n[1] + 0.5);
				}
			}
		} else {
			if (chasing || goalNode == null) {
				chasing = false;
				startWandering(layout);
			}
			if (goalNode == null) return;
			int[] g = layout.node(goalNode[0], goalNode[1]);
			if (Math.abs(getX() - (g[0] + 0.5)) < 0.3 && Math.abs(getZ() - (g[1] + 0.5)) < 0.3) {
				// at the end of the tunnel: take another one (not the one it came from, if there is a choice)
				List<long[]> next = layout.neighbours(goalNode[0], goalNode[1]);
				if (next.size() > 1 && fromNode != null) next.removeIf(n -> n[0] == fromNode[0] && n[1] == fromNode[1]);
				if (next.isEmpty()) return;
				fromNode = goalNode;
				goalNode = next.get(random.nextInt(next.size()));
				g = layout.node(goalNode[0], goalNode[1]);
			}
			dest = new Vec3(g[0] + 0.5, getY(), g[1] + 0.5);
		}
		walkTowards(level, dest);
		if (target != null && Math.abs(target.getY() - getY()) < 1.5 && target.distanceTo(this) <= CATCH_RANGE && sees(level, target)) {
			// got one: it stops, screams, and the black dust pours out of it over the player's eyes
			victim = target;
			catchTicks = 0;
			cryLeft = 0;
			setVoice(VOICE_SCREAM);
			lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
			Level3.startCatch(level.getServer(), target, this);
		}
	}

	/**
	 * Holding a player. Nothing stops it now (Kerem): the lights come on the moment it catches someone and it keeps
	 * going in the light and in any beam, so the victim sees its face.
	 */
	private void catching(ServerLevel level) {
		if (victim.isRemoved() || !victim.isAlive() || victim.level() != level) {
			setFrozen(true);
			setVoice(VOICE_NONE);
			Level3.rescue(level.getServer(), victim, this);
			victim = null;
			return;
		}
		setFrozen(false);
		float yaw = (float) (Mth.atan2(victim.getZ() - getZ(), victim.getX() - getX()) * (180.0 / Math.PI)) - 90.0F;
		setYRot(yaw);
		setYBodyRot(yaw);
		setYHeadRot(yaw);
		// what the others see: the black dust it throws swarms over the victim, thicker and thicker
		float prog = (float) catchTicks / CATCH_TICKS;
		net.minecraft.core.particles.DustParticleOptions dust = new net.minecraft.core.particles.DustParticleOptions(0x050303, 1.2F + 2.3F * prog);
		level.sendParticles(dust, victim.getX(), victim.getY() + 0.3 + 1.2 * prog, victim.getZ(), (int) (8 + 70 * prog),
				0.3, 0.3 + 0.6 * prog, 0.3, 0.0);
		Vec3 from = getEyePosition(), to = victim.getEyePosition();
		for (int i = 0; i < 6; i++) {
			double t = random.nextDouble();
			Vec3 at = from.add(to.subtract(from).scale(t));
			level.sendParticles(dust, at.x, at.y, at.z, 1, 0.15, 0.15, 0.15, 0.0);
		}
		if (++catchTicks >= CATCH_TICKS) {
			ServerPlayer v = victim;
			victim = null;
			setVoice(VOICE_NONE);
			Level3.finishCatch(level.getServer(), v, this);
			cryCooldown = 200;
		}
	}

	/** Is it holding someone right now? */
	public boolean isCatching() {
		return victim != null;
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		if (victim != null && level() instanceof ServerLevel server) Level3.rescue(server.getServer(), victim, this);
		victim = null;
		super.remove(reason);
	}

	/** Start wandering from the tunnel it stands in: towards one of its ends, picked at random. */
	private void startWandering(Level3Layout layout) {
		long[] e = layout.edgeAt(getBlockX(), getBlockZ());
		if (e == null) {
			int[] n = layout.nearestNode(getBlockX(), getBlockZ());
			long[] idx = layout.regionOf(n[0], n[1]);
			// nearestNode returns a node's centre; find its indices
			for (long di = 0; di <= 1; di++) {
				for (long dj = 0; dj <= 1; dj++) {
					int[] c = layout.node(idx[0] + di, idx[1] + dj);
					if (c[0] == n[0] && c[1] == n[1]) goalNode = new long[]{idx[0] + di, idx[1] + dj};
				}
			}
			fromNode = null;
			return;
		}
		boolean first = random.nextBoolean();
		goalNode = first ? new long[]{e[0], e[1]} : new long[]{e[2], e[3]};
		fromNode = first ? new long[]{e[2], e[3]} : new long[]{e[0], e[1]};
	}

	private void walkTowards(ServerLevel level, Vec3 dest) {
		double dx = dest.x - getX(), dz = dest.z - getZ();
		double dist = Math.sqrt(dx * dx + dz * dz);
		if (dist < 0.02) return;
		double step = Math.min(SPEED, dist);
		Vec3 before = position();
		// it never goes into an exit corridor (not even into its doorway)
		Level3Layout layout = LayoutHolder.level3();
		double nx = getX() + dx / dist * (step + 0.4), nz = getZ() + dz / dist * (step + 0.4);
		int bx = Mth.floor(nx), bz = Mth.floor(nz);
		if (layout.roomAt(bx, bz) != null || layout.exitWithDoor(bx, bz) != null) return;
		move(MoverType.SELF, new Vec3(dx / dist * step, 0, dz / dist * step));
		float yaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
		setYRot(yaw);
		setYBodyRot(yaw);
		setYHeadRot(yaw);
		double moved = position().distanceTo(before);
		if (moved > 0.05 && ++stepTimer >= 6) {
			stepTimer = 0;
			// dry twigs cracking under it: heard 24 blocks away (volume 1.5), louder closer
			// (not into the exit corridors: no outside sound reaches in there)
			float pitch = 0.85F + random.nextFloat() * 0.3F;
			long seed = random.nextLong();
			for (ServerPlayer p : level.players()) {
				if (Level3.inExitRoom(p) || p.distanceToSqr(this) > 40 * 40) continue;
				p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
						net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(ModSounds.WEEPER_STEP),
						SoundSource.HOSTILE, getX(), getY(), getZ(), 1.5F, pitch, seed));
			}
		}
	}

	private boolean anyPlayerWithin(ServerLevel level, double range) {
		for (ServerPlayer p : level.players()) {
			if (!p.isSpectator() && !Level3.inExitRoom(p) && p.distanceToSqr(this) <= range * range) return true;
		}
		return false;
	}

	/** How far away it hears this player: running is loud, walking less so, sneaking quiet, standing still silent. */
	private static double hearing(ServerPlayer p) {
		if (!Level3.isMoving(p)) return CATCH_RANGE;
		if (p.isShiftKeyDown() || p.isCrouching()) return HEARING_SNEAK;
		return p.isSprinting() ? HEARING_SPRINT : HEARING;
	}

	/** The nearest player it can hear (see hearing), not inside an exit room. */
	private ServerPlayer nearestHeard(ServerLevel level, Level3Layout layout) {
		ServerPlayer best = null;
		double bestD = Double.MAX_VALUE;
		for (ServerPlayer p : level.players()) {
			if (p.isSpectator() || p.isCreative() || !p.isAlive() || Level3.isBeingCaught(p)) continue;
			if (layout.roomAt(p.getBlockX(), p.getBlockZ()) != null) continue;
			double d = p.distanceToSqr(this);
			double r = hearing(p);
			if (d <= r * r && d < bestD) {
				bestD = d;
				best = p;
			}
		}
		return best;
	}

	private boolean sees(ServerLevel level, ServerPlayer p) {
		return clear(level, getEyePosition(), p.getEyePosition()) && clear(level, position().add(0, 0.3, 0), p.position().add(0, 0.3, 0));
	}

	private boolean clear(ServerLevel level, Vec3 from, Vec3 to) {
		BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		return hit.getType() == HitResult.Type.MISS;
	}

	/** Is any flashlight beam on it right now (looking at its feet, middle or head, within range, nothing in between)? */
	private boolean litByFlashlight(ServerLevel level, ServerPlayer except) {
		double cos = Math.cos(Math.toRadians(BEAM_HALF_ANGLE));
		for (ServerPlayer p : level.players()) {
			// a beam from inside an exit corridor does not count: nothing in there affects it
			if (p == except || p.isSpectator() || !Flashlight.beaming(p) || Level3.inExitRoom(p)) continue;
			Vec3 eye = p.getEyePosition();
			if (eye.distanceToSqr(position()) > (Flashlight.RANGE + 2) * (Flashlight.RANGE + 2)) continue;
			Vec3 dir = Flashlight.beamDirection(p);
			for (double h : new double[]{0.3, 1.0, 1.7}) {
				Vec3 point = position().add(0, h, 0);
				Vec3 to = point.subtract(eye);
				double len = to.length();
				if (len < 1.0E-3) return true;
				if (to.dot(dir) / len < cos) continue;
				BlockHitResult hit = level.clip(new ClipContext(eye, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
				if (hit.getType() == HitResult.Type.MISS) return true;
			}
		}
		return false;
	}
}
