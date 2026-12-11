package com.kskeskin.backrooms.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.event.Backrooms;
import com.kskeskin.backrooms.net.GlitchPayload;
import com.kskeskin.backrooms.net.WakeUpPayload;

public class BackroomsClient implements ClientModInitializer {
	private static ResourceKey<Level> lastDimension;

	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(GlitchPayload.TYPE, (payload, context) -> GlitchEffect.start(payload.durationTicks()));
		ClientPlayNetworking.registerGlobalReceiver(WakeUpPayload.TYPE, (payload, context) -> WakeUpOverlay.start());

		// Backrooms: the hunger bar becomes a sanity bar
		HudElementRegistry.replaceElement(VanillaHudElements.FOOD_BAR, original -> (graphics, deltaTracker) -> {
			Minecraft client = Minecraft.getInstance();
			if (client.level != null && client.level.dimension() == Backrooms.LEVEL_0) {
				if (client.player != null && !client.player.isCreative() && !client.player.isSpectator()) {
					SanityHud.extractRenderState(graphics, deltaTracker);
				}
			} else {
				original.extractRenderState(graphics, deltaTracker);
			}
		});
		HudElementRegistry.addLast(BackroomsMod.id("glitch"), GlitchEffect::extractRenderState);
		HudElementRegistry.addLast(BackroomsMod.id("wake_up"), WakeUpOverlay::extractRenderState);

		ClientTickEvents.END_CLIENT_TICK.register(BackroomsClient::tick);
	}

	private static void tick(Minecraft client) {
		if (client.player == null || client.level == null) {
			lastDimension = null;
			return;
		}
		ResourceKey<Level> dim = client.level.dimension();
		boolean inLevel0 = dim == Backrooms.LEVEL_0;

		// Falling through the void after the collapse: everything goes black until we wake up in Level 0.
		if (!inLevel0 && GlitchEffect.recentlyCollapsed()
				&& (!client.player.isAlive() || client.player.getY() < client.level.getMinY())) {
			WakeUpOverlay.holdClosed();
		}
		lastDimension = dim;

		GlitchEffect.tick(client);
		WakeUpOverlay.tick();
		HumSoundInstance.tickAmbience(client, inLevel0);
	}
}
