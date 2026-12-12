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
import com.kskeskin.backrooms.net.BlackoutPayload;
import com.kskeskin.backrooms.net.TransitionPayload;
import com.kskeskin.backrooms.net.StairwellPayload;

public class BackroomsClient implements ClientModInitializer {
	private static ResourceKey<Level> lastDimension;

	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(GlitchPayload.TYPE, (payload, context) -> GlitchEffect.start(payload.durationTicks()));
		ClientPlayNetworking.registerGlobalReceiver(WakeUpPayload.TYPE, (payload, context) -> WakeUpOverlay.start());
		ClientPlayNetworking.registerGlobalReceiver(StairwellPayload.TYPE, (payload, context) -> DripAmbience.setMuted(payload.inside()));
		ClientPlayNetworking.registerGlobalReceiver(com.kskeskin.backrooms.net.NoticePayload.TYPE, (payload, context) -> NoticeQueue.receive(payload));
		ClientPlayNetworking.registerGlobalReceiver(com.kskeskin.backrooms.net.SirenPayload.TYPE, (payload, context) -> SirenSoundInstance.receive(payload));
		ClientPlayNetworking.registerGlobalReceiver(TransitionPayload.TYPE, (payload, context) -> {
			if (payload.phase() == 0) TransitionOverlay.startRise();
			else TransitionOverlay.arrive();
		});
		ClientPlayNetworking.registerGlobalReceiver(BlackoutPayload.TYPE, (payload, context) -> {
			WakeUpOverlay.holdClosed();
			// screen black: every sound goes with it
			Minecraft.getInstance().getSoundManager().stop();
		});

		// Backrooms: the hunger bar becomes a sanity bar
		HudElementRegistry.replaceElement(VanillaHudElements.FOOD_BAR, original -> (graphics, deltaTracker) -> {
			Minecraft client = Minecraft.getInstance();
			if (client.level != null && Backrooms.isBackrooms(client.level.dimension())) {
				if (client.player != null && !client.player.isCreative() && !client.player.isSpectator()) {
					SanityHud.extractRenderState(graphics, deltaTracker);
				}
			} else {
				original.extractRenderState(graphics, deltaTracker);
			}
		});
		HudElementRegistry.addLast(BackroomsMod.id("stamina"), Stamina::extractRenderState);
		HudElementRegistry.addLast(BackroomsMod.id("glitch"), GlitchEffect::extractRenderState);
		HudElementRegistry.addLast(BackroomsMod.id("wake_up"), WakeUpOverlay::extractRenderState);
		HudElementRegistry.addLast(BackroomsMod.id("white_room"), TransitionOverlay::extractRenderState);

		ClientTickEvents.END_CLIENT_TICK.register(BackroomsClient::tick);
	}

	private static void tick(Minecraft client) {
		NoticeQueue.tick(client);
		Stamina.tick(client);
		if (client.player == null || client.level == null) {
			lastDimension = null;
			return;
		}
		ResourceKey<Level> dim = client.level.dimension();
		boolean inLevel0 = dim == Backrooms.LEVEL_0;
		boolean inLevel1 = dim == Backrooms.LEVEL_1;

		// No music during the collapse (it cuts the moment reality cracks) and none in the Backrooms.
		boolean inLevel2 = dim == Backrooms.LEVEL_2;
		if (GlitchEffect.isActive() || inLevel0 || inLevel1 || inLevel2 || WakeUpOverlay.isClosed()) client.getMusicManager().stopPlaying();
		if (!inLevel0 && !client.player.isAlive() && GlitchEffect.recentlyCollapsed()) WakeUpOverlay.holdClosed();
		lastDimension = dim;

		GlitchEffect.tick(client);
		WakeUpOverlay.tick();
		HumSoundInstance.tickAmbience(client, inLevel0);
		DripAmbience.tick(client, inLevel1);
		SirenSoundInstance.tickSiren(client, inLevel2);
	}
}
