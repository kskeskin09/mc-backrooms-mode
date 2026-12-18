package com.kskeskin.backrooms.event;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/**
 * How much noise a player makes, on a 0..15 scale (Kerem 2026-12-18): the same number drives the noise meter in the
 * top-right corner of the screen and how far creatures (the Watchman) hear you.
 * <ul>
 *   <li>sneaking 1-2, walking 3-4, running 7-8, a jump 6-7, a running jump 10-11 (it wavers between the two);</li>
 *   <li>voice chat by loudness: a whisper is heard 4 blocks away, loud talk 20 (Kerem: "4 to 20").</li>
 * </ul>
 * The client works the same numbers out for its own meter (see {@link #movement}); the server keeps them per player
 * for the creatures.
 */
public final class Noise {
	public static final int MAX = 15;
	/** Ticks a jump stays loud after take-off. */
	public static final int JUMP_TICKS = 12;

	/** Bars -> blocks a creature hears it from. Sneak 1.5 -> 4, walk 3.5 -> 10, run 7.5 -> 18 (Kerem), then on. */
	private static final double[][] CURVE = {{0, 0}, {1.5, 4}, {3.5, 10}, {7.5, 18}, {15, 30}};

	private static final Map<UUID, State> STATES = new HashMap<>();

	private static final class State {
		Vec3 last;
		boolean wasOnGround = true;
		int jumpTicks;
		boolean runJump;
		float peak;
	}

	private Noise() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Noise::tick);
	}

	/**
	 * Movement noise in bars (0 when standing still). {@code speed} = horizontal blocks this tick, {@code jumpTicks} =
	 * ticks of jump loudness left, {@code wobble} 0..1 picks the lower/higher of each pair.
	 */
	public static float movement(boolean crouching, boolean sprinting, double speed, int jumpTicks, boolean runJump, float wobble) {
		int lo;
		if (jumpTicks > 0) lo = runJump ? 10 : 6;
		else if (speed < 0.02) return 0.0F;
		else if (crouching) lo = 1;
		else if (sprinting) lo = 7;
		else lo = 3;
		return lo + wobble;
	}

	public static double blocks(float bars) {
		for (int i = 1; i < CURVE.length; i++) {
			if (bars <= CURVE[i][0]) {
				double t = (bars - CURVE[i - 1][0]) / (CURVE[i][0] - CURVE[i - 1][0]);
				return CURVE[i - 1][1] + t * (CURVE[i][1] - CURVE[i - 1][1]);
			}
		}
		return CURVE[CURVE.length - 1][1];
	}

	public static float bars(double blocks) {
		for (int i = 1; i < CURVE.length; i++) {
			if (blocks <= CURVE[i][1]) {
				double t = (blocks - CURVE[i - 1][1]) / (CURVE[i][1] - CURVE[i - 1][1]);
				return (float) (CURVE[i - 1][0] + t * (CURVE[i][0] - CURVE[i - 1][0]));
			}
		}
		return MAX;
	}

	/** The loudest movement noise this player made lately (bars; it fades over about a second). */
	public static float movementPeak(ServerPlayer p) {
		State s = STATES.get(p.getUUID());
		return s == null ? 0.0F : s.peak;
	}

	private static void tick(MinecraftServer server) {
		STATES.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			State s = STATES.computeIfAbsent(p.getUUID(), id -> new State());
			Vec3 now = p.position();
			double speed = s.last == null ? 0.0 : now.subtract(s.last).horizontalDistance();
			double dy = s.last == null ? 0.0 : now.y - s.last.y;
			s.last = now;
			boolean onGround = p.onGround();
			if (s.wasOnGround && !onGround && dy > 0.05 && !p.isInWater()) {
				s.jumpTicks = JUMP_TICKS;
				s.runJump = p.isSprinting();
			} else if (s.jumpTicks > 0) {
				s.jumpTicks--;
			}
			s.wasOnGround = onGround;
			float bars = p.isSpectator() || p.getAbilities().flying ? 0.0F
					: movement(p.isCrouching(), p.isSprinting(), speed, s.jumpTicks, s.runJump, 0.5F);
			s.peak = Math.max(bars, s.peak - 0.4F);
		}
	}
}
