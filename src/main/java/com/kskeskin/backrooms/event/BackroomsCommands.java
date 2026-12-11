package com.kskeskin.backrooms.event;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

/**
 * /backrooms collapse  - start the reality collapse now (for testing)
 * /backrooms enter     - wake up in Level 0 right away
 * /backrooms release   - go back to the overworld and stop being bound to the Backrooms
 */
public final class BackroomsCommands {
	private BackroomsCommands() {
	}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
				Commands.literal("backrooms")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("collapse").executes(ctx -> {
							RealityCollapse.triggerNow(ctx.getSource().getServer());
							ctx.getSource().sendSuccess(() -> Component.literal("Reality is collapsing..."), true);
							return 1;
						}))
						.then(Commands.literal("enter").executes(ctx -> {
							ServerPlayer player = ctx.getSource().getPlayerOrException();
							Backrooms.sendToLevel0(ctx.getSource().getServer(), player);
							return 1;
						}))
						.then(Commands.literal("release").executes(ctx -> {
							ServerPlayer player = ctx.getSource().getPlayerOrException();
							Backrooms.release(ctx.getSource().getServer(), player);
							return 1;
						}))
		));
	}
}
