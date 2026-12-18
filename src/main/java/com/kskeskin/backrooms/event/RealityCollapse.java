package com.kskeskin.backrooms.event;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.world.damagesource.DamageTypes;
import com.kskeskin.backrooms.net.BlackoutPayload;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import com.kskeskin.backrooms.block.ExitDoorBlock;
import com.kskeskin.backrooms.block.FireDoorBlock;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.ModAttachments;
import com.kskeskin.backrooms.net.GlitchPayload;
import com.kskeskin.backrooms.world.LayoutHolder;
import com.kskeskin.backrooms.world.MeetingPoint;

/**
 * The "reality collapse" event: 2-5 minutes into a new world, reality cracks.
 * <ul>
 *   <li>The world shakes and the screen glitches (client side, see GlitchPayload).</li>
 *   <li>Blocks around every player vanish one by one, faster and faster.</li>
 *   <li>Noclip glitches: players are suddenly pushed into the blocks below them and snapped back.</li>
 *   <li>Finally the ground under everyone cracks open at the same moment and they fall into the void.</li>
 * </ul>
 * Everyone dies and wakes up in Level 0. Players who join later get their own short collapse.
 */
public final class RealityCollapse {
	public static final int MIN_DELAY = 2 * 60 * 20;
	public static final int MAX_DELAY = 5 * 60 * 20;

	/** Length of the shaking/vanishing phase before the fall. */
	static final int DURATION = 240;
	/** Safety net: after the fall, anyone still not across is taken across. */
	static final int FALL_TIMEOUT = 400;
	private static final int[] NOCLIP_TICKS = {67, 120, 167, 207};
	/** In the void, health drains slowly; at this many health points (4 hearts) the screen goes black. */
	private static final float BLACKOUT_HEALTH = 8.0F;
	/** Ticks of black screen before waking up in Level 0. */
	private static final int BLACKOUT_TICKS = 30;

	private static final Random RANDOM = new Random();
	private static final List<Collapse> ACTIVE = new ArrayList<>();
	/** Players (late joiners) waiting for their own collapse: uuid -> ticks left. */
	private static final Map<UUID, Integer> LATE = new HashMap<>();
	/** Respawned players who are not in Level 0 yet: uuid -> ticks left to keep trying. */
	private static final Map<UUID, Integer> PENDING_TELEPORT = new HashMap<>();
	/** Last dimension each player was seen in, to notice arrivals in a new level. */
	private static final Map<UUID, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>> LAST_DIMENSION = new HashMap<>();
	/** uuid -> server tick until which fall damage is ignored (just arrived in a level; the fall that got them there doesn't count). */
	private static final Map<UUID, Integer> NO_FALL_UNTIL = new HashMap<>();
	private static final int ARRIVAL_FALL_GRACE = 100;
	/** Where each player of a collapse wakes up (near the shared meeting room). */
	private static final Map<UUID, MeetingPoint.Spot> ASSIGNED_SPOT = new HashMap<>();

	private RealityCollapse() {
	}

	/** Inventories of players who died in the Backrooms, until they respawn (slot -> stack). */
	private static final Map<UUID, List<net.minecraft.world.item.ItemStack>> STASH = new HashMap<>();

	private static void stash(ServerPlayer p) {
		net.minecraft.world.entity.player.Inventory inv = p.getInventory();
		List<net.minecraft.world.item.ItemStack> items = new java.util.ArrayList<>();
		for (int i = 0; i < inv.getContainerSize(); i++) items.add(inv.getItem(i).copy());
		STASH.put(p.getUUID(), items);
		inv.clearContent();
	}

	private static boolean unstash(ServerPlayer p) {
		List<net.minecraft.world.item.ItemStack> items = STASH.remove(p.getUUID());
		if (items == null) return false;
		net.minecraft.world.entity.player.Inventory inv = p.getInventory();
		for (int i = 0; i < items.size() && i < inv.getContainerSize(); i++) if (!items.get(i).isEmpty()) inv.setItem(i, items.get(i));
		p.inventoryMenu.slotsChanged(inv);
		p.containerMenu.broadcastChanges();
		return true;
	}

	public static void init() {
		ServerLevelEvents.LOAD.register((server, level) -> {
			if (level.dimension() == Backrooms.LEVEL_0) LayoutHolder.setSeed(level.getSeed());
			if (level.dimension() == Backrooms.LEVEL_1) LayoutHolder.setLevel1Seed(level.getSeed());
			if (level.dimension() == Backrooms.LEVEL_2) LayoutHolder.setLevel2Seed(level.getSeed());
			if (level.dimension() == Backrooms.LEVEL_3) LayoutHolder.setLevel3Seed(level.getSeed());
			if (level.dimension() == Backrooms.LEVEL_4) LayoutHolder.setLevel4Seed(level.getSeed());
			if (level.dimension() == Backrooms.LEVEL_5) LayoutHolder.setLevel5Seed(level.getSeed());
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			ACTIVE.clear();
			LATE.clear();
			PENDING_TELEPORT.clear();
			ASSIGNED_SPOT.clear();
			LAST_DIMENSION.clear();
			NO_FALL_UNTIL.clear();
		});
		ServerTickEvents.END_SERVER_TICK.register(RealityCollapse::tick);
		ServerTickEvents.END_SERVER_TICK.register(FlickerDriver::tick);
		// During the collapse the void hurts slowly (see Collapse.drain) instead of the vanilla 4 per hit.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (!(entity instanceof ServerPlayer player) || !Backrooms.isBound(player)) return true;
			if (!Backrooms.isInBackrooms(player) && source.is(DamageTypes.FELL_OUT_OF_WORLD)) return false;
			// arriving in a level (after the void fall of the collapse, or any teleport) never ends in a fall death
			if (source.is(DamageTypes.FALL) && Backrooms.isInBackrooms(player)) {
				Integer until = NO_FALL_UNTIL.get(player.getUUID());
				MinecraftServer server = player.level().getServer();
				if (until != null && server != null && server.getTickCount() <= until) {
					player.resetFallDistance();
					return false;
				}
			}
			return true;
		});
		// Nothing in the Backrooms can even be hit/mined (no break animation, no client-side ghost break),
		// survival and creative alike. Everything is unbreakable unless stated otherwise.
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
				Backrooms.isBackrooms(level.dimension()) ? InteractionResult.FAIL : InteractionResult.PASS);
		// Any (vanilla) door in the Backrooms is locked too; the exit doors handle themselves.
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.dimension() == Backrooms.LEVEL_2) return Level2.useBlock(player, level, hit);
			Block block = level.getBlockState(hit.getBlockPos()).getBlock();
			if (level.dimension() == Backrooms.LEVEL_6 || level.dimension() == Backrooms.LEVEL_7) {
				if (level instanceof ServerLevel pool && Pools.closing(pool, hit.getBlockPos())) return InteractionResult.FAIL;
				if (block instanceof DoorBlock) return InteractionResult.PASS;
				InteractionResult torch = com.kskeskin.backrooms.flashlight.Flashlight.useInsteadOfBlock(player);
				return torch != null ? torch : InteractionResult.FAIL;
			}
			// Level 4: nothing to use at the station (the rails are anvils!); the fire / STAFF doors handle themselves
			if ((level.dimension() == Backrooms.LEVEL_4 || level.dimension() == Backrooms.LEVEL_5) && !(block instanceof DoorBlock)
					&& !(block instanceof com.kskeskin.backrooms.block.KeypadBlock)) {
				InteractionResult torch = com.kskeskin.backrooms.flashlight.Flashlight.useInsteadOfBlock(player);
				return torch != null ? torch : InteractionResult.FAIL;
			}
			if (!Backrooms.isBackrooms(level.dimension()) || !(block instanceof DoorBlock)
					|| block instanceof ExitDoorBlock || block instanceof FireDoorBlock) {
				return InteractionResult.PASS;
			}
			if (!level.isClientSide() && level.getServer() != null) {
				if (player instanceof ServerPlayer sp) Notices.translated(sp, "block.backrooms.exit_door.locked");
				SilentCommands.run(level.getServer(), "playsound minecraft:block.wooden_door.close block " + player.getStringUUID()
						+ " " + hit.getBlockPos().getX() + " " + hit.getBlockPos().getY() + " " + hit.getBlockPos().getZ() + " 0.6 1.6");
			}
			return InteractionResult.FAIL;
		});
		// Players who belong to the Backrooms never really die: the fatal moment is where they
		// slip through reality (no death screen, no trip through the overworld respawn).
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (!(entity instanceof ServerPlayer player) || !Backrooms.isBound(player)) return true;
			// In the Backrooms every death is a real one with the death screen (Kerem); nothing is dropped: the
			// inventory is kept aside and given back on respawn (a Weeping's victim keeps less, see Level3.finishCatch)
			if (Backrooms.isInBackrooms(player)) {
				if (!source.is(Level3.WEEPING)) stash(player);
				return true;
			}
			// during the collapse: they slip through reality instead (into Level 0)
			player.setHealth(player.getMaxHealth());
			PENDING_TELEPORT.put(player.getUUID(), 60);
			return false;
		});
		// Nothing can be broken in the Backrooms, not even the supply barrel (creative included).
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> !Backrooms.isBackrooms(level.dimension()));
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			// what the player keeps through death (bound, level, spawn points); normally copied already
			if (!alive && Backrooms.isBound(oldPlayer) && !Backrooms.isBound(newPlayer)) {
				BackroomsMod.LOGGER.warn("{}: Backrooms data was not carried over the death; copying it", newPlayer.getName().getString());
				ModAttachments.copyKept(oldPlayer, newPlayer);
			}
			if (!Backrooms.isBound(newPlayer)) return;
			MinecraftServer server = newPlayer.level().getServer();
			BackroomsMod.LOGGER.info("{} respawned in {} (level {})", newPlayer.getName().getString(),
					newPlayer.level().dimension(), Backrooms.currentLevel(newPlayer));
			// Never back in the normal world (Kerem): if the vanilla respawn missed the level's spawn point, take
			// them there right away, before their items come back (entering from outside would clear them).
			boolean caughtUp = Backrooms.catchUp(server, newPlayer);
			if (!caughtUp && !Backrooms.isInBackrooms(newPlayer)) {
				BackroomsMod.LOGGER.warn("{} respawned outside the Backrooms; taking them back to level {}",
						newPlayer.getName().getString(), Backrooms.currentLevel(newPlayer));
				Backrooms.returnToCurrentLevel(server, newPlayer, ASSIGNED_SPOT.remove(newPlayer.getUUID()));
				// still not there (should not happen): keep trying for a few seconds
				if (!Backrooms.isInBackrooms(newPlayer)) PENDING_TELEPORT.put(newPlayer.getUUID(), 60);
			}
			boolean died = Level3.restoreKept(newPlayer) | unstash(newPlayer);
			// the others went on without them meanwhile: they woke up next to them in their level (Kerem)
			if (caughtUp || !Backrooms.isInBackrooms(newPlayer)) return;
			if (died) ServerPlayNetworking.send(newPlayer, new com.kskeskin.backrooms.net.WakeUpPayload());
			ASSIGNED_SPOT.remove(newPlayer.getUUID());
			Backrooms.onArrive(server, newPlayer);
		});
		ServerPlayerEvents.JOIN.register(player -> {
			MinecraftServer server = player.level().getServer();
			if (server != null && isDone(server) && !Backrooms.isBound(player)) {
				LATE.put(player.getUUID(), 200 + RANDOM.nextInt(200));
			}
		});
	}

	public static boolean isDone(MinecraftServer server) {
		return Boolean.TRUE.equals(server.overworld().getAttached(ModAttachments.COLLAPSE_DONE));
	}

	/** Starts the collapse now for everyone who is not in the Backrooms yet. */
	public static void triggerNow(MinecraftServer server) {
		List<ServerPlayer> targets = new ArrayList<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!Backrooms.isInBackrooms(p) && !p.isSpectator()) targets.add(p);
		}
		server.overworld().setAttached(ModAttachments.COLLAPSE_DONE, true);
		server.overworld().removeAttached(ModAttachments.COLLAPSE_COUNTDOWN);
		if (!targets.isEmpty()) start(server, targets);
	}

	private static void start(MinecraftServer server, List<ServerPlayer> players) {
		Collapse c = new Collapse();
		for (ServerPlayer p : players) {
			c.players.add(p.getUUID());
			// from now on, whatever happens, this player belongs to the Backrooms
			Backrooms.bind(p);
			ServerPlayNetworking.send(p, new GlitchPayload(DURATION));
			String id = p.getStringUUID();
			SilentCommands.run(server, "effect give " + id + " minecraft:nausea 16 0 true");
			SilentCommands.run(server, "playsound minecraft:ambient.basalt_deltas.mood master " + id + " ~ ~ ~ 1 0.5");
		}
		ACTIVE.add(c);
		BackroomsMod.LOGGER.info("Reality collapse started for {} player(s)", players.size());
	}

	private static void tick(MinecraftServer server) {
		ServerLevel overworld = server.overworld();

		// 1) global countdown
		if (!isDone(server) && !server.getPlayerList().getPlayers().isEmpty()) {
			Integer left = overworld.getAttached(ModAttachments.COLLAPSE_COUNTDOWN);
			if (left == null) left = MIN_DELAY + RANDOM.nextInt(MAX_DELAY - MIN_DELAY + 1);
			left--;
			if (left <= 0) {
				triggerNow(server);
			} else {
				overworld.setAttached(ModAttachments.COLLAPSE_COUNTDOWN, left);
			}
		}

		// 2) late joiners
		if (!LATE.isEmpty()) {
			Iterator<Map.Entry<UUID, Integer>> it = LATE.entrySet().iterator();
			List<ServerPlayer> now = new ArrayList<>();
			while (it.hasNext()) {
				Map.Entry<UUID, Integer> e = it.next();
				ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
				if (p == null || Backrooms.isBound(p)) {
					it.remove();
				} else if (e.getValue() <= 1) {
					it.remove();
					now.add(p);
				} else {
					e.setValue(e.getValue() - 1);
				}
			}
			if (!now.isEmpty()) start(server, now);
		}

		// 3) running collapses
		for (Iterator<Collapse> it = ACTIVE.iterator(); it.hasNext(); ) {
			Collapse c = it.next();
			if (c.tick(server)) it.remove();
		}

		// arrivals in a new level: the fall (or speed) that brought them there is forgotten
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim = p.level().dimension();
			net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> before = LAST_DIMENSION.put(p.getUUID(), dim);
			if (before != dim && Backrooms.isBackrooms(dim)) {
				p.resetFallDistance();
				NO_FALL_UNTIL.put(p.getUUID(), server.getTickCount() + ARRIVAL_FALL_GRACE);
			}
		}

		// 4) respawned players go (back) to Level 0
		// (normally they respawn there directly; this is the safety net, retried for a few seconds)
		if (!PENDING_TELEPORT.isEmpty()) {
			for (Iterator<Map.Entry<UUID, Integer>> it = PENDING_TELEPORT.entrySet().iterator(); it.hasNext(); ) {
				Map.Entry<UUID, Integer> e = it.next();
				ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
				if (p == null || e.getValue() <= 0) {
					it.remove();
					continue;
				}
				if (p.isAlive()) {
					Backrooms.returnToCurrentLevel(server, p, ASSIGNED_SPOT.remove(e.getKey()));
					it.remove();
				} else {
					e.setValue(e.getValue() - 1);
				}
			}
		}

		// 5) Backrooms: no hunger (the bar shows sanity instead); sanity does not drain (yet)
		if (server.getTickCount() % 20 == 0) {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				if (!Backrooms.isInBackrooms(p)) continue;
				p.getFoodData().setFoodLevel(20);
				// no saturation (Kerem 2026-12-18): with it, health refilled at once (blood damage meant nothing);
				// a full bar without saturation heals slowly, like vanilla (half a heart every 4 s)
				p.getFoodData().setSaturation(0.0F);
			}
		}
	}

	private static final class Collapse {
		final Set<UUID> players = new HashSet<>();
		final Map<UUID, Vec3> noclipReturn = new HashMap<>();
		/** The player entity that fell; if it is still the same entity (not respawned) at the timeout, it is killed. */
		final Map<UUID, ServerPlayer> fallen = new HashMap<>();
		/** uuid -> tick at which the screen went black */
		final Map<UUID, Integer> blackout = new HashMap<>();
		int t = 0;

		/** @return true when finished */
		boolean tick(MinecraftServer server) {
			t++;
			// right away: from the first moment of the collapse their respawn point is their Level 0 spot (Kerem)
			if (t == 1) assignSpots(server);
			for (UUID id : players) {
				ServerPlayer p = server.getPlayerList().getPlayer(id);
				if (p == null || !p.isAlive() || Backrooms.isInBackrooms(p)) continue;
				ServerLevel level = (ServerLevel) p.level();

				if (t < DURATION) {
					vanishBlocks(level, p);
					noclip(server, p);
				} else if (t == DURATION) {
					fall(server, level, p);
				} else if (fallen.get(id) == p) {
					drain(server, level, p);
				}
			}
			return t >= DURATION + FALL_TIMEOUT + 5;
		}

		/** Everyone in this collapse wakes up near the same meeting room. */
		private void assignSpots(MinecraftServer server) {
			List<ServerPlayer> online = new ArrayList<>();
			for (UUID id : players) {
				ServerPlayer p = server.getPlayerList().getPlayer(id);
				if (p != null) online.add(p);
			}
			List<MeetingPoint.Spot> spots = Backrooms.gatherSpots(server, online);
			for (int i = 0; i < online.size() && i < spots.size(); i++) {
				ServerPlayer p = online.get(i);
				ASSIGNED_SPOT.put(p.getUUID(), spots.get(i));
				// (backup) respawn point inside Level 0, in case a death slips through
				Backrooms.setRespawn(server, p, spots.get(i).pos());
			}
		}

		/** Blocks around the player blink out of existence, more and more each tick. */
		private void vanishBlocks(ServerLevel level, ServerPlayer p) {
			int count = 1 + t / 27;
			int radius = 3 + t / 30;
			BlockPos base = p.blockPosition();
			for (int i = 0; i < count; i++) {
				BlockPos pos = base.offset(
						RANDOM.nextInt(radius * 2 + 1) - radius,
						RANDOM.nextInt(9) - 5,
						RANDOM.nextInt(radius * 2 + 1) - radius);
				// keep the block the player stands on until the final crack
				if (Math.abs(pos.getX() - base.getX()) <= 1 && Math.abs(pos.getZ() - base.getZ()) <= 1 && pos.getY() < base.getY()) continue;
				BlockState state = level.getBlockState(pos);
				if (state.isAir()) continue;
				level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
			}
			if (t % 60 == 0) {
				SilentCommands.run(level.getServer(), "playsound minecraft:block.respawn_anchor.deplete master " + p.getStringUUID()
						+ " ~ ~ ~ 1 " + (0.5F + RANDOM.nextFloat() * 0.3F));
			}
		}

		/** Glitch: the player is pushed into the ground (suffocating, screen full of block texture) then snapped back. */
		private void noclip(MinecraftServer server, ServerPlayer p) {
			for (int n : NOCLIP_TICKS) {
				if (t == n) {
					Vec3 pos = p.position();
					noclipReturn.put(p.getUUID(), pos);
					Backrooms.snap(p, pos.add(0, -1.7, 0));
					SilentCommands.run(server, "playsound minecraft:entity.enderman.teleport master " + p.getStringUUID() + " ~ ~ ~ 1 0.5");
				} else if (t == n + 6 + n / 40) {
					Vec3 back = noclipReturn.remove(p.getUUID());
					if (back != null) Backrooms.snap(p, back);
				}
			}
		}

		/** Falling through the void: health drains slowly; at 4 hearts the screen goes black, then Level 0. */
		private void drain(MinecraftServer server, ServerLevel level, ServerPlayer p) {
			UUID id = p.getUUID();
			Integer black = blackout.get(id);
			if (black == null) {
				boolean belowWorld = p.getY() < level.getMinY() - 30;
				if (belowWorld && t % 10 == 0 && p.getHealth() > BLACKOUT_HEALTH) {
					SilentCommands.run(server, "damage " + p.getStringUUID() + " 1 minecraft:generic");
				}
				// creative players can't be hurt: they black out after a few seconds of falling
				boolean timeUp = t >= DURATION + 160;
				if ((belowWorld && p.getHealth() <= BLACKOUT_HEALTH) || timeUp) {
					blackout.put(id, t);
					ServerPlayNetworking.send(p, new BlackoutPayload());
				}
			} else if (t - black >= BLACKOUT_TICKS || t >= DURATION + FALL_TIMEOUT) {
				fallen.remove(id);
				Backrooms.sendToLevel0(server, p, ASSIGNED_SPOT.remove(id));
			}
		}

		/** The ground cracks open under everyone at once and they fall out of the world. */
		private void fall(MinecraftServer server, ServerLevel level, ServerPlayer p) {
			BlockPos base = p.blockPosition();
			for (int dx = -2; dx <= 2; dx++) {
				for (int dz = -2; dz <= 2; dz++) {
					for (int dy = -8; dy <= 1; dy++) {
						level.setBlockAndUpdate(base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
					}
				}
			}
			SilentCommands.run(server, "playsound minecraft:entity.warden.sonic_boom master " + p.getStringUUID() + " ~ ~ ~ 1 0.5");
			// drop them into the void below the world: void damage does the rest
			fallen.put(p.getUUID(), p);
			Vec3 pos = p.position();
			p.teleport(new TeleportTransition(level, new Vec3(pos.x, level.getMinY() - 20, pos.z), new Vec3(0, -1.5, 0),
					p.getYRot(), p.getXRot(), TeleportTransition.DO_NOTHING));
		}
	}
}
