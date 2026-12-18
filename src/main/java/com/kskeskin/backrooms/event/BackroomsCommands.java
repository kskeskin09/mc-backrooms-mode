package com.kskeskin.backrooms.event;

import com.mojang.brigadier.arguments.IntegerArgumentType;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import com.kskeskin.backrooms.ModAttachments;
import com.kskeskin.backrooms.world.MeetingPoint;

/**
 * /backrooms collapse  - start the reality collapse now (for testing)
 * /backrooms enter     - wake up in Level 0 right away
 * /backrooms level2    - go to Level 2 right away (testing)
 * /backrooms release   - go back to the overworld and stop being bound to the Backrooms
 */
public final class BackroomsCommands {
	private BackroomsCommands() {
	}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
				Commands.literal("backrooms")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("exit").executes(ctx -> {
							if (ExitTeleport.teleport(ctx.getSource().getPlayerOrException())) return 1;
							ctx.getSource().sendFailure(Component.translatable("backrooms.exit.unavailable"));
							return 0;
						}))
						// Kerem: start a scare by name (tab completes the names); "big" = the level's big event
						.then(scareCommand())
						.then(hallucinationCommand())
						// Kerem: set sanity to a percentage (it keeps changing as usual afterwards)
						.then(Commands.literal("sanity").then(Commands.argument("percent", IntegerArgumentType.integer(0, 100))
								.executes(ctx -> setSanity(ctx.getSource(), java.util.List.of(ctx.getSource().getPlayerOrException()),
										IntegerArgumentType.getInteger(ctx, "percent")))
								.then(Commands.argument("targets", net.minecraft.commands.arguments.EntityArgument.players())
										.executes(ctx -> setSanity(ctx.getSource(), net.minecraft.commands.arguments.EntityArgument.getPlayers(ctx, "targets"),
												IntegerArgumentType.getInteger(ctx, "percent"))))))
						.then(Commands.literal("collapse").executes(ctx -> {
							RealityCollapse.triggerNow(ctx.getSource().getServer());
							ctx.getSource().sendSuccess(() -> Component.literal("Reality is collapsing..."), true);
							return 1;
						}))
						.then(Commands.literal("enter").executes(ctx -> {
							ServerPlayer player = ctx.getSource().getPlayerOrException();
							var spots = Backrooms.gatherSpots(ctx.getSource().getServer(), java.util.List.of(player));
							Backrooms.sendToLevel0(ctx.getSource().getServer(), player, spots.isEmpty() ? null : spots.get(0));
							return 1;
						}))
						.then(Commands.literal("debug").then(Commands.literal("meeting")
								.then(Commands.argument("players", IntegerArgumentType.integer(1, 16)).executes(ctx -> {
									var server = ctx.getSource().getServer();
									int n = IntegerArgumentType.getInteger(ctx, "players");
									var spots = Backrooms.gatherSpots(server, n, n);
									var barrel = server.overworld().getAttached(ModAttachments.MEETING_BARREL);
									var level0 = server.getLevel(Backrooms.LEVEL_0);
									int items = barrel == null || level0 == null ? -1 : MeetingPoint.countItems(level0, barrel);
									ctx.getSource().sendSuccess(() -> Component.literal("MEETING barrel=" + barrel + " spots=" + spots + " items=" + items), false);
									return 1;
								}))))
						.then(Commands.literal("level1").executes(ctx -> {
							// testing: go through a white room right now
							ServerPlayer player = ctx.getSource().getPlayerOrException();
							LevelTransition.forceStart(ctx.getSource().getServer(), java.util.List.of(player));
							return 1;
						}))
						.then(Commands.literal("level2").executes(ctx -> {
							// testing: walk out of the Level 1 stairwell right now
							Level2.arrive(ctx.getSource().getServer(), ctx.getSource().getPlayerOrException());
							return 1;
						}))
						.then(Commands.literal("debug").then(Commands.literal("level2").executes(ctx -> {
							ctx.getSource().sendSuccess(() -> Component.literal(Level2.report(ctx.getSource().getServer())), false);
							return 1;
						})))
						.then(Commands.literal("level3").executes(ctx -> {
							// testing: walk out of the Level 2 exit right now
							Level3.arrive(ctx.getSource().getServer(), ctx.getSource().getPlayerOrException());
							return 1;
						}))
						.then(Commands.literal("debug").then(Commands.literal("level3").executes(ctx -> {
							ctx.getSource().sendSuccess(() -> Component.literal(Level3.report(ctx.getSource().getServer())), false);
							return 1;
						})))
						.then(Commands.literal("debug").then(Commands.literal("level3exit").executes(ctx -> {
							ctx.getSource().sendSuccess(() -> Component.literal(Level3.exitReport(ctx.getSource().getServer())), false);
							return 1;
						})))
						.then(Commands.literal("debug").then(Commands.literal("level3where").executes(ctx -> {
							var d = Level3.debugExit();
							ctx.getSource().sendSuccess(() -> Component.literal("L3_EXIT_AT " + (d == null ? "none" : d.getX() + " " + d.getZ())), false);
							return 1;
						})))
						.then(Commands.literal("level4").executes(ctx -> {
							// testing: walk out of the Level 3 STAFF door right now
							Level4.arrive(ctx.getSource().getServer(), ctx.getSource().getPlayerOrException());
							return 1;
						}))
						.then(Commands.literal("debug").then(Commands.literal("level4").executes(ctx -> {
							ctx.getSource().sendSuccess(() -> Component.literal(Level4.report(ctx.getSource().getServer())), false);
							return 1;
						})))
						.then(Commands.literal("debug").then(Commands.literal("level4exit").executes(ctx -> {
							ctx.getSource().sendSuccess(() -> Component.literal(Level4.exitReport(ctx.getSource().getServer())), false);
							return 1;
						})))
						.then(Commands.literal("debug").then(Commands.literal("level4where").executes(ctx -> {
							var d = Level4.debugExit();
							ctx.getSource().sendSuccess(() -> Component.literal("L4_EXIT_AT " + (d == null ? "none" : d.getX() + " " + d.getZ())), false);
							return 1;
						})))
						.then(Commands.literal("level5").executes(ctx -> {
							// testing: walk out of the Level 4 stairwell right now
							Level5.arrive(ctx.getSource().getServer(), ctx.getSource().getPlayerOrException());
							return 1;
						}))
						.then(Commands.literal("debug").then(Commands.literal("level5").executes(ctx -> {
							ctx.getSource().sendSuccess(() -> Component.literal(Level5.report(ctx.getSource().getServer())), false);
							return 1;
						})))
						.then(Commands.literal("debug").then(Commands.literal("level5exit").executes(ctx -> {
							ctx.getSource().sendSuccess(() -> Component.literal(Level5.exitReport(ctx.getSource().getServer())), false);
							return 1;
						})))
						.then(Commands.literal("debug").then(Commands.literal("level5where").executes(ctx -> {
							var d = Level5.debugExit();
							ctx.getSource().sendSuccess(() -> Component.literal("L5_EXIT_AT " + (d == null ? "none" : d.getX() + " " + d.getZ())), false);
							return 1;
						})))
						.then(Commands.literal("debug").then(Commands.literal("train").executes(ctx -> {
							String r = Level5.debugTrain(ctx.getSource().getServer(), ctx.getSource().getPlayerOrException());
							ctx.getSource().sendSuccess(() -> Component.literal(r), false);
							return 1;
						})))
						.then(Commands.literal("debug").then(Commands.literal("levels").executes(ctx -> {
							ctx.getSource().sendSuccess(() -> Component.literal(LevelDebug.report(ctx.getSource().getServer())), false);
							return 1;
						})))
						.then(Commands.literal("level7").executes(ctx ->
								Pools.arrive(ctx.getSource().getServer(), ctx.getSource().getPlayerOrException(), 7, -1) ? 1 : 0))
						.then(Commands.literal("debug").then(Commands.literal("level7").executes(ctx -> {
							ctx.getSource().sendSuccess(() -> Component.literal(Pools.report(ctx.getSource().getServer(), 7)), false);
							return 1;
						})))
						.then(Commands.literal("level8").executes(ctx ->
								Pools.arrive(ctx.getSource().getServer(), ctx.getSource().getPlayerOrException(), 8, -1) ? 1 : 0))
						.then(Commands.literal("debug").then(Commands.literal("level8").executes(ctx -> {
							ctx.getSource().sendSuccess(() -> Component.literal(Pools.report(ctx.getSource().getServer(), 8)), false);
							return 1;
						})))
						.then(Commands.literal("debug").then(Commands.literal("scares").executes(ctx -> {
							ctx.getSource().sendSuccess(() -> Component.literal(Scares.report(ctx.getSource().getServer())), false);
							return 1;
						})))
						.then(Commands.literal("debug").then(Commands.literal("scare")
								.then(Commands.literal("big").executes(ctx -> {
									String r = Scares.forceBig(ctx.getSource().getServer(), ctx.getSource().getPlayerOrException());
									ctx.getSource().sendSuccess(() -> Component.literal(r), false);
									return 1;
								}))
								.then(Commands.argument("kind", IntegerArgumentType.integer(-1, 99)).executes(ctx -> {
									boolean ok = Scares.start(ctx.getSource().getServer(), ctx.getSource().getPlayerOrException(),
											IntegerArgumentType.getInteger(ctx, "kind"));
									ctx.getSource().sendSuccess(() -> Component.literal(ok ? "SCARE_OK" : "SCARE_NO_ROOM"), false);
									return 1;
								}))))
						.then(Commands.literal("release").executes(ctx -> {
							ServerPlayer player = ctx.getSource().getPlayerOrException();
							player.removeAttached(com.kskeskin.backrooms.ModAttachments.LEVEL0_SPAWN);
							player.removeAttached(com.kskeskin.backrooms.ModAttachments.LEVEL0_SPAWN_YAW);
							Backrooms.release(ctx.getSource().getServer(), player);
							return 1;
						}))
		));
	}

	private static int setSanity(net.minecraft.commands.CommandSourceStack source, java.util.Collection<ServerPlayer> players, int percent) {
		for (ServerPlayer p : players) p.setAttached(com.kskeskin.backrooms.ModAttachments.SANITY, 20.0F * percent / 100.0F);
		source.sendSuccess(() -> Component.translatable("backrooms.sanity.set", players.size(), percent), true);
		return players.size();
	}

	/** Hallucinations: only the player who runs the command sees / hears them (see scare.Scare). */
	private static final String[][] HALLUCINATIONS = {
			{"jumpscare", "0"}, {"figure", "1"}, {"steps_behind", "2"}, {"fake_exit_note", "-1"},
			{"dark_corridor", "10"}, {"corridor_figure", "11"}, {"wall_knock", "12"},
			{"car_alarm", "20"}, {"roof_figure", "30"}, {"window_face", "31"}, {"writing", "40"},
			{"bench_figure", "50"}, {"lamp_glare", "61"}, {"rumble", "62"},
			{"light_row", "71"}, {"mirror", "72"}, {"stains", "80"}, {"bubbles", "81"}};
	/** Scares everybody around sees: the level's big event (chase / jumpscare) and Level 7's banging cabin door. */
	private static final String[][] SCARES = {{"cabin_door", "70"}};

	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> scareCommand() {
		var root = Commands.literal("scare");
		root.then(Commands.literal("big").executes(ctx -> {
			String r = Scares.forceBig(ctx.getSource().getServer(), ctx.getSource().getPlayerOrException());
			ctx.getSource().sendSuccess(() -> Component.literal(r), false);
			return 1;
		}));
		return named(root, SCARES);
	}

	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> hallucinationCommand() {
		return named(Commands.literal("hallucination"), HALLUCINATIONS);
	}

	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> named(
			com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> root, String[][] names) {
		for (String[] sc : names) {
			int kind = Integer.parseInt(sc[1]);
			root.then(Commands.literal(sc[0]).executes(ctx -> {
				boolean ok = Scares.start(ctx.getSource().getServer(), ctx.getSource().getPlayerOrException(), kind);
				ctx.getSource().sendSuccess(() -> Component.literal(ok ? "SCARE_OK " + sc[0] : "SCARE_NO_ROOM " + sc[0]), false);
				return ok ? 1 : 0;
			}));
		}
		return root;
	}
}
