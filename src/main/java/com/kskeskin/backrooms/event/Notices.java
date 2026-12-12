package com.kskeskin.backrooms.event;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import com.kskeskin.backrooms.net.NoticePayload;

/**
 * Short notes above the hotbar, for every level. The client shows them one after another: while another note is
 * waiting, the one on screen runs out twice as fast (see the client's NoticeQueue).
 */
public final class Notices {
	public static final String COUNTER = "counter";

	private Notices() {
	}

	public static void send(ServerPlayer player, Component text) {
		send(player, text, "");
	}

	public static void send(ServerPlayer player, Component text, String channel) {
		if (ServerPlayNetworking.canSend(player, NoticePayload.TYPE)) {
			ServerPlayNetworking.send(player, new NoticePayload(text, channel, false));
		} else {
			player.sendOverlayMessage(text);
		}
	}

	public static void translated(ServerPlayer player, String key, Object... args) {
		send(player, Component.translatable(key, args));
	}

	/** The x/n counter (replaces the previous counter in place). */
	public static void counter(ServerPlayer player, int inside, int total) {
		send(player, Component.literal(inside + "/" + total), COUNTER);
	}

	public static void clearCounter(ServerPlayer player) {
		if (ServerPlayNetworking.canSend(player, NoticePayload.TYPE)) {
			ServerPlayNetworking.send(player, new NoticePayload(Component.empty(), COUNTER, true));
		}
	}
}
