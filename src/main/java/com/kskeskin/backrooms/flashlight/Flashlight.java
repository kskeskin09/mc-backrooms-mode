package com.kskeskin.backrooms.flashlight;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import com.kskeskin.backrooms.event.SilentCommands;
import com.kskeskin.backrooms.event.Notices;

/**
 * Flashlights, server side.
 * <ul>
 *   <li>Held in either hand and switched on, it shines where the player looks: a cone of light spots that fade
 *       over {@link #RANGE} blocks (invisible light blocks placed where the rays hit). Nothing lights up around the player. Pointed into open
 *       space (nothing within range) the air out there lights up about as much.</li>
 *   <li>It runs on the battery with the least charge left in the inventory; an empty battery is used up and the
 *       next one takes over. One battery = 150 s switched on.</li>
 *   <li>Below 20 % the light now and then (about 3 times a minute) wavers for 1-2 s: dims, comes back.</li>
 *   <li>The beam sways a little with the player's steps: barely standing, gently walking, more sprinting, less
 *       sneaking, and it dips/rises when jumping.</li>
 * </ul>
 */
public final class Flashlight {
	public static final int RANGE = 20;
	private static final Random RANDOM = new Random();
	private static final Map<UUID, Beam> BEAMS = new HashMap<>();
	/** Every lit block, per level (the light blocks check this to know whether they may stay). */
	private static final Map<ResourceKey<Level>, Set<BlockPos>> LIT = new HashMap<>();
	private static final Set<UUID> ON = new HashSet<>();

	private Flashlight() {
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Flashlight::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (Beam b : BEAMS.values()) b.clear(server);
			BEAMS.clear();
			LIT.clear();
			ON.clear();
		});
	}

	static boolean isLit(ServerLevel level, BlockPos pos) {
		Set<BlockPos> s = LIT.get(level.dimension());
		return s != null && s.contains(pos);
	}

	/** Is the player's flashlight switched on (with a battery)? */
	public static boolean isOn(ServerPlayer player) {
		return ON.contains(player.getUUID()) && holding(player) && battery(player) != null;
	}

	/** Is the player's flashlight shining right now (on, and not in the middle of a weak-battery waver)? */
	public static boolean beaming(ServerPlayer player) {
		if (!isOn(player)) return false;
		Beam b = BEAMS.get(player.getUUID());
		return b == null || !b.dim;
	}

	/** Where the beam points right now (look direction plus the sway), or null if it is off. */
	public static Vec3 beamDirection(ServerPlayer player) {
		Beam b = BEAMS.get(player.getUUID());
		if (b == null) return Vec3.directionFromRotation(player.getXRot(), player.getYRot());
		return Vec3.directionFromRotation(player.getXRot() + b.pitchOff, player.getYRot() + b.yawOff);
	}

	static void toggle(ServerPlayer player) {
		boolean on = !ON.contains(player.getUUID());
		click(player, on);
		if (on && battery(player) == null) {
			tell(player, "item.backrooms.flashlight.no_battery");
			return;
		}
		if (on) ON.add(player.getUUID());
		else ON.remove(player.getUUID());
		tell(player, on ? "item.backrooms.flashlight.on" : "item.backrooms.flashlight.off");
	}

	private static void click(ServerPlayer player, boolean on) {
		player.level().playSound(null, player.getX(), player.getY() + 1.2, player.getZ(),
				on ? com.kskeskin.backrooms.ModSounds.FLASHLIGHT_CLICK_ON : com.kskeskin.backrooms.ModSounds.FLASHLIGHT_CLICK_OFF,
				net.minecraft.sounds.SoundSource.PLAYERS, 0.7F, 0.95F + RANDOM.nextFloat() * 0.1F);
	}

	/** A short note where the x/n counter shows (it fades away by itself). On/off replace each other at once. */
	private static void tell(ServerPlayer player, String key) {
		Notices.send(player, net.minecraft.network.chat.Component.translatable(key), "flashlight");
	}

	/** Switched off: it stays off until switched on again. */
	private static void switchOff(ServerPlayer player, String key) {
		if (!ON.remove(player.getUUID())) return;
		click(player, false);
		tell(player, key);
	}

	/** The battery with the least charge left (but not empty), or null. */
	static ItemStack battery(ServerPlayer player) {
		Inventory inv = player.getInventory();
		ItemStack best = null;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (!s.is(FlashlightContent.BATTERY) || s.getDamageValue() >= s.getMaxDamage()) continue;
			if (best == null || s.getDamageValue() > best.getDamageValue()) best = s;
		}
		return best;
	}

	private static boolean holding(ServerPlayer p) {
		return p.getMainHandItem().is(FlashlightContent.FLASHLIGHT) || p.getOffhandItem().is(FlashlightContent.FLASHLIGHT);
	}

	private static void tick(MinecraftServer server) {
		Set<UUID> seen = new HashSet<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			seen.add(p.getUUID());
			Beam beam = BEAMS.computeIfAbsent(p.getUUID(), k -> new Beam());
			beam.sway(p);
			// out of the hand in any way (another slot, moved, dropped ...): off, and it stays off.
			// Swapping it between the hands keeps it in a hand, so it stays on.
			if (ON.contains(p.getUUID()) && (!holding(p) || !p.isAlive())) switchOff(p, "item.backrooms.flashlight.off");
			boolean shining = ON.contains(p.getUUID()) && !p.isSpectator();
			ItemStack battery = shining ? battery(p) : null;
			if (shining && battery == null) switchOff(p, "item.backrooms.flashlight.empty");
			if (battery == null) {
				beam.clear(server);
				continue;
			}
			// drain: one tick of charge; an empty battery is used up (the next one takes over)
			battery.setDamageValue(battery.getDamageValue() + 1);
			float charge = 1.0F - (float) battery.getDamageValue() / battery.getMaxDamage();
			if (battery.getDamageValue() >= battery.getMaxDamage()) battery.shrink(1);
			beam.flicker(charge);
			beam.shine(server, p);
		}
		for (Iterator<Map.Entry<UUID, Beam>> it = BEAMS.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<UUID, Beam> e = it.next();
			if (!seen.contains(e.getKey())) {
				e.getValue().clear(server);
				it.remove();
				ON.remove(e.getKey());
			}
		}
	}

	/** Light levels a spot gains / loses per tick while the beam moves on. */
	private static final int FADE_IN = 3;
	private static final int FADE_OUT = 2;

	private static final class Beam {
		ResourceKey<Level> level;
		final Map<BlockPos, Integer> lights = new HashMap<>();
		double phase;
		Vec3 last;
		float yawOff, pitchOff;
		int flickerLeft;
		boolean dim;

		/** Sway from the player's movement (degrees, updated every tick). */
		void sway(ServerPlayer p) {
			Vec3 pos = p.position();
			Vec3 v = last == null ? Vec3.ZERO : pos.subtract(last);
			last = pos;
			double speed = Math.sqrt(v.x * v.x + v.z * v.z);
			double amp, freq;
			if (speed < 0.02) {
				amp = 0.35;
				freq = 0.06;
			} else if (p.isCrouching()) {
				amp = 0.7;
				freq = 0.33;
			} else if (p.isSprinting()) {
				amp = 3.0;
				freq = 0.8;
			} else {
				amp = 1.6;
				freq = 0.55;
			}
			phase += freq;
			float jump = p.onGround() ? 0.0F : (float) Math.max(-3.0, Math.min(3.0, v.y * 15.0));
			float targetYaw = (float) (amp * Math.sin(phase));
			float targetPitch = (float) (amp * 0.5 * Math.sin(2 * phase)) + jump;
			yawOff += (targetYaw - yawOff) * 0.5F;
			pitchOff += (targetPitch - pitchOff) * 0.5F;
		}

		/** Weak battery: about 3 times a minute the light wavers for 1-2 s. */
		void flicker(float charge) {
			if (flickerLeft > 0) {
				flickerLeft--;
				dim = flickerLeft > 0 && (flickerLeft / 4) % 2 == 0;
				return;
			}
			dim = false;
			if (charge < 0.2F && RANDOM.nextInt(400) == 0) flickerLeft = 20 + RANDOM.nextInt(21);
		}

		void shine(MinecraftServer server, ServerPlayer p) {
			ServerLevel lvl = (ServerLevel) p.level();
			if (level != null && level != lvl.dimension()) clear(server);
			level = lvl.dimension();
			Map<BlockPos, Integer> want = new HashMap<>();
			Vec3 eye = p.getEyePosition();
			float yaw = p.getYRot() + yawOff, pitch = p.getXRot() + pitchOff;
			// a cone: the centre ray and a ring of 6 rays around it
			ray(lvl, p, eye, yaw, pitch, 0, want);
			for (int i = 0; i < 6; i++) {
				double a = Math.PI * 2 * i / 6;
				ray(lvl, p, eye, yaw + (float) (8 * Math.cos(a)), pitch + (float) (8 * Math.sin(a)), 2, want);
			}
			// cross-fade: spots the beam leaves fade out, new ones fade in, a few light levels a tick
			// (so the lit patch glides along instead of jumping from block to block)
			Set<BlockPos> all = new HashSet<>(lights.keySet());
			all.addAll(want.keySet());
			Set<BlockPos> lit = LIT.computeIfAbsent(level, k -> new HashSet<>());
			for (BlockPos pos : all) {
				int cur = lights.getOrDefault(pos, 0), target = want.getOrDefault(pos, 0);
				int lv = target > cur ? Math.min(target, cur + FADE_IN) : Math.max(target, cur - FADE_OUT);
				if (lv <= 0) {
					lights.remove(pos);
					unlit(lvl, pos);
					continue;
				}
				BlockState s = lvl.getBlockState(pos);
				boolean ours = s.is(FlashlightContent.BEAM_LIGHT);
				if (!ours && !s.isAir()) {
					lights.remove(pos);
					continue;
				}
				lights.put(pos, lv);
				lit.add(pos);
				if (ours && s.getValue(FlashlightLightBlock.LEVEL) == lv) continue;
				lvl.setBlock(pos, FlashlightContent.BEAM_LIGHT.defaultBlockState().setValue(FlashlightLightBlock.LEVEL, lv),
						Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
				if (!ours) lvl.scheduleTick(pos, FlashlightContent.BEAM_LIGHT, FlashlightLightBlock.CHECK_TICKS);
			}
		}

		private void ray(ServerLevel lvl, ServerPlayer p, Vec3 eye, float yaw, float pitch, int weaker, Map<BlockPos, Integer> want) {
			Vec3 dir = Vec3.directionFromRotation(pitch, yaw);
			BlockHitResult hit = lvl.clip(new ClipContext(eye, eye.add(dir.scale(RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			if (hit.getType() != HitResult.Type.BLOCK) {
				// shining into open space: the air out there lights up about as much as a wall at that distance would
				for (double f : new double[]{0.45, 0.85}) {
					double d = RANGE * f;
					int lv = (int) Math.round(12 - 0.35 * d) - weaker - (dim ? 6 : 0);
					if (lv >= 1) want.merge(BlockPos.containing(eye.add(dir.scale(d))), Math.min(15, lv), Math::max);
				}
				return;
			}
			BlockPos pos = hit.getBlockPos().relative(hit.getDirection());
			double d = hit.getLocation().distanceTo(eye);
			int lv = (int) Math.round(12 - 0.35 * d) - weaker - (dim ? 6 : 0);
			if (lv < 1) return;
			want.merge(pos, Math.min(15, lv), Math::max);
		}

		void clear(MinecraftServer server) {
			if (level != null && !lights.isEmpty()) {
				ServerLevel lvl = server.getLevel(level);
				if (lvl != null) for (BlockPos pos : lights.keySet()) unlit(lvl, pos);
			}
			lights.clear();
		}

		private void unlit(ServerLevel lvl, BlockPos pos) {
			Set<BlockPos> lit = LIT.get(lvl.dimension());
			if (lit != null) lit.remove(pos);
			if (lvl.getBlockState(pos).is(FlashlightContent.BEAM_LIGHT)) {
				lvl.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
		}
	}

	/** Testing: shine the flashlight of {@code player} once (as if switched on with a battery). */
	public static int debugShine(ServerPlayer player) {
		Beam b = BEAMS.computeIfAbsent(player.getUUID(), k -> new Beam());
		b.shine(player.level().getServer(), player);
		return b.lights.size();
	}
}
