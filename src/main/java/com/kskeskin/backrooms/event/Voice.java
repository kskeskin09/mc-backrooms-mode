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
		LAST_TALK.put(speaker.getUUID(), speaker.level().getGameTime());
		Float s = speaker.getAttached(ModAttachments.SANITY);
		boolean backrooms = Backrooms.isInBackrooms(speaker);
		VoiceDownPayload down = new VoiceDownPayload(speaker.getId(), s == null ? 20.0F : s, backrooms, audio);
		for (ServerPlayer p : ((ServerLevel) speaker.level()).players()) {
			if (p == speaker || p.distanceToSqr(speaker) > RANGE * RANGE) continue;
			if (ServerPlayNetworking.canSend(p, VoiceDownPayload.TYPE)) ServerPlayNetworking.send(p, down);
		}
	}
}
