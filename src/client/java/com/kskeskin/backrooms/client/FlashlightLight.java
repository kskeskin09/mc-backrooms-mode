package com.kskeskin.backrooms.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ByteMap;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.kskeskin.backrooms.flashlight.Flashlight;
import com.kskeskin.backrooms.net.FlashlightStatePayload;

/**
 * Flashlight beams, drawn by the client like dynamic lights (LambDynamicLights / OptiFine style): every frame the
 * beams of all players whose flashlight is on are cast from their eyes, the spots where they land light up the
 * blocks around them (falling off with the exact distance, so the patch glides along as the beam moves), and only the
 * chunk sections whose light changed are rebuilt. The light reaches around corners but not through walls (it spreads
 * from each spot through open space only). The block light lookup (LightCoordsUtil, used by vanilla and Sodium alike)
 * and the entity light lookup take the brighter of the world's light and the beam's (see the mixins).
 */
public final class FlashlightLight {
	/** Light level of a spot right in front of the lens, and how much it loses per block of beam. */
	private static final float LEVEL_NEAR = 15.0F;
	private static final float LOSS_PER_BLOCK = 0.25F;
	/**
	 * The cone (Kerem): rings of rays around the centre one, {degrees off the centre, rays, levels weaker, light lost per
	 * block around the spot}. Each ray lights where it really lands, so a beam held low along the floor lights a long
	 * stretch of it (the near rays land close, the upper ones far away) and a beam at a wall makes a round patch.
	 */
	private static final float[][] RINGS = {{6.0F, 6, 0.5F, 1.6F}, {12.0F, 10, 2.0F, 2.0F}, {18.0F, 12, 4.0F, 2.5F}};
	/** Dusty air (Kerem): faint light along the middle of the beam, and dust motes floating in it. */
	private static final float HAZE_LEVEL = 6.0F, HAZE_LOSS = 0.12F;
	private static final int HAZE_RANGE = 24;
	/** A weak battery's dark moment takes this many levels off. */
	private static final float DIM = 6.0F;
	/** Levels lost per block away from a spot (like vanilla light). */
	private static final float SPREAD_LOSS = 1.0F;
	/** At most this many blocks lit per spot (open spaces). */
	private static final int MAX_BLOCKS_PER_SPOT = 2500;

	/** Whose flashlight is on: entity id -> 1 on, 2 dark moment. */
	private static final Int2IntOpenHashMap STATES = new Int2IntOpenHashMap();
	private static final Int2ObjectOpenHashMap<Sway> SWAYS = new Int2ObjectOpenHashMap<>();
	private static final Long2ByteOpenHashMap EMPTY = new Long2ByteOpenHashMap();

	/** The beam light per block (BlockPos.asLong -> level), read by the chunk builder threads. Never changed once published. */
	private static volatile Long2ByteOpenHashMap light = EMPTY;
	private static float[] lastSpots = new float[0];
	private static ResourceKey<Level> lastDimension;
	private static long lastFrame;
	private static long lastCompute;

	private FlashlightLight() {
	}

	public static void receive(FlashlightStatePayload payload) {
		if (payload.state() == 0) STATES.remove(payload.entityId());
		else STATES.put(payload.entityId(), payload.state());
	}

	/** Beam light at a block (0 if none). Called from the chunk builder threads too. */
	public static int blockLight(BlockPos pos) {
		Long2ByteOpenHashMap map = light;
		if (map.isEmpty()) return 0;
		int v = map.get(pos.asLong());
		if (v > 0) hookHits++;
		return v;
	}

	// ---------------------------------------------------------------- fallback
	// If the renderer never asks LightCoordsUtil (some renderer / shader setups light the chunks their own way), the
	// beam is shown with real light blocks instead, placed only here on the client, in the air where the beams land.
	private static volatile int hookHits;
	private static long litSince;
	private static boolean fallback;
	private static long lastLog;
	private static final it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap PLACED = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();

	private static void checkHook(ClientLevel level, long now) {
		if (light.isEmpty()) {
			litSince = 0;
		} else if (litSince == 0) {
			litSince = now;
		} else if (!fallback && hookHits == 0 && now - litSince > 2_000_000_000L) {
			fallback = true;
			com.kskeskin.backrooms.BackroomsMod.LOGGER.warn("Flashlight: the renderer doesn't use LightCoordsUtil here; using client light blocks");
		}
		if (now - lastLog > 10_000_000_000L && !light.isEmpty()) {
			lastLog = now;
			com.kskeskin.backrooms.BackroomsMod.LOGGER.info("Flashlight: {} blocks lit, hook hits {}, fallback {}", light.size(), hookHits, fallback);
		}
	}

	/** Fallback: one light block per spot, in the air cell where the beam lands. */
	private static void placeLights(ClientLevel level, List<float[]> spots) {
		it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap want = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
		if (fallback) {
			for (float[] s : spots) {
				long k = BlockPos.asLong((int) s[4], (int) s[5], (int) s[6]);
				int v = Math.max(1, Math.min(15, Math.round(s[3])));
				if (v > want.get(k)) want.put(k, v);
			}
		}
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (it.unimi.dsi.fastutil.longs.Long2IntMap.Entry e : PLACED.long2IntEntrySet()) {
			if (want.get(e.getLongKey()) == e.getIntValue()) continue;
			m.set(e.getLongKey());
			if (level.getBlockState(m).is(net.minecraft.world.level.block.Blocks.LIGHT)) {
				level.setBlock(m, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
			}
		}
		it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap placed = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
		for (it.unimi.dsi.fastutil.longs.Long2IntMap.Entry e : want.long2IntEntrySet()) {
			m.set(e.getLongKey());
			net.minecraft.world.level.block.state.BlockState st = level.getBlockState(m);
			if (!st.isAir() && !st.is(net.minecraft.world.level.block.Blocks.LIGHT)) continue;
			if (PLACED.get(e.getLongKey()) != e.getIntValue() || !st.is(net.minecraft.world.level.block.Blocks.LIGHT)) {
				level.setBlock(m, net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState()
						.setValue(net.minecraft.world.level.block.LightBlock.LEVEL, e.getIntValue()), 3);
			}
			placed.put(e.getLongKey(), e.getIntValue());
		}
		PLACED.clear();
		PLACED.putAll(placed);
	}

	/** Every client tick: the sway of each shining player's beam (same as the server's). */
	static void tick(Minecraft client) {
		ClientLevel level = client.level;
		if (level == null || client.player == null) {
			STATES.clear();
			SWAYS.clear();
			light = EMPTY;
			lastSpots = new float[0];
			lastDimension = null;
			PLACED.clear();
			return;
		}
		if (lastDimension != level.dimension()) {
			// entity ids belong to the level: the server tells us again who shines here
			if (lastDimension != null) STATES.clear();
			lastDimension = level.dimension();
			light = EMPTY;
			PLACED.clear();
			lastSpots = new float[0];
		}
		SWAYS.keySet().removeIf(id -> !STATES.containsKey((int) id));
		for (Int2IntOpenHashMap.Entry e : STATES.int2IntEntrySet()) {
			Entity entity = level.getEntity(e.getIntKey());
			if (!(entity instanceof Player p)) continue;
			SWAYS.computeIfAbsent(e.getIntKey(), k -> new Sway()).tick(p);
		}
		// no dust motes in the beam any more (Kerem 2026-12-18); dust() is kept but unused
		// if the per-frame hook doesn't run for some reason, at least once a tick
		if (System.nanoTime() - lastFrame > 200_000_000L) update(client, 1.0F, false);
	}

	private static final java.util.Random DUST_RANDOM = new java.util.Random();
	private static final net.minecraft.core.particles.DustParticleOptions MOTE = new net.minecraft.core.particles.DustParticleOptions(0xE6E0D0, 0.45F);

	/** Dust motes floating in the beams (only where it is dark; in a lit place nobody sees them). */
	private static void dust(Minecraft client, ClientLevel level) {
		if (client.isPaused()) return;
		for (Int2IntOpenHashMap.Entry e : STATES.int2IntEntrySet()) {
			Entity entity = level.getEntity(e.getIntKey());
			if (!(entity instanceof Player p) || p.isSpectator() || p.distanceToSqr(client.player) > 64 * 64) continue;
			Sway sway = SWAYS.get(e.getIntKey());
			Vec3 eye = p.getEyePosition();
			float yaw = p.getYRot() + (sway == null ? 0.0F : sway.yawOff), pitch = p.getXRot() + (sway == null ? 0.0F : sway.pitchOff);
			Vec3 dir = Vec3.directionFromRotation(pitch, yaw);
			BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(dir.scale(20)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			double end = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().distanceTo(eye) : 20;
			if (end < 2.0) continue;
			Vec3 side = dir.cross(new Vec3(0, 1, 0));
			if (side.lengthSqr() < 1.0E-4) side = new Vec3(1, 0, 0);
			side = side.normalize();
			Vec3 up = side.cross(dir).normalize();
			for (int i = 0; i < 4; i++) {
				double t = 1.5 + DUST_RANDOM.nextDouble() * (end - 1.5);
				double r = t * Math.tan(Math.toRadians(12)) * Math.sqrt(DUST_RANDOM.nextDouble());
				double a = DUST_RANDOM.nextDouble() * Math.PI * 2;
				Vec3 at = eye.add(dir.scale(t)).add(side.scale(r * Math.cos(a))).add(up.scale(r * Math.sin(a)));
				BlockPos bp = BlockPos.containing(at);
				if (level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, bp) >= 8 || level.getBlockState(bp).isSolidRender()) continue;
				level.addParticle(MOTE, at.x, at.y, at.z, (DUST_RANDOM.nextDouble() - 0.5) * 0.01, (DUST_RANDOM.nextDouble() - 0.5) * 0.01, (DUST_RANDOM.nextDouble() - 0.5) * 0.01);
			}
		}
	}

	/** Every frame, before the level is drawn. */
	public static void onFrame() {
		Minecraft client = Minecraft.getInstance();
		lastFrame = System.nanoTime();
		update(client, client.getDeltaTracker().getGameTimeDeltaPartialTick(false), true);
	}

	private static void update(Minecraft client, float partial, boolean frame) {
		ClientLevel level = client.level;
		if (level == null) return;
		if (STATES.isEmpty() && light.isEmpty() && PLACED.isEmpty() && !GhostTrainClient.active() && !ClientScares.lightsActive()) return;
		// at most ~120 times a second (it is only redone when a beam really moved)
		long now = System.nanoTime();
		if (frame && now - lastCompute < 8_000_000L) return;

		List<float[]> spots = new ArrayList<>();
		List<float[]> haze = new ArrayList<>();
		for (Int2IntOpenHashMap.Entry e : STATES.int2IntEntrySet()) {
			Entity entity = level.getEntity(e.getIntKey());
			if (!(entity instanceof Player p) || p.isSpectator()) continue;
			Sway sway = SWAYS.get(e.getIntKey());
			float yawOff = sway == null ? 0.0F : sway.yaw(partial), pitchOff = sway == null ? 0.0F : sway.pitch(partial);
			Vec3 eye = p.getEyePosition(partial);
			float yaw = p.getViewYRot(partial) + yawOff, pitch = p.getViewXRot(partial) + pitchOff;
			float dim = (e.getIntValue() == 2 ? DIM : 0.0F) + warning(level, p, e.getIntKey(), now);
			ray(level, p, eye, yaw, pitch, dim, SPREAD_LOSS, spots);
			for (float[] ring : RINGS) {
				int n = (int) ring[1];
				for (int i = 0; i < n; i++) {
					double a = Math.PI * 2 * (i + 0.5 * (ring[0] / 6.0F)) / n;
					// off the centre on a circle (yaw stretched by 1/cos(pitch) so the cone stays round looking up/down)
					double cos = Math.max(0.2, Math.cos(Math.toRadians(pitch)));
					ray(level, p, eye, yaw + (float) (ring[0] * Math.cos(a) / cos), pitch + (float) (ring[0] * Math.sin(a)), ring[2] + dim, ring[3], spots);
				}
			}
			haze.add(new float[]{(float) eye.x, (float) eye.y, (float) eye.z, yaw, pitch, dim});
		}
		// Level 5: a ghost train's headlights
		GhostTrainClient.spots(level, partial, spots);
		// the Watchman's lantern, the train's headlights
		ClientScares.spots(level, partial, spots);
		checkHook(level, now);
		if (fallback || !PLACED.isEmpty()) placeLights(level, spots);
		spots = dedupe(spots);
		float[] flat = new float[spots.size() * 8];
		for (int i = 0; i < spots.size(); i++) System.arraycopy(spots.get(i), 0, flat, i * 8, 8);
		if (same(flat, lastSpots)) return;
		lastSpots = flat;
		lastCompute = now;

		Long2ByteOpenHashMap next = new Long2ByteOpenHashMap();
		for (float[] s : spots) spread(level, s, next);
		for (float[] h : haze) haze(level, h, next);
		Long2ByteOpenHashMap old = light;
		light = next.isEmpty() ? EMPTY : next;
		markChanged(level, old, next);
	}

	/** Per beam owner: {end of the current dip, start of the next one} (nanoTime). */
	private static final it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<long[]> WARN = new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>();
	private static final java.util.Random WARN_RANDOM = new java.util.Random();
	/** How near a Weeping makes the flashlight nervous. */
	private static final double WARN_RANGE = 15.0;

	/**
	 * Level 3 (Kerem): with a Weeping within 15 blocks the beam stutters now and then, short little dips, more often the
	 * nearer it is. Only what you see: the server never hears of it, so the Weeping still stays frozen in the beam.
	 */
	private static float warning(ClientLevel level, Player p, int id, long now) {
		double nearest = Double.MAX_VALUE;
		for (com.kskeskin.backrooms.entity.WeeperEntity w : level.getEntitiesOfClass(com.kskeskin.backrooms.entity.WeeperEntity.class,
				p.getBoundingBox().inflate(WARN_RANGE))) {
			nearest = Math.min(nearest, w.distanceTo(p));
		}
		if (nearest > WARN_RANGE) {
			WARN.remove(id);
			return 0.0F;
		}
		long[] t = WARN.get(id);
		if (t == null) WARN.put(id, t = new long[]{0L, now + 200_000_000L});
		if (now >= t[1]) {
			double close = 1.0 - nearest / WARN_RANGE;           // 0 at 15 blocks, 1 right there
			t[0] = now + (50 + WARN_RANDOM.nextInt(90)) * 1_000_000L;
			long gap = (long) ((1400 - 1100 * close) * (0.6 + 0.8 * WARN_RANDOM.nextDouble()));
			t[1] = t[0] + gap * 1_000_000L;
		}
		return now < t[0] ? 3.0F + 2.0F * WARN_RANDOM.nextFloat() : 0.0F;
	}

	/** Several rays landing in the same block: only the brightest one counts. */
	private static List<float[]> dedupe(List<float[]> spots) {
		it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<float[]> best = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
		List<float[]> out = new ArrayList<>();
		for (float[] s : spots) {
			long k = BlockPos.asLong((int) s[4], (int) s[5], (int) s[6]);
			float[] b = best.get(k);
			if (b == null) {
				best.put(k, s);
				out.add(s);
			} else if (s[3] > b[3]) {
				System.arraycopy(s, 0, b, 0, 8);
			}
		}
		return out;
	}

	/** Faint light in the air along the middle of a beam (Kerem: like light in dusty air). */
	private static void haze(ClientLevel level, float[] h, Long2ByteOpenHashMap out) {
		Vec3 eye = new Vec3(h[0], h[1], h[2]);
		Vec3 dir = Vec3.directionFromRotation(h[4], h[3]);
		BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(dir.scale(HAZE_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, Minecraft.getInstance().player));
		double end = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().distanceTo(eye) : HAZE_RANGE;
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (double d = 1.5; d < end; d += 0.5) {
			Vec3 at = eye.add(dir.scale(d));
			m.set(at.x, at.y, at.z);
			int v = Math.round(HAZE_LEVEL - HAZE_LOSS * (float) d - h[5]);
			if (v < 1) break;
			if (level.getBlockState(m).isSolidRender()) continue;
			long k = m.asLong();
			if (v > out.get(k)) out.put(k, (byte) v);
		}
	}

	/** One ray: where it lands (or two spots in the air if it reaches nothing), as {x, y, z, level, startX, startY, startZ, loss}. */
	private static void ray(ClientLevel level, Player p, Vec3 eye, float yaw, float pitch, float weaker, float loss, List<float[]> spots) {
		Vec3 dir = Vec3.directionFromRotation(pitch, yaw);
		BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(dir.scale(Flashlight.RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (hit.getType() != HitResult.Type.BLOCK) {
			// into open space: the air out there lights up about as much as a wall there would
			for (double f : new double[]{0.45, 0.85}) {
				double d = Flashlight.RANGE * f;
				Vec3 at = eye.add(dir.scale(d));
				add(spots, at, BlockPos.containing(at), LEVEL_NEAR - LOSS_PER_BLOCK * (float) d - weaker, loss);
			}
			return;
		}
		double d = hit.getLocation().distanceTo(eye);
		Vec3 at = hit.getLocation().subtract(dir.scale(0.3));
		add(spots, at, hit.getBlockPos().relative(hit.getDirection()), LEVEL_NEAR - LOSS_PER_BLOCK * (float) d - weaker, loss);
	}

	static void addSpot(List<float[]> spots, Vec3 at, BlockPos start, float lv) {
		add(spots, at, start, lv, SPREAD_LOSS);
	}

	private static void add(List<float[]> spots, Vec3 at, BlockPos start, float lv, float loss) {
		if (lv < 1.0F) return;
		spots.add(new float[]{(float) at.x, (float) at.y, (float) at.z, Math.min(15.0F, lv), start.getX(), start.getY(), start.getZ(), loss});
	}

	/** Lights the blocks around a spot, through open space only (never through a wall). */
	private static void spread(ClientLevel level, float[] s, Long2ByteOpenHashMap out) {
		float lv = s[3];
		BlockPos start = new BlockPos((int) s[4], (int) s[5], (int) s[6]);
		if (level.getBlockState(start).isSolidRender()) return;
		LongOpenHashSet seen = new LongOpenHashSet();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		queue.add(start);
		seen.add(start.asLong());
		BlockPos.MutableBlockPos n = new BlockPos.MutableBlockPos();
		int count = 0;
		while (!queue.isEmpty() && count < MAX_BLOCKS_PER_SPOT) {
			BlockPos b = queue.poll();
			double dx = b.getX() + 0.5 - s[0], dy = b.getY() + 0.5 - s[1], dz = b.getZ() + 0.5 - s[2];
			double v = lv - s[7] * Math.sqrt(dx * dx + dy * dy + dz * dz);
			int value = (int) Math.round(v);
			if (value < 1) continue;
			count++;
			long key = b.asLong();
			if (value > out.get(key)) out.put(key, (byte) value);
			if (value <= 1) continue;
			for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
				n.setWithOffset(b, dir);
				long k = n.asLong();
				if (!seen.add(k)) continue;
				if (level.getBlockState(n).isSolidRender()) continue;
				queue.add(n.immutable());
			}
		}
	}

	private static boolean same(float[] a, float[] b) {
		if (a.length != b.length) return false;
		for (int i = 0; i < a.length; i += 8) {
			for (int k = 0; k < 3; k++) if (Math.abs(a[i + k] - b[i + k]) > 0.06F) return false;
			if (Math.abs(a[i + 3] - b[i + 3]) > 0.06F) return false;
		}
		return true;
	}

	/** Rebuild the chunk sections whose beam light changed (and the neighbour sections of blocks on their edges). */
	private static void markChanged(ClientLevel level, Long2ByteOpenHashMap old, Long2ByteOpenHashMap next) {
		LongOpenHashSet sections = new LongOpenHashSet();
		for (Long2ByteMap.Entry e : old.long2ByteEntrySet()) {
			if (next.get(e.getLongKey()) != e.getByteValue()) section(e.getLongKey(), sections);
		}
		for (Long2ByteMap.Entry e : next.long2ByteEntrySet()) {
			if (old.get(e.getLongKey()) != e.getByteValue()) section(e.getLongKey(), sections);
		}
		for (long s : sections) {
			int sx = BlockPos.getX(s), sy = BlockPos.getY(s), sz = BlockPos.getZ(s);
			level.setSectionRangeDirty(sx, sy, sz, sx, sy, sz);
		}
	}

	private static void section(long pos, LongOpenHashSet out) {
		int x = BlockPos.getX(pos), y = BlockPos.getY(pos), z = BlockPos.getZ(pos);
		int sx = x >> 4, sy = y >> 4, sz = z >> 4;
		int lx = x & 15, ly = y & 15, lz = z & 15;
		for (int ax = lx == 0 ? -1 : 0; ax <= (lx == 15 ? 1 : 0); ax++) {
			for (int ay = ly == 0 ? -1 : 0; ay <= (ly == 15 ? 1 : 0); ay++) {
				for (int az = lz == 0 ? -1 : 0; az <= (lz == 15 ? 1 : 0); az++) {
					out.add(BlockPos.asLong(sx + ax, sy + ay, sz + az));
				}
			}
		}
	}

	/** The beam sways a little with the player's steps (the same as on the server). */
	private static final class Sway {
		double phase;
		Vec3 last;
		float yawOff, pitchOff, yawBefore, pitchBefore;

		void tick(Player p) {
			yawBefore = yawOff;
			pitchBefore = pitchOff;
			Vec3 pos = p.position();
			Vec3 v = last == null ? Vec3.ZERO : pos.subtract(last);
			last = pos;
			double speed = Math.sqrt(v.x * v.x + v.z * v.z);
			double amp, freq;
			if (speed < 0.02) {
				amp = 0.35;
				freq = 0.06;
			} else if (p.isCrouching()) {
				amp = 0.7;
				freq = 0.33;
			} else if (p.isSprinting()) {
				amp = 3.0;
				freq = 0.8;
			} else {
				amp = 1.6;
				freq = 0.55;
			}
			phase += freq;
			float jump = p.onGround() ? 0.0F : (float) Math.max(-3.0, Math.min(3.0, v.y * 15.0));
			float targetYaw = (float) (amp * Math.sin(phase));
			float targetPitch = (float) (amp * 0.5 * Math.sin(2 * phase)) + jump;
			yawOff += (targetYaw - yawOff) * 0.5F;
			pitchOff += (targetPitch - pitchOff) * 0.5F;
		}

		float yaw(float partial) {
			return yawBefore + (yawOff - yawBefore) * partial;
		}

		float pitch(float partial) {
			return pitchBefore + (pitchOff - pitchBefore) * partial;
		}
	}
}
