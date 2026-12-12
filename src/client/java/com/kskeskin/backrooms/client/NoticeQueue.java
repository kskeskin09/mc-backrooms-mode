package com.kskeskin.backrooms.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import com.kskeskin.backrooms.client.mixin.HudAccessor;
import com.kskeskin.backrooms.net.NoticePayload;

/**
 * Notes above the hotbar (the vanilla action bar), one after another. While another note is waiting, the one on
 * screen runs out twice as fast; then the next one comes in with the normal animation and, if nothing waits behind
 * it, stays for its normal time. Notes of the same channel (the x/n counter) update in place instead of queuing.
 */
public final class NoticeQueue {
	private record Note(Component text, String channel) {
	}

	private static final Deque<Note> QUEUE = new ArrayDeque<>();
	/** The note currently shown by us; null when the action bar is free (or showing something of vanilla's). */
	private static Note current;

	private NoticeQueue() {
	}

	public static void receive(NoticePayload payload) {
		Minecraft client = Minecraft.getInstance();
		String channel = payload.channel();
		if (payload.clear()) {
			QUEUE.removeIf(n -> !channel.isEmpty() && n.channel().equals(channel));
			if (current != null && !channel.isEmpty() && current.channel().equals(channel)) {
				HudAccessor gui = (HudAccessor) client.gui.hud;
				gui.backrooms$setOverlayMessageTime(Math.min(gui.backrooms$getOverlayMessageTime(), 20)); // fade out
			}
			return;
		}
		Note note = new Note(payload.text(), channel);
		if (current != null && time(client) > 0 && same(current, note)) {
			// same note again, or the counter changed: update in place; keep it up only while nothing waits
			current = note;
			if (QUEUE.isEmpty()) {
				client.gui.hud.setOverlayMessage(note.text(), false);
			} else {
				int left = time(client);
				client.gui.hud.setOverlayMessage(note.text(), false);
				((HudAccessor) client.gui.hud).backrooms$setOverlayMessageTime(left);
			}
			return;
		}
		for (Iterator<Note> it = QUEUE.iterator(); it.hasNext(); ) {
			Note queued = it.next();
			if (same(queued, note)) {
				if (!channel.isEmpty()) {
					// keep its place in the line, with the newest text
					Deque<Note> rebuilt = new ArrayDeque<>();
					for (Note n : QUEUE) rebuilt.add(n == queued ? note : n);
					QUEUE.clear();
					QUEUE.addAll(rebuilt);
				}
				return;
			}
		}
		if (current == null || time(client) <= 0) {
			show(client, note);
		} else {
			QUEUE.add(note);
		}
	}

	private static boolean same(Note a, Note b) {
		if (!a.channel().isEmpty()) return a.channel().equals(b.channel());
		return b.channel().isEmpty() && a.text().equals(b.text());
	}

	private static int time(Minecraft client) {
		return ((HudAccessor) client.gui.hud).backrooms$getOverlayMessageTime();
	}

	private static void show(Minecraft client, Note note) {
		current = note;
		client.gui.hud.setOverlayMessage(note.text(), false);
	}

	public static void tick(Minecraft client) {
		if (client.player == null) {
			QUEUE.clear();
			current = null;
			return;
		}
		if (current == null) return;
		HudAccessor gui = (HudAccessor) client.gui.hud;
		int time = gui.backrooms$getOverlayMessageTime();
		if (time > 0 && !QUEUE.isEmpty()) {
			// something is waiting: the rest of this note runs at double speed (vanilla takes one tick off, we another)
			time--;
			gui.backrooms$setOverlayMessageTime(time);
		}
		if (time <= 0) {
			current = null;
			Note next = QUEUE.poll();
			if (next != null) show(client, next);
		}
	}
}
