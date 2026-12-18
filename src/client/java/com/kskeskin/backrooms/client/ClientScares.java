package com.kskeskin.backrooms.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.Set;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.ModBlocks;
import com.kskeskin.backrooms.ModEntities;
import com.kskeskin.backrooms.ModSounds;
import com.kskeskin.backrooms.block.BunkerWritingBlock;
import com.kskeskin.backrooms.entity.ApparitionEntity;
import com.kskeskin.backrooms.entity.RunnerEntity;
import com.kskeskin.backrooms.entity.TrainEntity;
import com.kskeskin.backrooms.entity.WatchmanEntity;
import com.kskeskin.backrooms.event.Backrooms;
import com.kskeskin.backrooms.net.ScareDonePayload;
import com.kskeskin.backrooms.net.ScarePayload;
import com.kskeskin.backrooms.scare.Scare;
import com.kskeskin.backrooms.world.Level3Layout;
import com.kskeskin.backrooms.world.Level3WritingFrames;
import com.kskeskin.backrooms.world.PoolLayout;

/**
 * The client half of the scares (Kerem's plan, 2026-12-17): everything only the one player sees or hears. The server
 * says which ({@link ScarePayload}); when it really happened we answer {@link ScareDonePayload} and the server takes
 * the sanity. Block changes made here are only on this client (nobody else sees them) and are put back afterwards.
 * Also: the Watchman's lantern light, the train's sound and headlights, the runner killing the lamps behind it,
 * slower swimming up through Level 7's blood, the jumpscare picture.
 */
public final class ClientScares {
	private static final Random RANDOM = new Random();
	private static final Identifier JUMPSCARE_FACE = BackroomsMod.id("textures/gui/jumpscare.png");

	/** Blocks changed here, to be put back at tick {@code at} (only if still what we made them). */
	private record Swap(BlockPos pos, BlockState original, BlockState replaced, int[] at) {
	}

	private static final List<Swap> SWAPS = new ArrayList<>();
	/** Timed steps of the running scares. */
	private static final List<Step> STEPS = new ArrayList<>();
	private static final List<Figure> FIGURES = new ArrayList<>();
	private static final Set<Integer> SOUNDED = new HashSet<>();
	private static int nextId = -1_000_000;
	private static int clock;
	private static ResourceKey<Level> lastDim;

	private static int jumpscare;
	private static float shake, shakeDecay;
	private static int pulledDown;
	private static Writing writing;
	private static Mirror mirror;

	private record Step(int at, Runnable action) {
	}

	private ClientScares() {
	}

	// ---------------------------------------------------------------- entry points

	public static void receive(ScarePayload payload) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.level == null) return;
		RANDOM.setSeed(payload.seed());
		int kind = payload.kind();
		boolean ok = switch (kind) {
			case Scare.JUMPSCARE -> jumpscare(client);
			case Scare.WATCHMAN_JUMPSCARE -> watchmanJumpscare(client);
			case Scare.SILHOUETTE -> edgeFigure(client, 7, 14, kind);
			case Scare.STEPS_BEHIND -> stepsBehind(client);
			case Scare.DARK_CORRIDOR -> darkCorridor(client);
			case Scare.CORRIDOR_FIGURE -> edgeFigure(client, 14, 26, kind);
			case Scare.WALL_KNOCK -> wallKnock(client);
			case Scare.CAR_ALARM -> carAlarm(client);
			case Scare.ROOF_FIGURE -> roofFigure(client);
			case Scare.WINDOW_FACE -> windowFace(client);
			case Scare.WRITING -> writing(client);
			case Scare.BENCH_FIGURE -> benchFigure(client);
			case Scare.TRAIN_ANNOUNCE -> trainAnnounce(client);
			case Scare.LAMP_GLARE -> lampGlare(client);
			case Scare.RUMBLE -> rumble(client);
			case Scare.LIGHT_ROW -> lightRow(client);
			case Scare.MIRROR -> mirror(client);
			case Scare.STAINS -> stains(client);
			case Scare.BUBBLES -> bubbles(client);
			case Scare.PULLED_DOWN -> {
				pulledDown = 30;
				yield false;
			}
			default -> false;
		};
		BackroomsMod.LOGGER.debug("Scare {} -> {}", kind, ok);
	}

	private static void done(int kind) {
		if (ClientPlayNetworking.canSend(ScareDonePayload.TYPE)) ClientPlayNetworking.send(new ScareDonePayload(kind));
	}

	public static float shake() {
		return shake;
	}

	static boolean lightsActive() {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || client.player == null) return false;
		ResourceKey<Level> d = client.level.dimension();
		return (d == Backrooms.LEVEL_1 || d == Backrooms.LEVEL_4) && !client.level.getEntitiesOfClass(Entity.class,
				client.player.getBoundingBox().inflate(160), e -> e instanceof WatchmanEntity || e instanceof TrainEntity).isEmpty();
	}

	// ---------------------------------------------------------------- every tick

	static void tick(Minecraft client) {
		ClientLevel level = client.level;
		LocalPlayer p = client.player;
		if (level == null || p == null) {
			reset();
			return;
		}
		if (level.dimension() != lastDim) {
			reset();
			lastDim = level.dimension();
		}
		clock++;
		if (jumpscare > 0) jumpscare--;
		if (darkFace > 0) darkFace--;
		shake = Math.max(0.0F, shake - shakeDecay);

		for (Iterator<Step> it = STEPS.iterator(); it.hasNext(); ) {
			Step s = it.next();
			if (clock >= s.at()) {
				it.remove();
				s.action().run();
				// a step may add steps: start over next tick
				break;
			}
		}
		for (Iterator<Swap> it = SWAPS.iterator(); it.hasNext(); ) {
			Swap s = it.next();
			if (clock < s.at()[0]) continue;
			it.remove();
			if (level.getBlockState(s.pos()) == s.replaced()) level.setBlock(s.pos(), s.original(), 3);
		}
		figures(level, p);
		if (writing != null) writing.tick(level, p);
		if (mirror != null) mirror.tick(level, p);
		creatures(client, level, p);

		// Level 7: swimming up through blood is slower than through water; the hand pulls you down for a moment
		if (level.dimension() == Backrooms.LEVEL_7 && p.isInWater()) {
			Vec3 v = p.getDeltaMovement();
			if (pulledDown > 0) {
				pulledDown--;
				p.setDeltaMovement(v.x * 0.5, Math.min(v.y, -0.25), v.z * 0.5);
			} else if (v.y > 0.02) {
				p.setDeltaMovement(v.x, v.y * 0.55, v.z);
			}
		} else if (pulledDown > 0) {
			pulledDown--;
		}
	}

	private static void reset() {
		Minecraft client = Minecraft.getInstance();
		for (Figure f : FIGURES) f.remove(client.level);
		FIGURES.clear();
		SWAPS.clear();
		STEPS.clear();
		SOUNDED.clear();
		writing = null;
		if (mirror != null) mirror.end(Minecraft.getInstance().level);
		mirror = null;
		if (runLoop != null) runLoop.end();
		runLoop = null;
		darkLamps = null;
		darkFace = 0;
		pulledDown = 0;
	}

	// ---------------------------------------------------------------- helpers

	private static Vec3 flat(Vec3 v) {
		Vec3 f = new Vec3(v.x, 0, v.z);
		return f.lengthSqr() < 1.0e-6 ? new Vec3(0, 0, 1) : f.normalize();
	}

	private static Vec3 rotate(Vec3 dir, double degrees) {
		double r = Math.toRadians(degrees), c = Math.cos(r), s = Math.sin(r);
		return new Vec3(dir.x * c - dir.z * s, 0, dir.x * s + dir.z * c);
	}

	/** Angle (degrees) between where the player looks and {@code at}. */
	private static double angleTo(LocalPlayer p, Vec3 at) {
		Vec3 to = at.subtract(p.getEyePosition()).normalize();
		double cos = Mth.clamp(to.dot(p.getViewVector(1.0F)), -1.0, 1.0);
		return Math.toDegrees(Math.acos(cos));
	}

	private static boolean clear(ClientLevel level, LocalPlayer p, Vec3 from, Vec3 to) {
		return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
	}

	private static boolean passable(ClientLevel level, BlockPos pos) {
		return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getFluidState(pos).isEmpty();
	}

	/** Where somebody could stand at column x,z near height y (feet position), or null. */
	private static BlockPos stand(ClientLevel level, int x, int y, int z) {
		for (int dy = 2; dy >= -4; dy--) {
			BlockPos feet = new BlockPos(x, y + dy, z);
			if (passable(level, feet) && passable(level, feet.above()) && !passable(level, feet.below())) return feet;
		}
		return null;
	}

	private static float yawTowards(Vec3 from, Vec3 to) {
		return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * (180.0 / Math.PI)) - 90.0F;
	}

	private static void later(int ticks, Runnable r) {
		STEPS.add(new Step(clock + ticks, r));
	}

	private static void swap(ClientLevel level, BlockPos pos, BlockState to, int forTicks) {
		swapOne(level, pos, to, forTicks);
		BlockPos twin = twinOf(level, pos);
		if (twin != null) swapOne(level, twin, to, forTicks);
	}

	private static void swapOne(ClientLevel level, BlockPos pos, BlockState to, int forTicks) {
		BlockState was = level.getBlockState(pos);
		for (Swap s : SWAPS) if (s.pos().equals(pos)) {
			// already changed by us: keep the first original
			was = s.original();
			SWAPS.remove(s);
			break;
		}
		level.setBlock(pos, to, 3);
		SWAPS.add(new Swap(pos.immutable(), was, to, new int[]{clock + forTicks}));
	}

	private static void restore(ClientLevel level, BlockPos pos) {
		restoreOne(pos);
		BlockPos twin = twinOf(level, pos);
		if (twin != null) restoreOne(twin);
	}

	private static void restoreOne(BlockPos pos) {
		for (Swap s : SWAPS) if (s.pos().equals(pos)) {
			s.at()[0] = clock;
			return;
		}
	}

	/** Pool levels: the same block in the mirrored room behind the washroom mirror (null elsewhere). */
	private static BlockPos twinOf(ClientLevel level, BlockPos pos) {
		if (level.dimension() != Backrooms.LEVEL_6 && level.dimension() != Backrooms.LEVEL_7) return null;
		int v = PoolLayout.row(pos.getZ());
		if (v < 0 || v >= PoolLayout.MIRROR_V) return null;
		return new BlockPos(pos.getX(), pos.getY(), PoolLayout.mirrorZ(pos.getZ()));
	}

	// ---------------------------------------------------------------- sounds

	/** A one-shot sound {@code dx,dy,dz} away from the listener (in world directions), no fading with distance. */
	private static void near(SoundEvent sound, float volume, float pitch, double dx, double dy, double dz) {
		Minecraft.getInstance().getSoundManager().play(new OneShot(sound, volume, pitch, dx, dy, dz));
	}

	private static final class OneShot extends AbstractSoundInstance {
		OneShot(SoundEvent sound, float volume, float pitch, double dx, double dy, double dz) {
			super(sound, SoundSource.HOSTILE, SoundInstance.createUnseededRandom());
			this.relative = true;
			this.attenuation = SoundInstance.Attenuation.NONE;
			this.volume = volume;
			this.pitch = pitch;
			this.x = dx;
			this.y = dy;
			this.z = dz;
		}
	}

	// ---------------------------------------------------------------- jumpscare

	private static Identifier jumpTexture = JUMPSCARE_FACE;
	private static final Identifier WATCHMAN_FACE = BackroomsMod.id("textures/gui/watchman_face.png");

	/** Caught by the Watchman (Kerem): his face, right before you die. */
	private static boolean watchmanJumpscare(Minecraft client) {
		jumpTexture = WATCHMAN_FACE;
		jumpscare = 11;
		shake = 5.0F;
		shakeDecay = 0.3F;
		near(ModSounds.JUMPSCARE, 1.6F, 0.8F, 0, 0, 0);
		return true;
	}

	private static boolean jumpscare(Minecraft client) {
		jumpTexture = JUMPSCARE_FACE;
		jumpscare = 7 + RANDOM.nextInt(4);   // 0.35..0.5 s
		shake = 4.0F;
		shakeDecay = 0.25F;
		near(ModSounds.JUMPSCARE, 1.6F, 0.95F + RANDOM.nextFloat() * 0.1F, 0, 0, 0);
		done(Scare.JUMPSCARE);
		return true;
	}

	/** The face over the whole screen, shaking. */
	public static void extractRenderState(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
		darkFace(g);
		if (jumpscare <= 0) return;
		int w = g.guiWidth(), h = g.guiHeight();
		g.fill(0, 0, w, h, 0xFF000000);
		int size = (int) (Math.max(w, h) * 1.1);
		int jx = RANDOM.nextInt(9) - 4, jy = RANDOM.nextInt(9) - 4;
		int x = (w - size) / 2 + jx, y = (h - size) / 2 + jy;
		g.blit(RenderPipelines.GUI_TEXTURED, jumpTexture, x, y, 0.0F, 0.0F, size, size, 256, 256, 256, 256);
	}

	// ---------------------------------------------------------------- figures

	private static class Figure {
		final ApparitionEntity entity;
		final int kind;
		final float vanishAngle;
		final double vanishNear;
		final int born;
		final int life;
		int seen;
		int lookedAt;
		/** Kerem (2026-12-18): black figures come at the edge of the picture; gone after 4 s, when out of the picture or when you turn to them. */
		boolean edge;
		double spawnYaw;
		int hidden;

		Figure(ApparitionEntity entity, int kind, float vanishAngle, double vanishNear, int life) {
			this.entity = entity;
			this.kind = kind;
			this.vanishAngle = vanishAngle;
			this.vanishNear = vanishNear;
			this.born = clock;
			this.life = life;
		}

		Vec3 centre() {
			return entity.variant == ApparitionEntity.FACE ? entity.position().add(0, 1.75, 0) : entity.position().add(0, entity.variant == ApparitionEntity.SITTING ? 0.9 : 1.3, 0);
		}

		void remove(ClientLevel level) {
			if (level != null) level.removeEntity(entity.getId(), Entity.RemovalReason.DISCARDED);
		}
	}

	private static ApparitionEntity apparition(ClientLevel level, int variant, Vec3 at, float yaw) {
		ApparitionEntity e = new ApparitionEntity(ModEntities.APPARITION, level);
		e.variant = variant;
		e.setId(nextId--);
		e.snapTo(at.x, at.y, at.z, yaw, 0.0F);
		e.setYHeadRot(yaw);
		e.setYBodyRot(yaw);
		e.yHeadRotO = yaw;
		e.yBodyRotO = yaw;
		level.addEntity(e);
		return e;
	}

	private static Figure show(ClientLevel level, LocalPlayer p, int variant, Vec3 at, int kind, float vanishAngle, double vanishNear, int life) {
		ApparitionEntity e = apparition(level, variant, at, yawTowards(at, p.position()));
		Figure f = new Figure(e, kind, vanishAngle, vanishNear, life);
		FIGURES.add(f);
		return f;
	}

	/** Half the horizontal field of view (degrees). */
	private static double halfFovX(Minecraft client) {
		double v = Math.toRadians(client.options.fov().get() / 2.0);
		double aspect = client.getWindow().getWidth() / (double) Math.max(1, client.getWindow().getHeight());
		return Math.toDegrees(Math.atan(Math.tan(v) * aspect));
	}

	/** Sideways angle (degrees, 0..180) between where the player looks and {@code at}. */
	private static double yawOff(LocalPlayer p, Vec3 at) {
		Vec3 to = flat(at.subtract(p.getEyePosition()));
		Vec3 look = flat(p.getViewVector(1.0F));
		return Math.toDegrees(Math.acos(Mth.clamp(to.dot(look), -1.0, 1.0)));
	}

	/** A black figure standing right at the left or right edge of the picture, {@code minD..maxD} blocks away. */
	private static boolean edgeFigure(Minecraft client, int minD, int maxD, int kind) {
		ClientLevel level = client.level;
		LocalPlayer p = client.player;
		Vec3 look = flat(p.getViewVector(1.0F));
		double half = halfFovX(client);
		for (int tries = 0; tries < 60; tries++) {
			double a = (half - 3.0 - RANDOM.nextDouble() * 5.0) * (RANDOM.nextBoolean() ? 1 : -1);
			double d = minD + RANDOM.nextDouble() * (maxD - minD);
			Vec3 dir = rotate(look, a);
			BlockPos feet = stand(level, Mth.floor(p.getX() + dir.x * d), Mth.floor(p.getY()), Mth.floor(p.getZ() + dir.z * d));
			if (feet == null) continue;
			Vec3 at = Vec3.atBottomCenterOf(feet);
			if (!clear(level, p, p.getEyePosition(), at.add(0, 1.4, 0))) continue;
			double off = yawOff(p, at.add(0, 1.3, 0));
			if (off < half - 10 || off > half - 1) continue;
			Figure f = show(level, p, ApparitionEntity.SHADOW, at, kind, 0.0F, 3.0, 80);
			f.edge = true;
			f.spawnYaw = off;
			return true;
		}
		return false;
	}

	/** A figure standing {@code minD..maxD} blocks away, {@code minA..maxA} degrees off where the player looks. */
	private static boolean figure(Minecraft client, int variant, int minD, int maxD, int minA, int maxA, float vanishAngle, int kind) {
		ClientLevel level = client.level;
		LocalPlayer p = client.player;
		Vec3 look = flat(p.getViewVector(1.0F));
		for (int tries = 0; tries < 40; tries++) {
			double a = (minA + RANDOM.nextDouble() * (maxA - minA)) * (RANDOM.nextBoolean() ? 1 : -1);
			double d = minD + RANDOM.nextDouble() * (maxD - minD);
			Vec3 dir = rotate(look, a);
			BlockPos feet = stand(level, Mth.floor(p.getX() + dir.x * d), Mth.floor(p.getY()), Mth.floor(p.getZ() + dir.z * d));
			if (feet == null) continue;
			Vec3 at = Vec3.atBottomCenterOf(feet);
			if (!clear(level, p, p.getEyePosition(), at.add(0, 1.4, 0))) continue;
			show(level, p, variant, at, kind, vanishAngle, 3.0, 200);
			return true;
		}
		return false;
	}

	private static void figures(ClientLevel level, LocalPlayer p) {
		for (Iterator<Figure> it = FIGURES.iterator(); it.hasNext(); ) {
			Figure f = it.next();
			Vec3 c = f.centre();
			double angle = angleTo(p, c);
			boolean visible = angle < 50 && clear(level, p, p.getEyePosition(), c);
			if (visible) f.seen++;
			if (f.edge) {
				double off = yawOff(p, c);
				double half = halfFovX(Minecraft.getInstance());
				if (!clear(level, p, p.getEyePosition(), c)) f.hidden++;
				else f.hidden = 0;
				boolean outOfPicture = off > half + 2.0 || f.hidden > 3;
				boolean turnedTo = off < f.spawnYaw - 7.0;
				boolean close = p.position().distanceTo(f.entity.position()) < f.vanishNear;
				if (outOfPicture || turnedTo || close || clock - f.born > 80) {
					f.remove(level);
					it.remove();
					// it was there for a moment: it counts once seen at all
					done(f.kind);
					if (turnedTo) near(ModSounds.SCARE_STING, 0.35F, 0.8F + RANDOM.nextFloat() * 0.3F, 0, 0, 0);
				}
				continue;
			}
			if (f instanceof BenchFigure b) {
				// first look: it sits there; look away and back: gone (or when you come close)
				if (b.phase == 0 && angle < b.vanishAngle && visible && ++b.lookedAt >= 8) b.phase = 1;
				if (b.phase == 1 && angle > 45 && ++b.away >= 8) b.phase = 2;
				boolean close = p.position().distanceTo(b.entity.position()) < b.vanishNear;
				if (b.phase == 2 || close || clock - b.born > b.life) {
					b.remove(level);
					it.remove();
					if (b.phase >= 1 || close) done(b.kind);
				}
				continue;
			}
			if (angle < f.vanishAngle && visible) f.lookedAt++;
			else f.lookedAt = 0;
			boolean near = p.position().distanceTo(f.entity.position()) < f.vanishNear;
			boolean gone = f.lookedAt >= (f.entity.variant == ApparitionEntity.FACE ? 6 : 2) || near || clock - f.born > f.life;
			if (!gone) continue;
			f.remove(level);
			it.remove();
			if (f.kind >= 0 && (f.lookedAt > 0 || near || f.seen > 10)) {
				done(f.kind);
				near(ModSounds.SCARE_STING, 0.35F, 0.8F + RANDOM.nextFloat() * 0.3F, 0, 0, 0);
			}
		}
	}

	// ---------------------------------------------------------------- sounds only

	/**
	 * Kerem (2026-12-18): footsteps behind you that sound like another player's (the floor's own step sound, in the
	 * world, fading with distance the same way), coming closer step by step from ~14 blocks to right behind you.
	 */
	private static boolean stepsBehind(Minecraft client) {
		LocalPlayer p = client.player;
		Vec3 back = flat(p.getViewVector(1.0F)).scale(-1.0);
		BlockPos floor = p.blockPosition().below();
		net.minecraft.world.level.block.SoundType type = client.level.getBlockState(floor).getSoundType();
		if (client.level.getBlockState(floor).isAir()) type = net.minecraft.world.level.block.SoundType.WOOL;
		final net.minecraft.world.level.block.SoundType step = type;
		int steps = 10;
		for (int i = 0; i < steps; i++) {
			double dist = 14.0 - 12.5 * i / (steps - 1);
			later(i * 11 + RANDOM.nextInt(2), () -> {
				LocalPlayer me = Minecraft.getInstance().player;
				if (me == null) return;
				Vec3 at = me.position().add(back.scale(dist)).add(0, 0.1, 0);
				Minecraft.getInstance().getSoundManager().play(new net.minecraft.client.resources.sounds.SimpleSoundInstance(
						step.getStepSound(), SoundSource.PLAYERS, step.getVolume() * 0.3F, step.getPitch() * (0.95F + RANDOM.nextFloat() * 0.1F),
						RandomSource.create(), at.x, at.y, at.z));
			});
		}
		later(steps * 11, () -> done(Scare.STEPS_BEHIND));
		return true;
	}

	private static boolean wallKnock(Minecraft client) {
		LocalPlayer p = client.player;
		Vec3 look = flat(p.getViewVector(1.0F));
		for (int side : new int[]{RANDOM.nextBoolean() ? 1 : -1}) {
			for (int s : new int[]{side, -side}) {
				Vec3 dir = rotate(look, 90 * s);
				for (int d = 1; d <= 3; d++) {
					BlockPos at = BlockPos.containing(p.getEyePosition().add(dir.scale(d)));
					if (!passable(client.level, at)) {
						near(ModSounds.WALL_KNOCK, 1.0F, 0.9F + RANDOM.nextFloat() * 0.2F, dir.x * d, 0, dir.z * d);
						done(Scare.WALL_KNOCK);
						return true;
					}
				}
			}
		}
		return false;
	}

	/** Level 1 (Kerem): now and then a car alarm far away, 3-4 seconds. */
	private static boolean carAlarm(Minecraft client) {
		double a = RANDOM.nextDouble() * Math.PI * 2;
		near(ModSounds.CAR_ALARM, 0.22F + RANDOM.nextFloat() * 0.15F, 0.92F + RANDOM.nextFloat() * 0.16F, Math.cos(a) * 12, 0, Math.sin(a) * 12);
		done(Scare.CAR_ALARM);
		return true;
	}

	private static boolean trainAnnounce(Minecraft client) {
		if (client.level.dimension() != Backrooms.LEVEL_4) return false;
		near(ModSounds.TRAIN_ANNOUNCE, 1.0F, 1.0F, 0, 6, 0);
		return true;
	}

	private static boolean rumble(Minecraft client) {
		near(ModSounds.RAIL_RUMBLE, 1.0F, 0.9F + RANDOM.nextFloat() * 0.2F, 0, -2, 0);
		// a small earthquake: grows for a second, holds, dies away
		for (int t = 0; t < 70; t++) {
			int tt = t;
			later(t, () -> {
				float k = tt < 20 ? tt / 20.0F : tt < 45 ? 1.0F : (70 - tt) / 25.0F;
				shake = Math.max(shake, 1.6F * k);
				shakeDecay = 0.2F;
			});
		}
		done(Scare.RUMBLE);
		return true;
	}

	// ---------------------------------------------------------------- Level 0

	private static boolean isLevel0Lamp(BlockState s) {
		return s.is(ModBlocks.FLUORESCENT_LIGHT) || s.is(ModBlocks.FLICKERING_LIGHT) || s.is(ModBlocks.NERVOUS_FLICKERING_LIGHT);
	}

	/** The dark corridor running now: its lamps, how many went out, the running loop. */
	private static List<BlockPos> darkLamps;
	private static int darkOff, darkFar;
	/** The lamps right over you have gone out too (just before the light comes back). */
	private static boolean darkNearOff;
	private static RunLoop runLoop;
	private static int darkFace;
	private static final Identifier DARK_FACE = BackroomsMod.id("textures/gui/dark_face.png");

	/**
	 * Kerem (2026-12-18): the lamps go out quickly one after another coming towards you, the hum fading with every
	 * lamp that dies; something starts running in the dark, quiet at first, faster and louder the more lamps are out.
	 * Only the ones over you are left; it stays dark for a while; the lights come back and the running stops at once.
	 * One time in four a face flashes up just before they come back. Only this player sees it.
	 */
	private static boolean darkCorridor(Minecraft client) {
		if (darkLamps != null) return false;
		ClientLevel level = client.level;
		LocalPlayer p = client.player;
		BlockPos c = p.blockPosition();
		List<BlockPos> lamps = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-26, 0, -26), c.offset(26, 6, 26))) {
			if (isLevel0Lamp(level.getBlockState(pos))) lamps.add(pos.immutable());
		}
		if (lamps.size() < 6) return false;
		double px = p.getX(), pz = p.getZ();
		lamps.sort(Comparator.comparingDouble((BlockPos b) -> -Math.hypot(b.getX() + 0.5 - px, b.getZ() + 0.5 - pz)));
		darkLamps = lamps;
		darkOff = 0;
		darkFar = 0;
		darkNearOff = false;
		List<BlockPos> near = new ArrayList<>();
		int last = 0;
		BlockState off = ModBlocks.BROKEN_FLUORESCENT_LIGHT.defaultBlockState();
		for (BlockPos b : lamps) {
			double d = Math.hypot(b.getX() + 0.5 - px, b.getZ() + 0.5 - pz);
			if (d < 2.6) {
				// the ones over you stay lit through the dark, and only go out for a moment at the very end
				near.add(b);
				continue;
			}
			darkFar++;
			int at = 2 + (int) ((26 - Math.min(26, d)) * 0.8);
			last = Math.max(last, at);
			later(at, () -> {
				swap(level, b, off, 600);
				darkOff++;
				if (RANDOM.nextInt(3) == 0) {
					Vec3 rel = Vec3.atCenterOf(b).subtract(Minecraft.getInstance().player.getEyePosition());
					near(ModSounds.LIGHT_FLICKER_OFF, 0.25F, 0.9F + RANDOM.nextFloat() * 0.2F, rel.x, rel.y, rel.z);
				}
			});
		}
		// something starts running as soon as the first lamps die
		later(4, () -> {
			runLoop = new RunLoop();
			Minecraft.getInstance().getSoundManager().play(runLoop);
		});
		int back = last + 150;   // ~7 s of dark once they are all out
		// Kerem: the lamp right over you goes out last, only for a second; the hum dies with it
		later(back - 20, () -> {
			ClientLevel l = Minecraft.getInstance().level;
			if (l == null) return;
			for (BlockPos b : near) swap(l, b, off, 600);
			darkNearOff = true;
			if (!near.isEmpty()) near(ModSounds.LIGHT_FLICKER_OFF, 0.5F, 1.0F, 0, 2, 0);
		});
		boolean face = RANDOM.nextInt(4) == 0;
		if (face) later(back - 6, () -> {
			darkFace = 6;   // 0.3 s
			near(ModSounds.JUMPSCARE, 1.2F, 0.8F, 0, 0, 0);
		});
		later(back, () -> {
			ClientLevel l = Minecraft.getInstance().level;
			if (l != null) for (BlockPos b : lamps) restore(l, b);
			if (runLoop != null) runLoop.end();
			runLoop = null;
			darkLamps = null;
			darkNearOff = false;
			near(ModSounds.LIGHT_FLICKER_ON, 0.6F, 1.0F, 0, 2, 0);
			done(Scare.DARK_CORRIDOR);
		});
		return true;
	}

	/** 0..1: how much of the dark corridor's lamps are out (0 when none is running; 1 once the one over you is out). */
	private static float darkness() {
		if (darkLamps == null || darkLamps.isEmpty()) return 0.0F;
		if (darkNearOff) return 1.0F;
		return 0.92F * Math.min(1.0F, darkOff / (float) Math.max(1, darkFar));
	}

	/**
	 * The hum (Kerem 2026-12-18): it fades as the lamps around die, but only goes silent when the lamp right over you
	 * goes out too (for a moment, at the end).
	 */
	static float humScale() {
		if (darkLamps == null || darkLamps.isEmpty()) return 1.0F;
		if (darkNearOff) return 0.0F;
		return 1.0F - 0.7F * Math.min(1.0F, darkOff / (float) Math.max(1, darkFar));
	}

	/** The running in the dark: quiet and slow at first, faster and louder the darker it gets. */
	private static final class RunLoop extends net.minecraft.client.resources.sounds.AbstractTickableSoundInstance {
		private final double angle = RANDOM.nextDouble() * Math.PI * 2;
		private int age;

		RunLoop() {
			super(ModSounds.RUNNING_LOOP, SoundSource.HOSTILE, SoundInstance.createUnseededRandom());
			this.looping = true;
			this.relative = true;
			this.attenuation = SoundInstance.Attenuation.NONE;
			this.volume = 0.05F;
			this.pitch = 0.75F;
		}

		void end() {
			stop();
		}

		@Override
		public void tick() {
			age++;
			float k = darkness();
			volume += ((0.08F + 1.0F * k * k) - volume) * 0.15F;
			pitch += ((0.75F + 0.55F * k) - pitch) * 0.15F;
			// somewhere out in the dark, slowly circling, coming closer as it gets darker
			double r = 12.0 - 7.0 * k, a = angle + age * 0.01;
			x = Math.cos(a) * r;
			z = Math.sin(a) * r;
			y = -1;
		}
	}

	/** The face in the dark (Kerem's creature): only as tall as the screen, the sides left open. */
	private static void darkFace(GuiGraphicsExtractor g) {
		if (darkFace <= 0) return;
		int w = g.guiWidth(), h = g.guiHeight();
		int size = (int) (h * 1.05);
		int x = (w - size) / 2 + RANDOM.nextInt(5) - 2, y = (h - size) / 2 + RANDOM.nextInt(5) - 2;
		g.blit(RenderPipelines.GUI_TEXTURED, DARK_FACE, x, y, 0.0F, 0.0F, size, size, 256, 256, 256, 256);
	}

	// ---------------------------------------------------------------- Level 2

	private static boolean roofFigure(Minecraft client) {
		ClientLevel level = client.level;
		LocalPlayer p = client.player;
		Vec3 look = flat(p.getViewVector(1.0F));
		double half = halfFovX(client), halfV = client.options.fov().get() / 2.0;
		for (int tries = 0; tries < 80; tries++) {
			Vec3 dir = rotate(look, (half - 3.0 - RANDOM.nextDouble() * 6.0) * (RANDOM.nextBoolean() ? 1 : -1));
			double d = 18 + RANDOM.nextDouble() * 24;
			int x = Mth.floor(p.getX() + dir.x * d), z = Mth.floor(p.getZ() + dir.z * d);
			int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
			if (top < p.getY() + 6) continue;
			Vec3 at = new Vec3(x + 0.5, top, z + 0.5);
			Vec3 c = at.add(0, 1.3, 0);
			if (!passable(level, BlockPos.containing(at)) || !clear(level, p, p.getEyePosition(), c)) continue;
			// up there, but still inside the picture
			Vec3 to = c.subtract(p.getEyePosition());
			double elev = Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)));
			if (Math.abs(elev + p.getXRot()) > halfV - 4) continue;
			double off = yawOff(p, c);
			if (off < half - 12 || off > half - 1) continue;
			Figure f = show(level, p, ApparitionEntity.SHADOW, at, Scare.ROOF_FIGURE, 0.0F, 0.0, 80);
			f.edge = true;
			f.spawnYaw = off;
			return true;
		}
		return false;
	}

	private static boolean isGlass(BlockState s) {
		String path = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
		return path.contains("glass");
	}

	private static boolean windowFace(Minecraft client) {
		ClientLevel level = client.level;
		LocalPlayer p = client.player;
		BlockPos c = p.blockPosition();
		List<BlockPos> glass = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-12, -2, -12), c.offset(12, 8, 12))) {
			if (isGlass(level.getBlockState(pos))) glass.add(pos.immutable());
		}
		java.util.Collections.shuffle(glass, RANDOM);
		for (BlockPos g : glass) {
			Vec3 centre = Vec3.atCenterOf(g);
			double dist = centre.distanceTo(p.getEyePosition());
			if (dist < 4 || angleTo(p, centre) > 45) continue;
			BlockHitResult hit = level.clip(new ClipContext(p.getEyePosition(), centre, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			if (hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(g)) continue;
			Direction face = hit.getDirection();
			BlockPos behind = g.relative(face.getOpposite());
			if (!passable(level, behind)) continue;
			Vec3 at = Vec3.atCenterOf(behind).add(Vec3.atLowerCornerOf(face.getUnitVec3i()).scale(0.2)).subtract(0, 1.75, 0);
			show(level, p, ApparitionEntity.FACE, at, Scare.WINDOW_FACE, 7.0F, 2.5, 160);
			return true;
		}
		return false;
	}

	// ---------------------------------------------------------------- Level 3: the writing changes while you look

	private static boolean writing(Minecraft client) {
		if (writing != null) return false;
		writing = new Writing(RANDOM.nextInt(Level3Layout.HIDDEN_TEXTS.length));
		return true;
	}

	private static final class Writing {
		/** Kerem (2026-12-18): the writing changes letter by letter, not at once, in about 1.5 s. */
		static final int CHANGE_TICKS = 30;
		final int hidden;
		final int born = clock;
		List<BlockPos> run;
		List<BlockState> base;
		int[][] frames;
		int step;
		int looked;
		int away;
		boolean changed;
		int changedAt;

		Writing(int hidden) {
			this.hidden = hidden;
		}

		void tick(ClientLevel level, LocalPlayer p) {
			if (!changed) {
				if (clock - born > 20 * 90) {
					writing = null;
					return;
				}
				List<BlockPos> r = lookedAtRun(level, p);
				if (r == null) {
					looked = 0;
					return;
				}
				if (++looked < 30) return;
				// only a whole writing (all of its tiles loaded and in a row)
				int first = level.getBlockState(r.get(0)).getValue(BunkerWritingBlock.TILE);
				int text = Level3Layout.textOfTile(first);
				if (text < 0 || first != Level3Layout.tileStart(text) || r.size() != Level3Layout.textTiles(text)) {
					looked = 0;
					return;
				}
				// while you read it: it says something else, one letter after the other
				run = r;
				base = new ArrayList<>();
				for (BlockPos b : run) base.add(level.getBlockState(b));
				frames = Level3WritingFrames.FRAMES[text][hidden];
				step = 0;
				changed = true;
				changedAt = clock;
				done(Scare.WRITING);
				return;
			}
			int want = Math.min(frames.length, (clock - changedAt + 1) * frames.length / CHANGE_TICKS);
			while (step < want) {
				int[] frame = frames[step++];
				for (int i = 0; i < run.size() && i < frame.length; i++) {
					BlockPos b = run.get(i);
					BlockState to = frame[i] < 0 ? plainWall(level, b) : base.get(i).setValue(BunkerWritingBlock.TILE, frame[i]);
					if (level.getBlockState(b) != to) swap(level, b, to, 20 * 60);
				}
			}
			if (step < frames.length) return;
			// once you look away for a moment (or after half a minute) it is back as it was
			BlockPos mid = run.get(Math.min(1, run.size() - 1));
			if (angleTo(p, Vec3.atCenterOf(mid)) > 50) away++;
			else away = 0;
			if (away > 20 || clock - changedAt > 600) {
				for (BlockPos b : run) restore(level, b);
				writing = null;
			}
		}

		private static BlockState plainWall(ClientLevel level, BlockPos b) {
			BlockState above = level.getBlockState(b.above());
			if (above.is(ModBlocks.BUNKER_WALL) || above.is(ModBlocks.BUNKER_WALL_UPPER)) return above;
			BlockState below = level.getBlockState(b.below());
			if (below.is(ModBlocks.BUNKER_WALL) || below.is(ModBlocks.BUNKER_WALL_UPPER)) return below;
			return ModBlocks.BUNKER_WALL.defaultBlockState();
		}

		/** The whole writing (left to right) whose block is right under the cross hair, at least 3 tiles long. */
		private static List<BlockPos> lookedAtRun(ClientLevel level, LocalPlayer p) {
			Vec3 eye = p.getEyePosition();
			BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(p.getViewVector(1.0F).scale(14)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
			if (hit.getType() != HitResult.Type.BLOCK) return null;
			BlockState s = level.getBlockState(hit.getBlockPos());
			if (!s.is(ModBlocks.BUNKER_WRITING)) return null;
			Direction facing = s.getValue(BlockStateProperties.HORIZONTAL_FACING);
			// which way along the wall the tiles count up
			Direction along = facing.getClockWise();
			BlockPos b = hit.getBlockPos();
			int tile = s.getValue(BunkerWritingBlock.TILE);
			if (tile >= Level3Layout.TOTAL_TILES) return null;   // a scare frame, not a placed writing
			if (!isTile(level, b.relative(along), tile + 1, facing) && !isTile(level, b.relative(along.getOpposite()), tile - 1, facing)) {
				along = along.getOpposite();
			}
			if (!isTile(level, b.relative(along), tile + 1, facing) && !isTile(level, b.relative(along.getOpposite()), tile - 1, facing)) return null;
			BlockPos start = b;
			int t = tile;
			while (isTile(level, start.relative(along.getOpposite()), t - 1, facing)) {
				start = start.relative(along.getOpposite());
				t--;
			}
			List<BlockPos> out = new ArrayList<>();
			BlockPos cur = start;
			int ct = t;
			while (isTile(level, cur, ct, facing) && out.size() < 12) {
				out.add(cur.immutable());
				cur = cur.relative(along);
				ct++;
			}
			return out.size() >= 3 ? out : null;
		}

		private static boolean isTile(ClientLevel level, BlockPos b, int tile, Direction facing) {
			BlockState s = level.getBlockState(b);
			return tile >= 0 && s.is(ModBlocks.BUNKER_WRITING) && s.getValue(BunkerWritingBlock.TILE) == tile
					&& s.getValue(BlockStateProperties.HORIZONTAL_FACING) == facing;
		}
	}

	// ---------------------------------------------------------------- Level 4

	/** Somebody sitting on a bench across the tracks; gone the next time you look at it or when you come close. */
	private static boolean benchFigure(Minecraft client) {
		ClientLevel level = client.level;
		LocalPlayer p = client.player;
		BlockPos c = p.blockPosition();
		List<BlockPos> seats = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-40, -4, -30), c.offset(40, 4, 30))) {
			if (Math.abs(pos.getX() - c.getX()) < 9) continue;
			if (level.getBlockState(pos).is(Blocks.SPRUCE_TRAPDOOR) && passable(level, pos.above()) && passable(level, pos.above(2))) seats.add(pos.immutable());
		}
		java.util.Collections.shuffle(seats, RANDOM);
		for (BlockPos s : seats) {
			Vec3 at = new Vec3(s.getX() + 0.5, s.getY() + 0.19 - 0.62, s.getZ() + 0.5);
			if (!clear(level, p, p.getEyePosition(), at.add(0, 1.4, 0))) continue;
			Figure f = show(level, p, ApparitionEntity.SITTING, at, Scare.BENCH_FIGURE, 0.0F, 7.0, 20 * 60);
			// it looks across the tracks (east or west), not at you
			float yaw = p.getX() > at.x ? -90.0F : 90.0F;
			f.entity.snapTo(at.x, at.y, at.z, yaw, 0.0F);
			f.entity.setYBodyRot(yaw);
			f.entity.setYHeadRot(yaw);
			f.entity.yBodyRotO = yaw;
			f.entity.yHeadRotO = yaw;
			FIGURES.remove(f);
			FIGURES.add(new BenchFigure(f));
			return true;
		}
		return false;
	}

	/** Seen once is fine; the second time you look at it, it is gone. */
	private static final class BenchFigure extends Figure {
		int phase, away;

		BenchFigure(Figure f) {
			super(f.entity, f.kind, 12.0F, f.vanishNear, f.life);
		}
	}

	// ---------------------------------------------------------------- Level 5

	private static boolean lampGlare(Minecraft client) {
		ClientLevel level = client.level;
		LocalPlayer p = client.player;
		BlockPos c = p.blockPosition();
		List<BlockPos> lamps = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-40, -3, -40), c.offset(40, 8, 40))) {
			if (level.getBlockState(pos).is(ModBlocks.METRO_LAMP)) lamps.add(pos.immutable());
		}
		java.util.Collections.shuffle(lamps, RANDOM);
		for (BlockPos b : lamps) {
			Vec3 at = Vec3.atCenterOf(b);
			double d = at.distanceTo(p.getEyePosition());
			if (d < 18 || angleTo(p, at) > 40) continue;
			BlockState s = level.getBlockState(b);
			BlockState glare = ModBlocks.METRO_LAMP_GLARE.withPropertiesOf(s);
			BlockState dead = ModBlocks.METRO_LAMP_DEAD.withPropertiesOf(s);
			swap(level, b, glare, 20 * 90);
			later(20 + RANDOM.nextInt(15), () -> {
				ClientLevel l = Minecraft.getInstance().level;
				if (l != null && l.getBlockState(b) == glare) {
					l.setBlock(b, dead, 3);
					for (Swap sw : SWAPS) if (sw.pos().equals(b)) {
						SWAPS.remove(sw);
						SWAPS.add(new Swap(b, sw.original(), dead, sw.at()));
						break;
					}
					Vec3 rel = at.subtract(Minecraft.getInstance().player.getEyePosition()).normalize().scale(6);
					near(ModSounds.LIGHT_FLICKER_OFF, 0.5F, 0.7F, rel.x, rel.y, rel.z);
				}
			});
			done(Scare.LAMP_GLARE);
			return true;
		}
		return false;
	}

	// ---------------------------------------------------------------- Level 6 / 8

	private static boolean lightRow(Minecraft client) {
		ClientLevel level = client.level;
		LocalPlayer p = client.player;
		BlockPos c = p.blockPosition();
		List<BlockPos> lamps = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-32, -2, -32), c.offset(32, 8, 32))) {
			// the lamps in the mirror go out with their real ones (swap)
			if (level.getBlockState(pos).is(ModBlocks.POOL_LAMP) && !PoolLayout.isTwin(pos.getZ())) lamps.add(pos.immutable());
		}
		if (lamps.size() < 4) return false;
		Vec3 look = flat(p.getViewVector(1.0F));
		// far end first, coming towards you, along the way you look
		lamps.sort(Comparator.comparingDouble((BlockPos b) -> -((b.getX() + 0.5 - p.getX()) * look.x + (b.getZ() + 0.5 - p.getZ()) * look.z)));
		double first = (lamps.get(0).getX() + 0.5 - p.getX()) * look.x + (lamps.get(0).getZ() + 0.5 - p.getZ()) * look.z;
		BlockState off = ModBlocks.POOL_LAMP_OFF.defaultBlockState();
		for (BlockPos b : lamps) {
			double along = (b.getX() + 0.5 - p.getX()) * look.x + (b.getZ() + 0.5 - p.getZ()) * look.z;
			int at = (int) ((first - along) * 0.8);
			later(at, () -> swap(level, b, off, 7));
		}
		near(ModSounds.LIGHT_FLICKER_OFF, 0.6F, 0.8F, look.x * 6, 3, look.z * 6);
		done(Scare.LIGHT_ROW);
		return true;
	}

	/** Armed now: the next time you look into a mirror somebody stands behind you in it. */
	private static boolean mirror(Minecraft client) {
		if (mirror != null) return false;
		mirror = new Mirror(client.level.dimension() == Backrooms.LEVEL_7 ? ApparitionEntity.COAT_BLOODY : ApparitionEntity.COAT);
		return true;
	}

	/**
	 * Kerem (2026-12-18): the mirrors reflect for real, so the figure really stands in the mirrored room: where
	 * somebody right behind you would be seen. He shows up while you are not looking at the mirror, stays at your
	 * back until you see him, and is gone (from the mirror too) once you turn round.
	 */
	private static final class Mirror {
		final int variant;
		final int born = clock;
		ApparitionEntity figure;
		BlockPos glass;
		int looked, away;

		Mirror(int variant) {
			this.variant = variant;
		}

		void end(ClientLevel level) {
			if (figure != null && level != null) level.removeEntity(figure.getId(), Entity.RemovalReason.DISCARDED);
			figure = null;
			mirror = null;
		}

		/** Where somebody 1.2 blocks behind you (seen from the mirror) stands in the mirrored room. */
		private static Vec3 behind(LocalPlayer p, boolean far) {
			double plane = PoolLayout.mirrorPlaneZ(far);
			double room = far ? -1 : 1;
			double z = p.getZ() + room * 1.2;
			return new Vec3(p.getX() + flat(p.getViewVector(1.0F)).x * -0.3, p.getY(), 2 * plane - z);
		}

		void tick(ClientLevel level, LocalPlayer p) {
			int v = PoolLayout.row(p.getBlockZ());
			boolean far = p.getZ() >= PoolLayout.LENGTH;
			if (figure == null) {
				if (clock - born > 20 * 120) {
					end(level);
					return;
				}
				// in front of the sinks, not looking at the mirror (yet)
				if (v < 3 || v >= PoolLayout.MIRROR_V) return;
				BlockPos c = p.blockPosition();
				glass = null;
				for (BlockPos pos : BlockPos.betweenClosed(c.offset(-6, -1, -8), c.offset(6, 3, 8))) {
					if (level.getBlockState(pos).is(ModBlocks.MIRROR)) {
						glass = pos.immutable();
						break;
					}
				}
				if (glass == null || angleTo(p, Vec3.atCenterOf(glass)) < 70) return;
				Vec3 at = behind(p, far);
				figure = apparition(level, variant, at, yawTowards(at, new Vec3(at.x, at.y, PoolLayout.mirrorPlaneZ(far))));
				return;
			}
			if (looked < 10) {
				// he keeps right behind you until you see him
				Vec3 at = behind(p, far);
				float yaw = yawTowards(at, new Vec3(at.x, at.y, PoolLayout.mirrorPlaneZ(far)));
				figure.snapTo(at.x, at.y, at.z, yaw, 0.0F);
				figure.setYHeadRot(yaw);
				figure.setYBodyRot(yaw);
			}
			Vec3 c = Vec3.atCenterOf(glass);
			boolean looking = angleTo(p, c) < 30 && p.getEyePosition().distanceTo(c) < 8;
			if (looking) {
				if (++looked == 10) {
					done(Scare.MIRROR);
					near(ModSounds.SCARE_STING, 0.5F, 0.85F, 0, 0, 0);
				}
				away = 0;
			} else if (looked >= 10) {
				// you turned round: nobody there; and he is gone from the mirror too
				if (++away > 6) end(level);
			}
			if (figure != null && (p.position().distanceTo(c) > 20 || v < 0 || v >= PoolLayout.MIRROR_V)) end(level);
		}
	}

	/** Level 7: the blood stains spread on the tiles around you. */
	private static boolean stains(Minecraft client) {
		ClientLevel level = client.level;
		LocalPlayer p = client.player;
		BlockPos c = p.blockPosition();
		List<BlockPos> tiles = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-7, -1, -7), c.offset(7, 3, 7))) {
			BlockState s = level.getBlockState(pos);
			if ((s.is(ModBlocks.POOL_TILE) || s.is(ModBlocks.POOL_STAIN)) && passable(level, pos.above()) && !PoolLayout.isTwin(pos.getZ())) tiles.add(pos.immutable());
		}
		if (tiles.isEmpty()) return false;
		BlockPos seed = tiles.get(RANDOM.nextInt(tiles.size()));
		tiles.sort(Comparator.comparingDouble(b -> b.distSqr(seed)));
		int n = Math.min(tiles.size(), 8 + RANDOM.nextInt(8));
		for (int i = 0; i < n; i++) {
			BlockPos b = tiles.get(i);
			later(i * 4, () -> {
				BlockState s = level.getBlockState(b);
				BlockState to = s.is(ModBlocks.POOL_STAIN) ? ModBlocks.POOL_STAIN_DARK.defaultBlockState() : ModBlocks.POOL_STAIN.defaultBlockState();
				// it stays (only here): it really spreads (and in the mirror)
				level.setBlock(b, to, 3);
				BlockPos t = twinOf(level, b);
				if (t != null) level.setBlock(t, to, 3);
			});
		}
		done(Scare.STAINS);
		return true;
	}

	/** Level 7: bubbles come up through the blood a few blocks out. */
	private static boolean bubbles(Minecraft client) {
		ClientLevel level = client.level;
		LocalPlayer p = client.player;
		for (int tries = 0; tries < 30; tries++) {
			double a = RANDOM.nextDouble() * Math.PI * 2, d = 3 + RANDOM.nextDouble() * 6;
			int x = Mth.floor(p.getX() + Math.cos(a) * d), z = Mth.floor(p.getZ() + Math.sin(a) * d);
			for (int y = Mth.floor(p.getY()) + 1; y > Mth.floor(p.getY()) - 6; y--) {
				BlockPos b = new BlockPos(x, y, z);
				if (level.getFluidState(b).isEmpty()) continue;
				if (!level.getFluidState(b.above()).isEmpty()) break;
				double sy = y + 0.9;
				for (int t = 0; t < 60; t += 2) {
					later(t, () -> {
						ClientLevel l = Minecraft.getInstance().level;
						if (l == null) return;
						for (int k = 0; k < 2; k++) {
							l.addParticle(ParticleTypes.BUBBLE_POP, x + 0.5 + (RANDOM.nextDouble() - 0.5), sy, z + 0.5 + (RANDOM.nextDouble() - 0.5), 0, 0.02, 0);
							l.addParticle(ParticleTypes.BUBBLE, x + 0.5 + (RANDOM.nextDouble() - 0.5), sy - 0.6, z + 0.5 + (RANDOM.nextDouble() - 0.5), 0, 0.15, 0);
						}
					});
				}
				Vec3 rel = new Vec3(x + 0.5, sy, z + 0.5).subtract(p.getEyePosition());
				near(ModSounds.BLOOD_BUBBLES, 0.9F, 0.8F + RANDOM.nextFloat() * 0.2F, rel.x, rel.y, rel.z);
				done(Scare.BUBBLES);
				return true;
			}
		}
		return false;
	}

	// ---------------------------------------------------------------- the creatures (server entities)

	private static void creatures(Minecraft client, ClientLevel level, LocalPlayer p) {
		ResourceKey<Level> d = level.dimension();
		if (d != Backrooms.LEVEL_4 && d != Backrooms.LEVEL_5) {
			SOUNDED.clear();
			return;
		}
		AABB box = p.getBoundingBox().inflate(220);
		for (Entity e : level.getEntitiesOfClass(Entity.class, box, e -> e instanceof TrainEntity || e instanceof RunnerEntity)) {
			if (e instanceof TrainEntity t) {
				// one roar and one horn per train (it is several entities)
				if (SOUNDED.add(-t.trainId())) {
					// Kerem: the roar grows as it comes and fades as it goes; a deep horn as it comes in
					client.getSoundManager().play(new TrainSoundInstance(t));
					client.getSoundManager().play(new TrainSoundInstance.Horn(t));
				}
			} else if (SOUNDED.add(e.getId())) {
				client.getSoundManager().play(new EntityBoundSoundInstance(ModSounds.RUNNER_RUSH, SoundSource.HOSTILE,
						3.0F, 1.0F, e, RANDOM.nextLong()));
			}
			if (e instanceof RunnerEntity r) {
				// the lamps die behind it
				Vec3 back = flat(Vec3.directionFromRotation(0.0F, r.getYRot())).scale(-2.0);
				BlockPos c = BlockPos.containing(r.position().add(back));
				for (BlockPos pos : BlockPos.betweenClosed(c.offset(-6, 0, -6), c.offset(6, 6, 6))) {
					BlockState s = level.getBlockState(pos);
					if (s.is(ModBlocks.METRO_LAMP) && Vec3.atCenterOf(pos).subtract(r.position()).dot(back) > 0) {
						swap(level, pos, ModBlocks.METRO_LAMP_DEAD.withPropertiesOf(s), 20 * 40);
					}
				}
			}
		}
		if (SOUNDED.size() > 64) SOUNDED.clear();
	}

	/** Light spots (see FlashlightLight): the Watchman's lantern, the train's headlights. */
	static void spots(ClientLevel level, float partial, List<float[]> out) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) return;
		ResourceKey<Level> d = level.dimension();
		if (d != Backrooms.LEVEL_1 && d != Backrooms.LEVEL_4) return;
		AABB box = client.player.getBoundingBox().inflate(160);
		for (Entity e : level.getEntitiesOfClass(Entity.class, box, e -> e instanceof WatchmanEntity || e instanceof TrainEntity)) {
			Vec3 pos = e.getPosition(partial);
			if (e instanceof WatchmanEntity) {
				// the lantern hangs at its right hand, a little in front
				Vec3 fwd = Vec3.directionFromRotation(0.0F, e.getYRot());
				Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
				Vec3 at = pos.add(0, 1.0, 0).add(fwd.scale(0.4)).add(right.scale(-0.45));
				FlashlightLight.addSpot(out, at, BlockPos.containing(at), 12.0F);
			} else if (e instanceof TrainEntity t) {
				if (t.index() != 0) continue;
				pos = new Vec3(pos.x, pos.y, pos.z + t.dir() * TrainEntity.SEG_LEN / 2.0);
				Vec3 at = pos.add(0, 1.2, t.dir() * 1.0);
				FlashlightLight.addSpot(out, at, BlockPos.containing(at), 15.0F);
				for (int k = 6; k <= 30; k += 6) {
					Vec3 a = pos.add(0, 1.0, t.dir() * k);
					FlashlightLight.addSpot(out, a, BlockPos.containing(a), 14.0F - 0.3F * k);
				}
			}
		}
	}

	// ---------------------------------------------------------------- Level 5 ghost train face (GhostTrainClient)

	private static ApparitionEntity trainFace;

	/** The ghost train's face at {@code at} (null: gone). */
	static void trainFace(ClientLevel level, Vec3 at) {
		if (at == null) {
			if (trainFace != null && level != null) level.removeEntity(trainFace.getId(), Entity.RemovalReason.DISCARDED);
			trainFace = null;
			return;
		}
		LocalPlayer p = Minecraft.getInstance().player;
		float yaw = p == null ? 0.0F : yawTowards(at, p.position());
		if (trainFace == null || trainFace.isRemoved()) {
			trainFace = apparition(level, ApparitionEntity.FACE, at, yaw);
		} else {
			trainFace.snapTo(at.x, at.y, at.z, yaw, 0.0F);
			trainFace.setYHeadRot(yaw);
			trainFace.setYBodyRot(yaw);
		}
	}

}
