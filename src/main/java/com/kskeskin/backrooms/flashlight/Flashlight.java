package com.kskeskin.backrooms.flashlight;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import com.kskeskin.backrooms.event.Notices;
import com.kskeskin.backrooms.net.FlashlightStatePayload;

/**
 * Flashlights, server side.
 * <ul>
 *   <li>Held in either hand and switched on, it shines where the player looks, over {@link #RANGE} blocks. The light
 *       itself is drawn by each client (client FlashlightLight, smooth like dynamic lights); the server only keeps
 *       track of who is shining where (the Weeping freezes in the beam) and tells the clients whose flashlight is
 *       on / wavering ({@link FlashlightStatePayload}).</li>
 *   <li>It runs on the battery with the least charge left in the inventory; an empty battery is used up and the
 *       next one takes over. One battery = 150 s switched on.</li>
 *   <li>Below 20 % the light now and then (about 3 times a minute) wavers for 1-2 s: dims, comes back.</li>
 *   <li>The beam sways a little with the player's steps: barely standing, gently walking, more sprinting, less
 *       sneaking, and it dips/rises when jumping.</li>
 * </ul>
 */
public final class Flashlight {
	public static final int RANGE = 32;   // Kerem: further
	/** Changing an empty battery for the next one takes this long (Kerem: 3 s), dark meanwhile. */
	public static final int SWAP_TICKS = 60;
	private static final Random RANDOM = new Random();
	private static final Map<UUID, Beam> BEAMS = new HashMap<>();
	private static final Set<UUID> ON = new HashSet<>();

	private Flashlight() {
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Flashlight::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			BEAMS.clear();
			ON.clear();
		});
	}

	/** Tells everybody in the player's level when the player's flashlight goes on, off or wavers. */
	private static void tellClients(MinecraftServer server, ServerPlayer p, Beam beam, int state) {
		if (beam.sent == state) return;
		beam.sent = state;
		broadcast(server, p, state);
	}

	private static void broadcast(MinecraftServer server, ServerPlayer p, int state) {
		FlashlightStatePayload payload = new FlashlightStatePayload(p.getId(), state);
		for (ServerPlayer to : server.getPlayerList().getPlayers()) {
			if (to.level() == p.level() && ServerPlayNetworking.canSend(to, FlashlightStatePayload.TYPE)) {
				ServerPlayNetworking.send(to, payload);
			}
		}
	}

	/** Is the player's flashlight switched on (with a battery)? */
	public static boolean isOn(ServerPlayer player) {
		return ON.contains(player.getUUID()) && holding(player) && battery(player) != null;
	}

	/** Is the player's flashlight shining right now (on, and not in the middle of a weak-battery waver)? */
	public static boolean beaming(ServerPlayer player) {
		if (!isOn(player)) return false;
		Beam b = BEAMS.get(player.getUUID());
		return b == null || (!b.dim && b.swapLeft <= 0);
	}

	/** Where the beam points right now (look direction plus the sway), or null if it is off. */
	public static Vec3 beamDirection(ServerPlayer player) {
		Beam b = BEAMS.get(player.getUUID());
		if (b == null) return Vec3.directionFromRotation(player.getXRot(), player.getYRot());
		return Vec3.directionFromRotation(player.getXRot() + b.pitchOff, player.getYRot() + b.yawOff);
	}

	/**
	 * Right-clicking a block that can't be used (most of the Backrooms) with the flashlight in a hand: the flashlight
	 * is switched instead (otherwise the refused block would swallow the click). Null if no flashlight is held.
	 */
	public static net.minecraft.world.InteractionResult useInsteadOfBlock(net.minecraft.world.entity.player.Player player) {
		if (!player.getMainHandItem().is(FlashlightContent.FLASHLIGHT) && !player.getOffhandItem().is(FlashlightContent.FLASHLIGHT)) return null;
		if (player instanceof ServerPlayer sp) toggle(sp);
		return net.minecraft.world.InteractionResult.CONSUME;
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
	/** "Battery is changing, 3" ... in the same place as the other flashlight notes. */
	private static void tellCount(ServerPlayer player, int seconds) {
		Notices.send(player, net.minecraft.network.chat.Component.translatable("item.backrooms.flashlight.changing_count", seconds), "flashlight");
	}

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
			// changing the battery (Kerem: 3 s, dark meanwhile, then it comes back on with the new one)
			if (beam.swapLeft > 0) {
				tellClients(server, p, beam, 0);
				--beam.swapLeft;
				// count down above the hotbar: 3, 2, 1 (Kerem)
				if (beam.swapLeft > 0 && beam.swapLeft % 20 == 0) tellCount(p, beam.swapLeft / 20);
				if (beam.swapLeft == 0 && ON.contains(p.getUUID()) && holding(p) && battery(p) != null) {
					click(p, true);
					tell(p, "item.backrooms.flashlight.on");
				}
				continue;
			}
			boolean shining = ON.contains(p.getUUID()) && !p.isSpectator();
			ItemStack battery = shining ? battery(p) : null;
			if (shining && battery == null) switchOff(p, "item.backrooms.flashlight.empty");
			if (battery == null) {
				tellClients(server, p, beam, 0);
				continue;
			}
			// drain: one tick of charge; an empty battery is used up (the next one takes over)
			battery.setDamageValue(battery.getDamageValue() + 1);
			float charge = 1.0F - (float) battery.getDamageValue() / battery.getMaxDamage();
			if (battery.getDamageValue() >= battery.getMaxDamage()) {
				battery.shrink(1);
				if (battery(p) != null) {
					// another battery: the light goes out while the old one comes out and the new one goes in
					beam.swapLeft = SWAP_TICKS;
					click(p, false);
					tellCount(p, SWAP_TICKS / 20);
					tellClients(server, p, beam, 0);
					continue;
				}
			}
			beam.flicker(charge);
			tellClients(server, p, beam, beam.dim ? 2 : 1);
		}
		// now and then everybody hears everybody's state again (someone joined, changed level ...)
		if (server.getTickCount() % 40 == 0) {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				Beam b = BEAMS.get(p.getUUID());
				if (b != null && b.sent > 0) broadcast(server, p, b.sent);
			}
		}
		for (Iterator<Map.Entry<UUID, Beam>> it = BEAMS.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<UUID, Beam> e = it.next();
			if (!seen.contains(e.getKey())) {
				it.remove();
				ON.remove(e.getKey());
			}
		}
	}

	private static final class Beam {
		double phase;
		Vec3 last;
		float yawOff, pitchOff;
		int flickerLeft;
		boolean dim;
		/** Ticks left of a battery change (0 = none). */
		int swapLeft;
		/** What the clients were last told: 0 off, 1 on, 2 on but wavering (dark moment); -1 nothing yet. */
		int sent = -1;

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

	}
}
