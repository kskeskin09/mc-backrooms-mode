package com.kskeskin.backrooms.event;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;

/**
 * How much noise a player makes, on a 0..15 scale (Kerem 2026-12-18): the same number drives the noise meter in the
 * top-right corner of the screen and how far creatures (the Watchman) hear you.
 * <ul>
 *   <li>sneaking 1-2, walking 3-4, running 7-8, a jump 6-7, a running jump 10-11 (it wavers between the two);</li>
 *   <li>voice chat by loudness: a whisper is heard 4 blocks away, loud talk 20 (Kerem: "4 to 20");</li>
 *   <li>other noises: a door / trapdoor / gate / button / lever 5, landing from a fall 3..10 by height, getting hurt
 *       6, swimming 4-5.</li>
 * </ul>
 * Kerem: sounds don't simply add up, they stack like in games: they are layered like loudness (decibels), so two
 * equally loud sounds are a bit louder than one ({@link #layer}), a quiet one under a loud one changes almost nothing.
 * Server and client each run a {@link Tracker} (the client for its own meter, the server for the creatures).
 */
public final class Noise {
	public static final int MAX = 15;
	/** Ticks a jump stays loud after take-off. */
	public static final int JUMP_TICKS = 12;
	/** One bar = this many dB when layering sounds (two equal sounds = +3 dB = +1.5 bars). */
	private static final double DB_PER_BAR = 2.0;

	/** Bars -> blocks a creature hears it from. Sneak 1.5 -> 4, walk 3.5 -> 10, run 7.5 -> 18 (Kerem), then on. */
	private static final double[][] CURVE = {{0, 0}, {1.5, 4}, {3.5, 10}, {7.5, 18}, {15, 30}};

	private static final Map<UUID, Tracker> SERVER = new HashMap<>();
	/** Short noises (doors) the client side found for its own player; read by the client meter. */
	public static volatile float clientPulse;
	public static volatile long clientPulseAt;

	private Noise() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Noise::tick);
		Identifier early = com.kskeskin.backrooms.BackroomsMod.id("noise");
		UseBlockCallback.EVENT.addPhaseOrdering(early, Event.DEFAULT_PHASE);
		UseBlockCallback.EVENT.register(early, (player, level, hand, hit) -> {
			if (!Backrooms.isBackrooms(level.dimension())) return InteractionResult.PASS;
			Block b = level.getBlockState(hit.getBlockPos()).getBlock();
			if (b instanceof DoorBlock || b instanceof TrapDoorBlock || b instanceof FenceGateBlock
					|| b instanceof ButtonBlock || b instanceof LeverBlock) {
				if (level.isClientSide()) {
					clientPulse = 5.0F;
					clientPulseAt = System.currentTimeMillis();
				} else if (player instanceof ServerPlayer sp) {
					SERVER.computeIfAbsent(sp.getUUID(), id -> new Tracker()).pulse(5.0F, 10);
				}
			}
			return InteractionResult.PASS;
		});
	}

	/** Layers sounds given in bars (0 = none) like loudness: never less than the loudest, never their plain sum. */
	public static float layer(float... bars) {
		double sum = 0.0;
		float max = 0.0F;
		for (float b : bars) {
			if (b <= 0.0F) continue;
			sum += Math.pow(10.0, b * DB_PER_BAR / 10.0);
			max = Math.max(max, b);
		}
		if (sum == 0.0) return 0.0F;
		return (float) Math.min(MAX, Math.max(max, 10.0 / DB_PER_BAR * Math.log10(sum)));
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
		if (blocks <= 0.0) return 0.0F;
		for (int i = 1; i < CURVE.length; i++) {
			if (blocks <= CURVE[i][1]) {
				double t = (blocks - CURVE[i - 1][1]) / (CURVE[i][1] - CURVE[i - 1][1]);
				return (float) (CURVE[i - 1][0] + t * (CURVE[i][0] - CURVE[i - 1][0]));
			}
		}
		return MAX;
	}

	/** The noise this player made lately, all sounds layered (bars; it fades over about a second). */
	public static float peak(ServerPlayer p) {
		Tracker t = SERVER.get(p.getUUID());
		return t == null ? 0.0F : t.peak;
	}

	private static void tick(MinecraftServer server) {
		SERVER.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			Tracker t = SERVER.computeIfAbsent(p.getUUID(), id -> new Tracker());
			float voice = Voice.talking(p, 10) ? bars(Voice.hearRange(p, 10)) : 0.0F;
			t.tick(p, 0.5F, voice);
		}
	}

	/** One player's noise, tick by tick (the same code on both sides). */
	public static final class Tracker {
		private double lastX, lastY, lastZ;
		private boolean started;
		private boolean wasOnGround = true;
		private double lastFall;
		private int lastHurt;
		private int jumpTicks;
		private boolean runJump;
		private float pulse;
		private int pulseTicks;
		/** All sounds layered this tick, and the slowly falling peak. */
		public float now, peak;

		public void pulse(float bars, int ticks) {
			pulse = pulseTicks > 0 ? layer(pulse, bars) : bars;
			pulseTicks = Math.max(pulseTicks, ticks);
		}

		/** {@code wobble} 0..1 picks the lower/higher of each pair; {@code voice} in bars (0 = silent). */
		public void tick(Player p, float wobble, float voice) {
			double dx = started ? p.getX() - lastX : 0.0, dy = started ? p.getY() - lastY : 0.0, dz = started ? p.getZ() - lastZ : 0.0;
			lastX = p.getX();
			lastY = p.getY();
			lastZ = p.getZ();
			started = true;
			double speed = Math.sqrt(dx * dx + dz * dz);
			boolean onGround = p.onGround();
			boolean water = p.isInWater();
			if (wasOnGround && !onGround && dy > 0.05 && !water) {
				jumpTicks = JUMP_TICKS;
				runJump = p.isSprinting();
			} else if (jumpTicks > 0) {
				jumpTicks--;
			}
			// landing from a fall: louder the higher (a plain jump's landing is part of the jump)
			if (!wasOnGround && onGround && lastFall > 1.5 && !water) pulse((float) Math.min(10.0, 2.0 + lastFall * 0.8), 8);
			if (p.hurtTime > lastHurt) pulse(6.0F, 10);
			lastHurt = p.hurtTime;
			lastFall = p.fallDistance;
			wasOnGround = onGround;
			if (pulseTicks > 0 && --pulseTicks == 0) pulse = 0.0F;

			float move;
			if (p.isSpectator() || p.getAbilities().flying) move = 0.0F;
			else if (jumpTicks > 0) move = (runJump ? 10 : 6) + wobble;
			else if (speed < 0.02) move = 0.0F;
			else if (water) move = 4 + wobble;
			else if (p.isCrouching()) move = 1 + wobble;
			else if (p.isSprinting()) move = 7 + wobble;
			else move = 3 + wobble;
			now = layer(move, voice, pulse);
			peak = Math.max(now, peak - 0.4F);
		}
	}
}
