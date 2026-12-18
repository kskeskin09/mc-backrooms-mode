package com.kskeskin.backrooms.event;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import com.kskeskin.backrooms.ModAttachments;
import com.kskeskin.backrooms.world.MeetingPoint;

/**
 * The /backrooms command (op only), tidied up for Kerem (2026-12-18). Tab completes everything.
 * <pre>
 * /backrooms collapse                     start the reality collapse now
 * /backrooms goto &lt;0-7&gt;                    go to that level right now (0 = wake up in Level 0)
 * /backrooms exit                         stand in front of the nearest exit of this level
 * /backrooms leave                        back to the normal world, no longer bound to the Backrooms
 * /backrooms sanity &lt;0-100&gt; [players]     set sanity (percent)
 * /backrooms scare &lt;name&gt;                 an event everybody around sees (big, cabin_door, ghost_train)
 * /backrooms hallucination &lt;name&gt;         something only you see / hear
 * /backrooms debug ...                    checks for the CI smoke test (check, exitroom, exitpos, meeting, scares, scare)
 * </pre>
 */
public final class BackroomsCommands {
	private BackroomsCommands() {
	}

	private interface Action {
		int run(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx) throws CommandSyntaxException;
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
						.then(Commands.literal("goto").then(Commands.argument("level", IntegerArgumentType.integer(0, 7))
								.executes(ctx -> goTo(ctx.getSource().getServer(), ctx.getSource().getPlayerOrException(),
										IntegerArgumentType.getInteger(ctx, "level")))))
						.then(Commands.literal("exit").executes(ctx -> {
							if (ExitTeleport.teleport(ctx.getSource().getPlayerOrException())) return 1;
							ctx.getSource().sendFailure(Component.translatable("backrooms.exit.unavailable"));
							return 0;
						}))
						.then(Commands.literal("leave").executes(ctx -> {
							ServerPlayer player = ctx.getSource().getPlayerOrException();
							player.removeAttached(com.kskeskin.backrooms.ModAttachments.LEVEL0_SPAWN);
							player.removeAttached(com.kskeskin.backrooms.ModAttachments.LEVEL0_SPAWN_YAW);
							Backrooms.release(ctx.getSource().getServer(), player);
							return 1;
						}))
						// Kerem: set sanity to a percentage (it keeps changing as usual afterwards)
						.then(Commands.literal("sanity").then(Commands.argument("percent", IntegerArgumentType.integer(0, 100))
								.executes(ctx -> setSanity(ctx.getSource(), java.util.List.of(ctx.getSource().getPlayerOrException()),
										IntegerArgumentType.getInteger(ctx, "percent")))
								.then(Commands.argument("targets", net.minecraft.commands.arguments.EntityArgument.players())
										.executes(ctx -> setSanity(ctx.getSource(), net.minecraft.commands.arguments.EntityArgument.getPlayers(ctx, "targets"),
												IntegerArgumentType.getInteger(ctx, "percent"))))))
						.then(scareCommand())
						.then(hallucinationCommand())
						.then(debugCommand())
		));
	}

	/** Straight to a level, as if its entrance had just been used (testing). */
	private static int goTo(net.minecraft.server.MinecraftServer server, ServerPlayer player, int level) {
		switch (level) {
			case 0 -> {
				var spots = Backrooms.gatherSpots(server, java.util.List.of(player));
				Backrooms.sendToLevel0(server, player, spots.isEmpty() ? null : spots.get(0));
			}
			case 1 -> LevelTransition.forceStart(server, java.util.List.of(player));
			case 2 -> Level2.arrive(server, player);
			case 3 -> Level3.arrive(server, player);
			case 4 -> Level4.arrive(server, player);
			case 5 -> Level5.arrive(server, player);
			default -> {
				return Pools.arrive(server, player, level, -1) ? 1 : 0;
			}
		}
		return 1;
	}

	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> say(String name, Action action) {
		return Commands.literal(name).executes(action::run);
	}

	private static int reply(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx, String text) {
		ctx.getSource().sendSuccess(() -> Component.literal(text), false);
		return 1;
	}

	/** Checks for the CI smoke test (they print L0_..L7_ / SCARES_ lines). */
	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> debugCommand() {
		return Commands.literal("debug")
				.then(Commands.literal("check").then(Commands.argument("level", IntegerArgumentType.integer(0, 7)).executes(ctx -> {
					var server = ctx.getSource().getServer();
					int n = IntegerArgumentType.getInteger(ctx, "level");
					return reply(ctx, switch (n) {
						case 0, 1 -> LevelDebug.report(server);
						case 2 -> Level2.report(server);
						case 3 -> Level3.report(server);
						case 4 -> Level4.report(server);
						case 5 -> Level5.report(server);
						default -> Pools.report(server, n);
					});
				})))
				.then(Commands.literal("exitroom").then(Commands.argument("level", IntegerArgumentType.integer(3, 5)).executes(ctx -> {
					var server = ctx.getSource().getServer();
					int n = IntegerArgumentType.getInteger(ctx, "level");
					return reply(ctx, n == 3 ? Level3.exitReport(server) : n == 4 ? Level4.exitReport(server) : Level5.exitReport(server));
				})))
				.then(Commands.literal("exitpos").then(Commands.argument("level", IntegerArgumentType.integer(3, 5)).executes(ctx -> {
					int n = IntegerArgumentType.getInteger(ctx, "level");
					var d = n == 3 ? Level3.debugExit() : n == 4 ? Level4.debugExit() : Level5.debugExit();
					return reply(ctx, "L" + n + "_EXIT_AT " + (d == null ? "none" : d.getX() + " " + d.getZ()));
				})))
				.then(Commands.literal("meeting").then(Commands.argument("players", IntegerArgumentType.integer(1, 16)).executes(ctx -> {
					var server = ctx.getSource().getServer();
					int n = IntegerArgumentType.getInteger(ctx, "players");
					var spots = Backrooms.gatherSpots(server, n, n);
					var barrel = server.overworld().getAttached(ModAttachments.MEETING_BARREL);
					var level0 = server.getLevel(Backrooms.LEVEL_0);
					int items = barrel == null || level0 == null ? -1 : MeetingPoint.countItems(level0, barrel);
					return reply(ctx, "MEETING barrel=" + barrel + " spots=" + spots + " items=" + items);
				})))
				.then(say("scares", ctx -> reply(ctx, Scares.report(ctx.getSource().getServer()))))
				.then(Commands.literal("scare").then(Commands.argument("kind", IntegerArgumentType.integer(-1, 99)).executes(ctx -> {
					boolean ok = Scares.start(ctx.getSource().getServer(), ctx.getSource().getPlayerOrException(),
							IntegerArgumentType.getInteger(ctx, "kind"));
					return reply(ctx, ok ? "SCARE_OK" : "SCARE_NO_ROOM");
				})));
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
	/** Scares everybody around sees: the level's big event (chase / jumpscare), Level 6's banging cabin door, Level 5's ghost train. */
	private static final String[][] SCARES = {{"cabin_door", "70"}};

	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> scareCommand() {
		var root = Commands.literal("scare");
		root.then(Commands.literal("big").executes(ctx -> {
			String r = Scares.forceBig(ctx.getSource().getServer(), ctx.getSource().getPlayerOrException());
			ctx.getSource().sendSuccess(() -> Component.literal(r), false);
			return 1;
		}));
		root.then(say("ghost_train", ctx -> reply(ctx, Level5.debugTrain(ctx.getSource().getServer(), ctx.getSource().getPlayerOrException()))));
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
