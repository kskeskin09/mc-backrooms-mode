package com.kskeskin.backrooms.event;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import com.kskeskin.backrooms.ModAttachments;
import com.kskeskin.backrooms.world.MeetingPoint;

/**
 * The /backrooms command (op only), by level (Kerem 2026-12-18). Tab completes everything; each level only offers
 * the events that exist there.
 * <pre>
 * /backrooms collapse                            start the reality collapse now
 * /backrooms release                             back to the normal world, no longer bound to the Backrooms
 * /backrooms sanity &lt;0-100&gt; [players]            set sanity (percent)
 * /backrooms level&lt;N&gt; enter                      go to Level N right now (0 = wake up in Level 0)
 * /backrooms level&lt;N&gt; exit                       stand in front of the nearest exit (you must be in Level N)
 * /backrooms level&lt;N&gt; scare &lt;name&gt;               an event everybody around sees (big = the level's big event)
 * /backrooms level&lt;N&gt; hallucination &lt;name&gt;       something only one player sees / hears
 * /backrooms debug ...                           checks for the CI smoke test
 * </pre>
 * scare / hallucination only work while somebody plays that level ("Level N is not active" otherwise; the level is
 * never generated just for the command). They happen to you if you are there, else to somebody who is.
 */
public final class BackroomsCommands {
	private BackroomsCommands() {
	}

	private interface Action {
		int run(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx) throws CommandSyntaxException;
	}

	/** Something that happens to one player of the level; true if it could. */
	private interface Event {
		boolean start(net.minecraft.server.MinecraftServer server, ServerPlayer p);
	}

	private static final String[] COMMON_HALLUCINATIONS = {"jumpscare", "figure", "steps_behind", "fake_exit_note"};
	/** Hallucinations of each level (besides the common ones). */
	private static final String[][] LEVEL_HALLUCINATIONS = {
			{"dark_corridor", "corridor_figure", "wall_knock"},
			{"car_alarm"},
			{"roof_figure", "window_face"},
			{"writing"},
			{"bench_figure"},
			{"lamp_glare", "rumble"},
			{"light_row", "mirror"},
			{"stains", "bubbles", "mirror"}};
	private static final java.util.Map<String, Integer> KINDS = java.util.Map.ofEntries(
			java.util.Map.entry("jumpscare", 0), java.util.Map.entry("figure", 1), java.util.Map.entry("steps_behind", 2),
			java.util.Map.entry("fake_exit_note", -1), java.util.Map.entry("dark_corridor", 10), java.util.Map.entry("corridor_figure", 11),
			java.util.Map.entry("wall_knock", 12), java.util.Map.entry("car_alarm", 20), java.util.Map.entry("roof_figure", 30),
			java.util.Map.entry("window_face", 31), java.util.Map.entry("writing", 40), java.util.Map.entry("bench_figure", 50),
			java.util.Map.entry("lamp_glare", 61), java.util.Map.entry("rumble", 62), java.util.Map.entry("light_row", 71),
			java.util.Map.entry("mirror", 72), java.util.Map.entry("stains", 80), java.util.Map.entry("bubbles", 81));

	/** Events everybody around sees, per level ("big" is in every level). */
	private static java.util.Map<String, Event> scares(int level) {
		java.util.Map<String, Event> m = new java.util.LinkedHashMap<>();
		m.put("big", (server, p) -> Scares.forceBig(server, p).endsWith("_OK"));
		switch (level) {
			case 1 -> m.put("watchman", (server, p) -> Scares.spawnWatchman((ServerLevel) p.level(), p));
			case 4 -> m.put("train", Scares::announceTrain);
			case 5 -> {
				m.put("runner", (server, p) -> Scares.spawnRunner((ServerLevel) p.level(), p));
				m.put("ghost_train", (server, p) -> !Level5.debugTrain(server, p).contains("NO"));
			}
			case 6 -> m.put("cabin_door", (server, p) -> Scares.start(server, p, 70));
			case 7 -> m.put("hand", (server, p) -> Scares.hand((ServerLevel) p.level(), p));
			default -> {
			}
		}
		return m;
	}

	private static net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension(int level) {
		return switch (level) {
			case 0 -> Backrooms.LEVEL_0;
			case 1 -> Backrooms.LEVEL_1;
			case 2 -> Backrooms.LEVEL_2;
			case 3 -> Backrooms.LEVEL_3;
			case 4 -> Backrooms.LEVEL_4;
			case 5 -> Backrooms.LEVEL_5;
			case 6 -> Backrooms.LEVEL_6;
			default -> Backrooms.LEVEL_7;
		};
	}

	/** You, if you play that level; otherwise somebody who does; null if nobody does (the level is not active). */
	private static ServerPlayer playerIn(net.minecraft.commands.CommandSourceStack source, int level) {
		ServerLevel l = source.getServer().getLevel(dimension(level));
		if (l == null) return null;
		java.util.List<ServerPlayer> in = new java.util.ArrayList<>();
		for (ServerPlayer p : l.players()) if (p.isAlive() && !p.isSpectator()) in.add(p);
		if (in.isEmpty()) return null;
		if (source.getEntity() instanceof ServerPlayer me && in.contains(me)) return me;
		return in.get(new java.util.Random().nextInt(in.size()));
	}

	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> levelCommand(int n) {
		var root = Commands.literal("level" + n);
		root.then(Commands.literal("enter").executes(ctx -> goTo(ctx.getSource().getServer(), ctx.getSource().getPlayerOrException(), n)));
		root.then(Commands.literal("exit").executes(ctx -> {
			ServerPlayer me = ctx.getSource().getPlayerOrException();
			if (me.level().dimension() != dimension(n)) {
				ctx.getSource().sendFailure(Component.literal("You are not in Level " + n + " (use /backrooms level" + n + " enter)"));
				return 0;
			}
			if (ExitTeleport.teleport(me)) return 1;
			ctx.getSource().sendFailure(Component.translatable("backrooms.exit.unavailable"));
			return 0;
		}));
		var scare = Commands.literal("scare");
		scares(n).forEach((name, event) -> scare.then(Commands.literal(name).executes(ctx -> run(ctx, n, name, event))));
		root.then(scare);
		var hall = Commands.literal("hallucination");
		java.util.List<String> names = new java.util.ArrayList<>(java.util.List.of(COMMON_HALLUCINATIONS));
		names.addAll(java.util.List.of(LEVEL_HALLUCINATIONS[n]));
		for (String name : names) {
			int kind = KINDS.get(name);
			hall.then(Commands.literal(name).executes(ctx -> run(ctx, n, name, (server, p) -> Scares.start(server, p, kind))));
		}
		root.then(hall);
		return root;
	}

	private static int run(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx, int n, String name, Event event) {
		ServerPlayer p = playerIn(ctx.getSource(), n);
		if (p == null) {
			ctx.getSource().sendFailure(Component.literal("Level " + n + " is not active"));
			return 0;
		}
		boolean ok = event.start(ctx.getSource().getServer(), p);
		if (ok) ctx.getSource().sendSuccess(() -> Component.literal(name + " -> " + p.getName().getString()), false);
		else ctx.getSource().sendFailure(Component.literal(name + ": not possible right now (no room / wrong spot)"));
		return ok ? 1 : 0;
	}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			var root = Commands.literal("backrooms")
					.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
					.then(Commands.literal("collapse").executes(ctx -> {
						RealityCollapse.triggerNow(ctx.getSource().getServer());
						ctx.getSource().sendSuccess(() -> Component.literal("Reality is collapsing..."), true);
						return 1;
					}))
					.then(Commands.literal("release").executes(ctx -> {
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
					.then(debugCommand());
			for (int n = 0; n <= 7; n++) root.then(levelCommand(n));
			dispatcher.register(root);
		});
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
}
