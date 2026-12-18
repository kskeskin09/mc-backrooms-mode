package com.kskeskin.backrooms.event;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import com.kskeskin.backrooms.ModAttachments;
import com.kskeskin.backrooms.net.VoiceDownPayload;
import com.kskeskin.backrooms.net.VoiceUpPayload;

/**
 * Proximity voice chat (Kerem): the server only passes a player's voice on to the players near them in the same
 * world, with their sanity (the listener's client fades it with distance and garbles it when the speaker's sanity is
 * low). The dead can't speak: whatever a dead (or spectating) player sends is dropped; their own client also turns
 * the microphone off.
 */
public final class Voice {
	/** Blocks: farther than this nobody hears you (the client fades it out before). */
	public static final double RANGE = 48.0;
	/** When each player last spoke (game time), for creatures that hear (the Watchman). */
	public static final java.util.Map<java.util.UUID, Long> LAST_TALK = new java.util.concurrent.ConcurrentHashMap<>();

	/** How far the loudest bit of each player's speech carries for creatures (blocks), see {@link #hearRange}. */
	private static final java.util.Map<java.util.UUID, Float> LOUDNESS = new java.util.concurrent.ConcurrentHashMap<>();
	/** Kerem (2026-12-18): a whisper is heard 4 blocks away, loud talk/shouting 20. */
	public static final float HEAR_QUIET = 4.0F, HEAR_LOUD = 20.0F;
	/** Loudness (dBFS of a 20 ms frame) mapped onto that range; quieter than SILENT is just the mic hiss. */
	private static final double DB_SILENT = -52.0, DB_QUIET = -42.0, DB_LOUD = -12.0;

	/** How far a creature hears {@code p}'s voice right now (0 = not talking in the last {@code ticks}). */
	public static double hearRange(ServerPlayer p, int ticks) {
		if (!talking(p, ticks)) return 0.0;
		Float r = LOUDNESS.get(p.getUUID());
		return r == null ? 0.0 : r;
	}

	/** Did {@code p} speak within the last {@code ticks}? */
	public static boolean talking(ServerPlayer p, int ticks) {
		Long t = LAST_TALK.get(p.getUUID());
		return t != null && p.level().getGameTime() - t <= ticks;
	}

	private Voice() {
	}

	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(VoiceUpPayload.TYPE, (payload, context) -> relay(context.player(), payload.audio()));
	}

	private static void relay(ServerPlayer speaker, byte[] audio) {
		if (speaker == null || !speaker.isAlive() || speaker.isSpectator() || audio.length == 0 || audio.length > 4096) return;
		long now = speaker.level().getGameTime();
		float range = loudness(audio);
		Long prev = LAST_TALK.put(speaker.getUUID(), now);
		// keep the loudest frame of the last half second
		Float old = LOUDNESS.get(speaker.getUUID());
		if (prev == null || now - prev > 10 || old == null || range > old) LOUDNESS.put(speaker.getUUID(), range);
		Float s = speaker.getAttached(ModAttachments.SANITY);
		boolean backrooms = Backrooms.isInBackrooms(speaker);
		VoiceDownPayload down = new VoiceDownPayload(speaker.getId(), s == null ? 20.0F : s, backrooms, audio);
		for (ServerPlayer p : ((ServerLevel) speaker.level()).players()) {
			if (p == speaker || p.distanceToSqr(speaker) > RANGE * RANGE) continue;
			if (ServerPlayNetworking.canSend(p, VoiceDownPayload.TYPE)) ServerPlayNetworking.send(p, down);
		}
	}

	/** The mu-law frame's loudness turned into a hearing range for creatures (0 = silence). */
	public static float loudness(byte[] ulaw) {
		double sum = 0.0;
		for (byte b : ulaw) {
			double v = ulawDecode(b) / 32768.0;
			sum += v * v;
		}
		double db = 10.0 * Math.log10(sum / ulaw.length + 1e-12);
		if (db < DB_SILENT) return 0.0F;
		double t = Math.max(0.0, Math.min(1.0, (db - DB_QUIET) / (DB_LOUD - DB_QUIET)));
		return (float) (HEAR_QUIET + t * (HEAR_LOUD - HEAR_QUIET));
	}

	/** G.711 mu-law, as the client encodes it. */
	private static short ulawDecode(byte b) {
		int u = ~b & 0xFF;
		int sign = u & 0x80, exp = (u >> 4) & 0x07, mant = u & 0x0F;
		int s = ((mant << 3) + 0x84) << exp;
		s -= 0x84;
		return (short) (sign != 0 ? -s : s);
	}
}
