package com.kskeskin.backrooms.event;

import net.minecraft.server.MinecraftServer;

/** Runs vanilla commands silently as the server (used for effects, sounds and kills). */
final class SilentCommands {
	private SilentCommands() {
	}

	static void run(MinecraftServer server, String command) {
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
	}
}
