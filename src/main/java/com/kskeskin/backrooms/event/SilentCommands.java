package com.kskeskin.backrooms.event;

import net.minecraft.server.MinecraftServer;

/** Runs vanilla commands silently as the server (used for effects, sounds and kills). */
public final class SilentCommands {
	private SilentCommands() {
	}

	public static void run(MinecraftServer server, String command) {
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
	}
}
