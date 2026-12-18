package com.kskeskin.backrooms.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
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
		ClientPlayNetworking.registerGlobalReceiver(com.kskeskin.backrooms.net.CaughtPayload.TYPE, (payload, context) -> CaughtOverlay.receive(payload));
		com.kskeskin.backrooms.entity.WeeperEntity.voiceChanged = WeeperVoice::changed;
		ClientPlayNetworking.registerGlobalReceiver(com.kskeskin.backrooms.net.Level3LightsPayload.TYPE, (payload, context) -> Level3Client.receive(payload));
		ClientPlayNetworking.registerGlobalReceiver(com.kskeskin.backrooms.net.GhostTrainPayload.TYPE, (payload, context) -> GhostTrainClient.receive(payload));
		ClientPlayNetworking.registerGlobalReceiver(com.kskeskin.backrooms.net.FlashlightStatePayload.TYPE, (payload, context) -> FlashlightLight.receive(payload));
		ClientPlayNetworking.registerGlobalReceiver(com.kskeskin.backrooms.net.KeypadOpenPayload.TYPE, (payload, context) -> KeypadScreen.open(payload));
		ClientPlayNetworking.registerGlobalReceiver(com.kskeskin.backrooms.net.KeypadResultPayload.TYPE, (payload, context) -> KeypadScreen.result(payload));
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.kskeskin.backrooms.ModEntities.WEEPER,
				com.kskeskin.backrooms.client.render.WeeperRenderer::new);
		// the scares (Kerem's plan), the creatures, voice chat, the settings button in the pause menu
		ClientPlayNetworking.registerGlobalReceiver(com.kskeskin.backrooms.net.ScarePayload.TYPE, (payload, context) -> ClientScares.receive(payload));
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.kskeskin.backrooms.ModEntities.WATCHMAN,
				com.kskeskin.backrooms.client.render.WatchmanRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.kskeskin.backrooms.ModEntities.RUNNER,
				com.kskeskin.backrooms.client.render.RunnerRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.kskeskin.backrooms.ModEntities.TRAIN,
				com.kskeskin.backrooms.client.render.TrainRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.kskeskin.backrooms.ModEntities.HAND,
				com.kskeskin.backrooms.client.render.HandRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.kskeskin.backrooms.ModEntities.APPARITION,
				com.kskeskin.backrooms.client.render.ApparitionRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.kskeskin.backrooms.ModEntities.REFLECTION,
				com.kskeskin.backrooms.client.render.ReflectionRenderer::new);
		com.kskeskin.backrooms.client.voice.VoiceChat.init();
		// Kerem: "Backrooms Settings" in the Options screen, right under Telemetry Data; only once you are in the Backrooms
		net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (!(screen instanceof net.minecraft.client.gui.screens.options.OptionsScreen)) return;
			if (client.level == null || !Backrooms.isBackrooms(client.level.dimension())) return;
			java.util.List<net.minecraft.client.gui.components.AbstractWidget> widgets = net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(screen);
			net.minecraft.client.gui.components.AbstractWidget telemetry = null, done = null;
			for (net.minecraft.client.gui.components.AbstractWidget w : widgets) {
				String key = translationKey(w.getMessage());
				if ("options.telemetry".equals(key)) telemetry = w;
				else if ("gui.done".equals(key)) done = w;
			}
			int x, y, w;
			if (telemetry != null) {
				x = telemetry.getX();
				y = telemetry.getY() + telemetry.getHeight() + 4;
				w = telemetry.getWidth();
				// never under the Done button / off the screen
				if (done != null && y + 20 > done.getY() - 2) y = done.getY() - 24;
			} else {
				// Telemetry not found (another mod changed the screen): above Done, or in the top-left corner
				w = 150;
				x = done != null ? done.getX() + (done.getWidth() - w) / 2 : 6;
				y = done != null ? done.getY() - 24 : 6;
			}
			net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(screen).add(net.minecraft.client.gui.components.Button.builder(
							net.minecraft.network.chat.Component.translatable("backrooms.settings.button"),
							b -> client.gui.setScreen(new com.kskeskin.backrooms.client.config.BackroomsSettingsScreen(screen)))
					.bounds(x, y, w, 20).build());
		});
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
		// Backrooms: no experience bar or level number (the stamina bar sits there)
		HudElementRegistry.replaceElement(VanillaHudElements.INFO_BAR, original -> (graphics, deltaTracker) -> {
			Minecraft client = Minecraft.getInstance();
			if (client.level == null || !Backrooms.isBackrooms(client.level.dimension())) original.extractRenderState(graphics, deltaTracker);
		});
		HudElementRegistry.replaceElement(VanillaHudElements.EXPERIENCE_LEVEL, original -> (graphics, deltaTracker) -> {
			Minecraft client = Minecraft.getInstance();
			if (client.level == null || !Backrooms.isBackrooms(client.level.dimension())) original.extractRenderState(graphics, deltaTracker);
		});
		HudElementRegistry.addFirst(BackroomsMod.id("sanity_edges"), SanityEffects::extractRenderState);
		HudElementRegistry.addLast(BackroomsMod.id("stamina"), Stamina::extractRenderState);
		HudElementRegistry.addLast(BackroomsMod.id("noise_meter"), NoiseMeter::extractRenderState);
		HudElementRegistry.addLast(BackroomsMod.id("caught"), CaughtOverlay::extractRenderState);
		HudElementRegistry.addLast(BackroomsMod.id("glitch"), GlitchEffect::extractRenderState);
		HudElementRegistry.addLast(BackroomsMod.id("wake_up"), WakeUpOverlay::extractRenderState);
		HudElementRegistry.addLast(BackroomsMod.id("white_room"), TransitionOverlay::extractRenderState);
		HudElementRegistry.addLast(BackroomsMod.id("voice"), com.kskeskin.backrooms.client.voice.VoiceChat::extractRenderState);
		HudElementRegistry.addLast(BackroomsMod.id("jumpscare"), ClientScares::extractRenderState);

		ClientTickEvents.END_CLIENT_TICK.register(BackroomsClient::tick);
		// battery tooltip: the charge left, right under the name (Kerem)
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			if (!stack.is(com.kskeskin.backrooms.flashlight.FlashlightContent.BATTERY) || lines.isEmpty()) return;
			int max = stack.getMaxDamage();
			int pct = max <= 0 ? 0 : (int) Math.ceil(100.0 * (max - stack.getDamageValue()) / max);
			lines.add(1, net.minecraft.network.chat.Component.translatable("item.backrooms.battery.charge", pct)
					.withStyle(net.minecraft.ChatFormatting.GRAY));
		});
	}

	private static void tick(Minecraft client) {
		// singleplayer pause menu: everything of ours waits too (timers, ambience, stamina, notes), like the game
		// voice chat keeps going in the pause menu of a server (it is not paused there), and stops in singleplayer's
		com.kskeskin.backrooms.client.voice.VoiceChat.tick(client);
		if (client.isPaused()) return;
		NoticeQueue.tick(client);
		ClientScares.tick(client);
		SanityEffects.tick(client);
		Stamina.tick(client);
		NoiseMeter.tick(client);
		FlashlightLight.tick(client);
		PoolFlow.tick(client);
		Mirrors.tick(client);
		if (client.player == null || client.level == null) {
			lastDimension = null;
			return;
		}
		ResourceKey<Level> dim = client.level.dimension();
		boolean inLevel0 = dim == Backrooms.LEVEL_0;
		boolean inLevel1 = dim == Backrooms.LEVEL_1;

		// No music during the collapse (it cuts the moment reality cracks) and none in the Backrooms.
		boolean inLevel2 = dim == Backrooms.LEVEL_2;
		boolean inLevel3 = dim == Backrooms.LEVEL_3;
		boolean inLevel4 = dim == Backrooms.LEVEL_4;
		boolean inLevel5 = dim == Backrooms.LEVEL_5;
		if (GlitchEffect.isActive() || inLevel0 || inLevel1 || inLevel2 || inLevel3 || inLevel4 || inLevel5 || dim == Backrooms.LEVEL_6 || dim == Backrooms.LEVEL_7 || WakeUpOverlay.isClosed()) client.getMusicManager().stopPlaying();
		if (!inLevel0 && !client.player.isAlive() && GlitchEffect.recentlyCollapsed()) WakeUpOverlay.holdClosed();
		lastDimension = dim;

		GlitchEffect.tick(client);
		WakeUpOverlay.tick();
		Level3Client.tick(client);
		CaughtOverlay.tick(client);
		// the hum: always in Level 0; in Level 3 only while the lights are on (it dies with them)
		HumSoundInstance.tickAmbience(client, inLevel0 || (inLevel3 && Level3Client.lightsOn() && !Level3Client.inExitRoom()));
		DripAmbience.tick(client, inLevel1);
		StationAnnouncements.tick(client, inLevel4);
		DistantTrains.tick(client, inLevel5);
		RailAmbience.tick(client, inLevel5);
		GhostTrainClient.tick(client);
		// Level 4: it pours all the time, a little less than full so the station reads brighter (Kerem), never a storm
		if (inLevel4) {
			client.level.setRainLevel(0.75F);
			client.level.setThunderLevel(0.0F);
		}
		SirenSoundInstance.tickSiren(client, inLevel2);
	}

	private static String translationKey(net.minecraft.network.chat.Component c) {
		return c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t ? t.getKey() : null;
	}
}
