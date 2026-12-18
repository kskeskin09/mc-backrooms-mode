package com.kskeskin.backrooms.event;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import com.kskeskin.backrooms.ModAttachments;
import com.kskeskin.backrooms.ModEntities;
import com.kskeskin.backrooms.ModSounds;
import com.kskeskin.backrooms.entity.BackroomsCreature;
import com.kskeskin.backrooms.entity.HandEntity;
import com.kskeskin.backrooms.entity.RunnerEntity;
import com.kskeskin.backrooms.entity.TrainEntity;
import com.kskeskin.backrooms.entity.WatchmanEntity;
import com.kskeskin.backrooms.net.ScareDonePayload;
import com.kskeskin.backrooms.net.ScarePayload;
import com.kskeskin.backrooms.scare.Scare;
import com.kskeskin.backrooms.world.LayoutHolder;
import com.kskeskin.backrooms.world.Level1Layout;
import com.kskeskin.backrooms.world.Level4Layout;
import com.kskeskin.backrooms.world.Level5Layout;
import com.kskeskin.backrooms.world.PoolLayout;

/**
 * The scare director (Kerem's plan, 2026-12-17). Per player it keeps two clocks: small scares (sounds, figures,
 * lights) and a big one (the level's chase or a jumpscare). Both come sooner the lower the player's sanity is and a
 * little sooner for somebody who wandered off from the group; nothing in the first minute (small) / two minutes (big)
 * after arriving in a level. Every scare that really happens costs sanity (Scare.sanityCost).
 * <ul>
 *   <li>Level 0: dark corridor or a jumpscare; figure at the end of a corridor, knocks on the wall.</li>
 *   <li>Level 1: the Watchman (chase); far car alarms (3-4 s).</li>
 *   <li>Level 2: jumpscare; a figure on a roof, a face in a window.</li>
 *   <li>Level 3: jumpscare (the Weeping is the chase); a writing changes while you look.</li>
 *   <li>Level 4: the train (after the broken announcement); a figure on a bench across the tracks.</li>
 *   <li>Level 5: the runner on the rails; a lamp flares white and dies, the rails shake.</li>
 *   <li>Level 6: jumpscare; a cabin door bangs, the lights go out down the hall and back, a figure in a white coat in the mirror.</li>
 *   <li>Level 7: the hand (pulls you to the bottom of the blood); stains spread, bubbles, the bloody figure in the mirror.</li>
 * </ul>
 * Below half sanity, anywhere: a figure at the edge of the view, steps behind you, a fake "found an exit" note.
 * Level 7's blood: swimming up is slower (client) and under it you lose your health in the time drowning would take.
 */
public final class Scares {
	private static final Random RANDOM = new Random();

	/** Seconds between small scares at full / no sanity, and between big ones. */
	private static final int SMALL_FULL = 95, SMALL_NONE = 40, BIG_FULL = 330, BIG_NONE = 190;
	/** After arriving: no small scare for this long, no big one for this long (seconds). */
	private static final int SMALL_FIRST = 60, BIG_FIRST = 120;
	/** Level-wide chases: at least this long between two in the same level (seconds). */
	private static final int CHASE_GAP = 170;
	/** Somebody farther than this from everybody else counts as alone (scares come a quarter sooner). */
	private static final double ALONE = 24.0;

	private static final class State {
		ResourceKey<Level> dim;
		int small, big;
	}

	private static final Map<UUID, State> STATES = new HashMap<>();
	/** Per level: server tick before which no new chase starts there. */
	private static final Map<ResourceKey<Level>, Integer> CHASE_DUE = new HashMap<>();

	/** Level 4: when the announced train comes, and for whom. */
	private static int trainAt = -1;
	private static UUID trainFor;
	/** Level 7: hands and who they are holding. */
	private static final List<Grab> GRABS = new ArrayList<>();
	/** Level 6: doors banging. */
	private static final List<int[]> DOOR_BANGS = new ArrayList<>();
	private static ServerLevel doorLevel;
	/** Level 7: ticks under the blood, per player. */
	private static final Map<UUID, Integer> UNDER = new HashMap<>();

	/** One hand going for one player (see {@link #grabs}). */
	private static final class Grab {
		final HandEntity hand;
		final ServerPlayer player;
		int ticks;
		double reachMax;
		/** Tick it caught the player (0 = not yet), where the player was then; tick it let go / gave up. */
		int caughtAt, doneAt;
		Vec3 caughtPos;

		Grab(HandEntity hand, ServerPlayer player) {
			this.hand = hand;
			this.player = player;
		}

		HandEntity hand() {
			return hand;
		}

		ServerPlayer player() {
			return player;
		}
	}

	/** Kerem 2026-12-18: it rises, then comes at you for a second; be 2 blocks farther than you were or it has you. */
	private static final int HAND_RISE = 5, HAND_REACH = 20, HAND_PULL = 16, HAND_SINK = 12;
	private static final double HAND_ESCAPE = 2.0, HAND_DEPTH = 10.0;

	private Scares() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Scares::tick);
		ServerPlayNetworking.registerGlobalReceiver(ScareDonePayload.TYPE, (payload, context) -> done(context.player(), payload.kind()));
	}

	// ---------------------------------------------------------------- clock

	private static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		if (now % 20 == 0) {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) director(server, p, now);
			STATES.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
			watchmen(server);
			chaseDrain(server);
		}
		train(server, now);
		grabs(server);
		doors();
		blood(server);
	}

	private static float sanity(ServerPlayer p) {
		Float v = p.getAttached(ModAttachments.SANITY);
		return v == null ? 20.0F : v;
	}

	public static void addSanity(ServerPlayer p, float delta) {
		float s = sanity(p);
		p.setAttached(ModAttachments.SANITY, Math.max(0.0F, Math.min(20.0F, s + delta)));
	}

	private static void done(ServerPlayer p, int kind) {
		if (p == null || !Backrooms.isInBackrooms(p)) return;
		scareSanity(p, Scare.sanityCost(kind));
	}

	/** Scares take a little sanity, but never below Scare.FLOOR on their own. */
	private static void scareSanity(ServerPlayer p, float cost) {
		float s = sanity(p);
		if (s > Scare.FLOOR) addSanity(p, -Math.min(cost, s - Scare.FLOOR));
	}

	private static int seconds(int full, int none, float sanity, boolean alone) {
		float f = Math.max(0.0F, Math.min(1.0F, sanity / 20.0F));
		float s = none + (full - none) * f;
		s *= 0.75F + RANDOM.nextFloat() * 0.5F;
		if (alone) s *= 0.75F;
		return Math.max(10, (int) s);
	}

	private static boolean alone(ServerPlayer p) {
		for (ServerPlayer q : ((ServerLevel) p.level()).players()) {
			if (q != p && !q.isSpectator() && q.isAlive() && q.distanceTo(p) < ALONE) return false;
		}
		return ((ServerLevel) p.level()).players().size() > 1;
	}

	private static void director(MinecraftServer server, ServerPlayer p, int now) {
		if (!Backrooms.isInBackrooms(p) || p.isSpectator() || p.isCreative() || !p.isAlive()) return;
		ResourceKey<Level> dim = p.level().dimension();
		State st = STATES.computeIfAbsent(p.getUUID(), id -> new State());
		if (st.dim != dim) {
			st.dim = dim;
			st.small = now + (SMALL_FIRST + RANDOM.nextInt(40)) * 20;
			st.big = now + (BIG_FIRST + RANDOM.nextInt(90)) * 20;
			return;
		}
		if (dim == Backrooms.LEVEL_3 && Level3.isBeingCaught(p)) return;
		float s = sanity(p);
		boolean alone = alone(p);
		if (now >= st.small) {
			st.small = now + seconds(SMALL_FULL, SMALL_NONE, s, alone) * 20;
			small(server, p, s);
		}
		if (now >= st.big) {
			// a chase that can't happen now (nobody near the water, no straight track...) tries again in 10 s
			st.big = big(server, p, now) ? now + seconds(BIG_FULL, BIG_NONE, s, alone) * 20 : now + 200;
		}
	}

	// ---------------------------------------------------------------- small scares

	private static void small(MinecraftServer server, ServerPlayer p, float sanity) {
		ResourceKey<Level> dim = p.level().dimension();
		List<Integer> options = new ArrayList<>();
		if (dim == Backrooms.LEVEL_0) {
			options.add(Scare.CORRIDOR_FIGURE);
			options.add(Scare.WALL_KNOCK);
		} else if (dim == Backrooms.LEVEL_1) {
			options.add(Scare.CAR_ALARM);
			options.add(Scare.CAR_ALARM);
		} else if (dim == Backrooms.LEVEL_2) {
			options.add(Scare.ROOF_FIGURE);
			options.add(Scare.WINDOW_FACE);
		} else if (dim == Backrooms.LEVEL_3) {
			options.add(Scare.WRITING);
			options.add(Scare.WRITING);
		} else if (dim == Backrooms.LEVEL_4) {
			options.add(Scare.BENCH_FIGURE);
			options.add(Scare.BENCH_FIGURE);
		} else if (dim == Backrooms.LEVEL_5) {
			options.add(Scare.LAMP_GLARE);
			options.add(Scare.RUMBLE);
		} else if (dim == Backrooms.LEVEL_6) {
			options.add(Scare.CABIN_DOOR);
			options.add(Scare.LIGHT_ROW);
			options.add(Scare.MIRROR);
		} else if (dim == Backrooms.LEVEL_7) {
			options.add(Scare.STAINS);
			options.add(Scare.BUBBLES);
			options.add(Scare.MIRROR);
		}
		if (sanity < 10.0F) {
			// below half: hallucinations join in, more of them the lower it gets
			options.add(Scare.SILHOUETTE);
			options.add(Scare.STEPS_BEHIND);
			if (sanity < 5.0F) options.add(Scare.SILHOUETTE);
			if (((ServerLevel) p.level()).players().size() > 1) options.add(-1);   // fake exit note
		}
		if (options.isEmpty()) return;
		start(server, p, options.get(RANDOM.nextInt(options.size())));
	}

	/** Carries out scare {@code kind} for {@code p} (debug command too). */
	public static boolean start(MinecraftServer server, ServerPlayer p, int kind) {
		if (kind == -1) return fakeExitNote(p);
		if (kind == Scare.CABIN_DOOR) return cabinDoor(p);
		send(p, kind, 0, 0);
		return true;
	}

	/** Sends scare {@code kind} to {@code p}'s client (creatures use it for their jumpscares). */
	public static void sendTo(ServerPlayer p, int kind) {
		send(p, kind, 0, 0);
	}

	private static void send(ServerPlayer p, int kind, int a, int b) {
		if (ServerPlayNetworking.canSend(p, ScarePayload.TYPE)) ServerPlayNetworking.send(p, new ScarePayload(kind, RANDOM.nextLong(), a, b));
	}

	/** Below half sanity, with others around: "<somebody> found an exit", but nobody did. */
	private static boolean fakeExitNote(ServerPlayer p) {
		List<ServerPlayer> others = new ArrayList<>();
		for (ServerPlayer q : ((ServerLevel) p.level()).players()) if (q != p && !q.isSpectator()) others.add(q);
		if (others.isEmpty()) return false;
		ServerPlayer who = others.get(RANDOM.nextInt(others.size()));
		Notices.send(p, Component.translatable("backrooms.exit_found", who.getName().getString())
				.withStyle(net.minecraft.ChatFormatting.GRAY, net.minecraft.ChatFormatting.ITALIC));
		done(p, Scare.STEPS_BEHIND);
		return true;
	}

	// ---------------------------------------------------------------- big scares

	private static boolean big(MinecraftServer server, ServerPlayer p, int now) {
		ResourceKey<Level> dim = p.level().dimension();
		ServerLevel level = (ServerLevel) p.level();
		if (dim == Backrooms.LEVEL_0) {
			send(p, RANDOM.nextInt(3) == 0 ? Scare.JUMPSCARE : Scare.DARK_CORRIDOR, 0, 0);
			return true;
		}
		if (dim == Backrooms.LEVEL_2 || dim == Backrooms.LEVEL_3 || dim == Backrooms.LEVEL_6) {
			send(p, Scare.JUMPSCARE, 0, 0);
			return true;
		}
		if (now < CHASE_DUE.getOrDefault(dim, 0)) return false;
		boolean started = false;
		if (dim == Backrooms.LEVEL_1) started = spawnWatchman(level, p);
		else if (dim == Backrooms.LEVEL_4) started = announceTrain(server, p);
		else if (dim == Backrooms.LEVEL_5) started = spawnRunner(level, p);
		else if (dim == Backrooms.LEVEL_7) started = hand(level, p);
		if (started) CHASE_DUE.put(dim, now + CHASE_GAP * 20);
		return started;
	}

	/** Testing: the big scare of the player's level right now. */
	public static String forceBig(MinecraftServer server, ServerPlayer p) {
		CHASE_DUE.remove(p.level().dimension());
		return big(server, p, server.getTickCount()) ? "SCARE_BIG_OK" : "SCARE_BIG_NO_ROOM";
	}

	// ---- Level 1: the Watchman

	private static final List<WatchmanEntity> WATCHMEN = new ArrayList<>();
	private static final int WATCHMAN_LIFE = 5 * 60 * 20;

	public static boolean spawnWatchman(ServerLevel level, ServerPlayer p) {
		if (level.dimension() != Backrooms.LEVEL_1 || Stairwell.isInside(p)) return false;
		Level1Layout layout = LayoutHolder.level1();
		for (int tries = 0; tries < 60; tries++) {
			double a = RANDOM.nextDouble() * Math.PI * 2;
			double r = 38 + RANDOM.nextDouble() * 22;
			int x = Mth.floor(p.getX() + Math.cos(a) * r), z = Mth.floor(p.getZ() + Math.sin(a) * r);
			Level1Layout.Column c = layout.column(x, z);
			if (c != Level1Layout.Column.FLOOR && c != Level1Layout.Column.LINE) continue;
			Vec3 at = new Vec3(x + 0.5, Level1Layout.FLOOR_Y + 1, z + 0.5);
			if (!level.isLoaded(BlockPos.containing(at)) || seenByAnyone(level, at.add(0, 1.6, 0))) continue;
			WatchmanEntity w = new WatchmanEntity(ModEntities.WATCHMAN, level);
			w.snapTo(at.x, at.y, at.z, RANDOM.nextFloat() * 360.0F, 0.0F);
			level.addFreshEntity(w);
			// it heads for where the player is now (not knowing it): it comes your way
			w.getNavigation().moveTo(p.getX(), p.getY(), p.getZ(), 0.75);
			WATCHMEN.add(w);
			return true;
		}
		return false;
	}

	private static boolean seenByAnyone(ServerLevel level, Vec3 at) {
		for (ServerPlayer q : level.players()) {
			if (q.distanceToSqr(at) > 64 * 64) continue;
			if (level.clip(new ClipContext(q.getEyePosition(), at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, q)).getType() == HitResult.Type.MISS) return true;
		}
		return false;
	}

	private static void watchmen(MinecraftServer server) {
		for (Iterator<WatchmanEntity> it = WATCHMEN.iterator(); it.hasNext(); ) {
			WatchmanEntity w = it.next();
			if (w.isRemoved()) {
				it.remove();
				continue;
			}
			ServerLevel level = (ServerLevel) w.level();
			double nearest = Double.MAX_VALUE;
			for (ServerPlayer q : level.players()) nearest = Math.min(nearest, q.distanceTo(w));
			// done with its round, or everybody is far: it goes away where nobody sees it
			if (!w.isChasing() && (w.age > WATCHMAN_LIFE || nearest > 110) && !seenByAnyone(level, w.getEyePosition())) {
				w.discard();
				it.remove();
			}
		}
	}

	/** Kerem (2026-12-18): sanity drops faster while something chases you (0.1 a second = 5 % every 10 s). */
	private static final float CHASE_DRAIN = 0.1F;

	private static void chaseDrain(MinecraftServer server) {
		java.util.Set<ServerPlayer> chased = new java.util.HashSet<>();
		for (WatchmanEntity w : WATCHMEN) if (!w.isRemoved() && w.target() != null) chased.add(w.target());
		for (Grab g : GRABS) if (g.doneAt == 0) chased.add(g.player());
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!Backrooms.isInBackrooms(p) || p.isSpectator() || p.isCreative() || !p.isAlive()) continue;
			ResourceKey<Level> dim = p.level().dimension();
			net.minecraft.world.phys.AABB around = p.getBoundingBox().inflate(40);
			if (dim == Backrooms.LEVEL_4 && !p.level().getEntitiesOfClass(TrainEntity.class, around.inflate(80), t -> t.fullBox().intersects(around.inflate(40))).isEmpty()) chased.add(p);
			if (dim == Backrooms.LEVEL_5 && !p.level().getEntitiesOfClass(RunnerEntity.class, around).isEmpty()) chased.add(p);
			if (dim == Backrooms.LEVEL_3 && !p.level().getEntitiesOfClass(com.kskeskin.backrooms.entity.WeeperEntity.class, p.getBoundingBox().inflate(24),
					w -> !w.isFrozen()).isEmpty()) chased.add(p);
		}
		for (ServerPlayer p : chased) {
			if (Backrooms.isInBackrooms(p) && p.isAlive() && !p.isCreative() && !p.isSpectator()) addSanity(p, -CHASE_DRAIN);
		}
	}

	/** All Watchmen around (for the motion lights). */
	public static List<WatchmanEntity> watchmenIn(ServerLevel level) {
		List<WatchmanEntity> out = new ArrayList<>();
		for (WatchmanEntity w : WATCHMEN) if (!w.isRemoved() && w.level() == level) out.add(w);
		return out;
	}

	// ---- Level 4: the train

	private static boolean announceTrain(MinecraftServer server, ServerPlayer p) {
		if (trainAt >= 0) return false;
		ServerLevel level = (ServerLevel) p.level();
		for (ServerPlayer q : level.players()) send(q, Scare.TRAIN_ANNOUNCE, 0, 0);
		trainAt = server.getTickCount() + 7 * 20;
		trainFor = p.getUUID();
		return true;
	}

	private static void train(MinecraftServer server, int now) {
		if (trainAt < 0 || now < trainAt) return;
		trainAt = -1;
		ServerPlayer p = trainFor == null ? null : server.getPlayerList().getPlayer(trainFor);
		if (p == null || p.level().dimension() != Backrooms.LEVEL_4) return;
		ServerLevel level = (ServerLevel) p.level();
		// the track nearest to them (if they stand on one, that one)
		int best = Level4Layout.TRACKS[0];
		double bestD = Double.MAX_VALUE;
		for (int t : Level4Layout.TRACKS) {
			double d = Math.abs(p.getX() - (t + 3.5));
			if (d < bestD) {
				bestD = d;
				best = t;
			}
		}
		int dir = RANDOM.nextBoolean() ? 1 : -1;
		int id = RANDOM.nextInt(Integer.MAX_VALUE - 1) + 1;
		for (int i = 0; i < TrainEntity.SEGMENTS; i++) {
			TrainEntity train = new TrainEntity(ModEntities.TRAIN, level);
			train.start(best, p.getZ() - dir * 170.0, dir, id, i);
			level.addFreshEntity(train);
		}
	}

	// ---- Level 5: the runner

	public static boolean spawnRunner(ServerLevel level, ServerPlayer p) {
		if (level.dimension() != Backrooms.LEVEL_5) return false;
		int[] s = Level5.runnerStart(p, 55);
		if (s == null) return false;
		RunnerEntity r = new RunnerEntity(ModEntities.RUNNER, level);
		r.start(s[0] + 0.5, Level5Layout.TRACK_Y + 0.6, s[1] + 0.5, s[2], s[3]);
		level.addFreshEntity(r);
		return true;
	}

	// ---- Level 7: the hand

	/** Somebody within 3 blocks of the blood (Kerem) is grabbed at. */
	public static boolean hand(ServerLevel level, ServerPlayer p) {
		if (level.dimension() != Backrooms.LEVEL_7 || p.isInWater()) return false;
		for (Grab g : GRABS) if (g.player() == p) return false;
		double px = p.getX(), pz = p.getZ();
		double dx = Math.max(Math.max(-px, px - PoolLayout.WIDTH), 0), dz = Math.max(Math.max(-pz, pz - PoolLayout.LENGTH), 0);
		double dist = Math.sqrt(dx * dx + dz * dz);
		if (dist > 3.0 || Math.abs(p.getY() - PoolLayout.FEET) > 1.5) return false;
		int wx = Mth.clamp(Mth.floor(px), 1, PoolLayout.WIDTH - 2), wz = Mth.clamp(Mth.floor(pz), 1, PoolLayout.LENGTH - 2);
		HandEntity hand = new HandEntity(ModEntities.HAND, level);
		// the arm's root sits in the blood's surface; the hand is aimed from there
		hand.snapTo(wx + 0.5, PoolLayout.FLOOR + 0.5, wz + 0.5, yawTo(wx + 0.5, wz + 0.5, p), 0.0F);
		hand.aim(hand.getYRot(), 0.0, 0.0);
		level.addFreshEntity(hand);
		level.playSound(null, wx + 0.5, PoolLayout.FEET, wz + 0.5, ModSounds.HAND_GRAB, SoundSource.HOSTILE, 2.5F, 1.0F);
		GRABS.add(new Grab(hand, p));
		return true;
	}

	private static float yawTo(double x, double z, Entity e) {
		return (float) (Mth.atan2(e.getZ() - z, e.getX() - x) * (180.0 / Math.PI)) - 90.0F;
	}

	/**
	 * Kerem 2026-12-18: the hand bursts out ({@link #HAND_RISE} ticks), then comes at you without stopping for one
	 * second; by then it reaches {@link #HAND_ESCAPE} blocks farther than you were. The moment it touches you it has
	 * you and goes back, dragging you {@link #HAND_DEPTH} blocks down into the blood (where the blood drowns you).
	 */
	private static void grabs(MinecraftServer server) {
		for (Iterator<Grab> it = GRABS.iterator(); it.hasNext(); ) {
			Grab g = it.next();
			HandEntity hand = g.hand;
			ServerPlayer p = g.player;
			int t = ++g.ticks;
			if (hand.isRemoved() || (g.doneAt == 0 && (p.isRemoved() || !p.isAlive() || p.level() != hand.level()))) {
				hand.discard();
				it.remove();
				continue;
			}
			double rx = p.getX() - hand.getX(), rz = p.getZ() - hand.getZ();
			double flat = Math.sqrt(rx * rx + rz * rz);
			double chest = p.getY() + 1.0 - hand.getY();
			if (g.doneAt > 0) {
				// letting go / giving up: back into the blood
				double f = 1.0 - (t - g.doneAt) / (double) HAND_SINK;
				hand.aim(hand.getYRot(), hand.reach() * f, Math.max(-1.0, hand.lift() * f - 0.3));
				if (t - g.doneAt >= HAND_SINK) {
					hand.discard();
					it.remove();
				}
				continue;
			}
			if (t <= HAND_RISE) {
				// bursting out, straight up
				hand.aim(yawTo(hand.getX(), hand.getZ(), p), 0.0, 2.2 * t / HAND_RISE);
				continue;
			}
			if (g.caughtAt == 0) {
				if (t == HAND_RISE + 1) g.reachMax = flat + HAND_ESCAPE;
				// coming at you, the whole second, wherever you go
				double out = g.reachMax * Math.min(1.0, (t - HAND_RISE) / (double) HAND_REACH);
				hand.aim(yawTo(hand.getX(), hand.getZ(), p), out, Mth.lerp(Math.min(1.0, out / Math.max(1.0, flat)), 2.2, chest));
				hand.setPhase(0);
				// the hand is ~2 blocks wide: it touches you when its end is within about a block of you
				if (flat <= out + 0.5 && Math.abs(chest - hand.lift()) < 2.5 && !p.isCreative() && !p.isSpectator()) {
					g.caughtAt = t;
					g.caughtPos = p.position();
					hand.setPhase(1);
					level(hand).playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.HAND_GRAB, SoundSource.HOSTILE, 2.0F, 0.8F);
					send(p, Scare.PULLED_DOWN, 0, 0);
					scareSanity(p, 0.6F);
				} else if (t >= HAND_RISE + HAND_REACH) {
					// got away
					hand.setPhase(2);
					scareSanity(p, 0.3F);
					g.doneAt = t;
				}
				continue;
			}
			// it has you: back over the blood, then down into it
			double f = Math.min(1.0, (t - g.caughtAt) / (double) HAND_PULL);
			double back = Math.min(1.0, f * 2.0), down = Math.max(0.0, f * 2.0 - 1.0);
			Vec3 over = new Vec3(hand.getX(), PoolLayout.FEET + 0.2, hand.getZ());
			Vec3 to = g.caughtPos.lerp(over, back * back * (3 - 2 * back));
			to = new Vec3(to.x, Mth.lerp(down, to.y, PoolLayout.FLOOR + 1.0 - HAND_DEPTH), to.z);
			p.teleport(new net.minecraft.world.level.portal.TeleportTransition((ServerLevel) p.level(), to, Vec3.ZERO, p.getYRot(), p.getXRot(),
					net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING));
			p.setDeltaMovement(Vec3.ZERO);
			double hx = to.x - hand.getX(), hz = to.z - hand.getZ();
			hand.aim(hand.getYRot(), Math.sqrt(hx * hx + hz * hz), to.y + 1.0 - hand.getY());
			if (f >= 1.0) {
				hand.setPhase(2);
				g.doneAt = t;
			}
		}
	}

	private static ServerLevel level(Entity e) {
		return (ServerLevel) e.level();
	}

	/** Level 7: under the blood you lose your health in the time vanilla drowning takes (15 s), no air bubbles. */
	private static void blood(MinecraftServer server) {
		ServerLevel level = server.getLevel(Backrooms.LEVEL_7);
		if (level == null) return;
		for (ServerPlayer p : level.players()) {
			if (!p.isAlive() || p.isSpectator() || p.isCreative() || !p.isUnderWater()) {
				UNDER.remove(p.getUUID());
				continue;
			}
			p.setAirSupply(p.getMaxAirSupply());
			int t = UNDER.merge(p.getUUID(), 1, Integer::sum);
			if (t % 15 == 0) BackroomsCreature.hurt(level, p, BackroomsCreature.BLOOD, p.getMaxHealth() / 20.0F);
		}
	}

	// ---- Level 6: a cabin door bangs

	private static boolean cabinDoor(ServerPlayer p) {
		if (p.level().dimension() != Backrooms.LEVEL_6) return false;
		ServerLevel level = (ServerLevel) p.level();
		List<BlockPos> doors = new ArrayList<>();
		BlockPos c = p.blockPosition();
		for (BlockPos pos : BlockPos.betweenClosed(c.offset(-10, -1, -10), c.offset(10, 1, 10))) {
			BlockState s = level.getBlockState(pos);
			// not one of the doors in the mirrored room behind the washroom mirror (those follow the real ones)
			if (s.is(Blocks.BIRCH_DOOR) && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER && pos.distSqr(c) > 4
					&& !com.kskeskin.backrooms.world.PoolLayout.isTwin(pos.getZ())) doors.add(pos.immutable());
		}
		if (doors.isEmpty()) return false;
		BlockPos door = doors.get(RANDOM.nextInt(doors.size()));
		doorLevel = level;
		boolean open = level.getBlockState(door).getValue(BlockStateProperties.OPEN);
		// within a second: open, shut, open, shut ... and back to how it was
		for (int i = 0; i < 6; i++) DOOR_BANGS.add(new int[]{door.getX(), door.getY(), door.getZ(), 3 * i + 1, (i % 2 == 0) != open ? 1 : 0});
		done(p, Scare.CABIN_DOOR);
		return true;
	}

	private static void doors() {
		if (DOOR_BANGS.isEmpty() || doorLevel == null) return;
		for (Iterator<int[]> it = DOOR_BANGS.iterator(); it.hasNext(); ) {
			int[] d = it.next();
			if (--d[3] > 0) continue;
			it.remove();
			BlockPos pos = new BlockPos(d[0], d[1], d[2]);
			BlockState s = doorLevel.getBlockState(pos);
			if (s.getBlock() instanceof DoorBlock door) door.setOpen(null, doorLevel, s, pos, d[4] == 1);
		}
	}

	/** Testing line for the CI smoke test: the new creatures can be made. */
	public static String report(MinecraftServer server) {
		ServerLevel l1 = server.getLevel(Backrooms.LEVEL_1);
		if (l1 == null) return "SCARES_BAD no level";
		boolean ok = new WatchmanEntity(ModEntities.WATCHMAN, l1).isAlive() && new RunnerEntity(ModEntities.RUNNER, l1).isAlive()
				&& new TrainEntity(ModEntities.TRAIN, l1).isAlive() && new HandEntity(ModEntities.HAND, l1).isAlive();
		return ok ? "SCARES_OK" : "SCARES_BAD";
	}

	/** Testing: the message players see when a scare is started by name. */
	public static Component describe(int kind) {
		return Component.literal("scare " + kind);
	}
}
