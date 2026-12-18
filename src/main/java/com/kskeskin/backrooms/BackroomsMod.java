package com.kskeskin.backrooms;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

import com.kskeskin.backrooms.event.BackroomsCommands;
import com.kskeskin.backrooms.event.RealityCollapse;
import com.kskeskin.backrooms.net.GlitchPayload;
import com.kskeskin.backrooms.net.WakeUpPayload;
import com.kskeskin.backrooms.net.BlackoutPayload;
import com.kskeskin.backrooms.world.Level0ChunkGenerator;
import com.kskeskin.backrooms.world.Level1ChunkGenerator;
import com.kskeskin.backrooms.net.TransitionPayload;
import com.kskeskin.backrooms.net.StairwellPayload;
import com.kskeskin.backrooms.event.LevelTransition;

public class BackroomsMod implements ModInitializer {
	public static final String MOD_ID = "backrooms";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		ModBlocks.init();
		ModItems.init();
		ModSounds.init();
		ModAttachments.init();
		ModEntities.init();
		com.kskeskin.backrooms.flashlight.FlashlightContent.init();

		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("level0"), Level0ChunkGenerator.CODEC);
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("level1"), Level1ChunkGenerator.CODEC);
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("level2"), com.kskeskin.backrooms.world.Level2ChunkGenerator.CODEC);
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("level3"), com.kskeskin.backrooms.world.Level3ChunkGenerator.CODEC);
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("level4"), com.kskeskin.backrooms.world.Level4ChunkGenerator.CODEC);
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("level5"), com.kskeskin.backrooms.world.Level5ChunkGenerator.CODEC);

		PayloadTypeRegistry.clientboundPlay().register(GlitchPayload.TYPE, GlitchPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(WakeUpPayload.TYPE, WakeUpPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(BlackoutPayload.TYPE, BlackoutPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(TransitionPayload.TYPE, TransitionPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(com.kskeskin.backrooms.net.NoticePayload.TYPE, com.kskeskin.backrooms.net.NoticePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(com.kskeskin.backrooms.net.SirenPayload.TYPE, com.kskeskin.backrooms.net.SirenPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(StairwellPayload.TYPE, StairwellPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(com.kskeskin.backrooms.net.CaughtPayload.TYPE, com.kskeskin.backrooms.net.CaughtPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(com.kskeskin.backrooms.net.Level3LightsPayload.TYPE, com.kskeskin.backrooms.net.Level3LightsPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(com.kskeskin.backrooms.net.FlashlightStatePayload.TYPE, com.kskeskin.backrooms.net.FlashlightStatePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(com.kskeskin.backrooms.net.GhostTrainPayload.TYPE, com.kskeskin.backrooms.net.GhostTrainPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(com.kskeskin.backrooms.net.KeypadOpenPayload.TYPE, com.kskeskin.backrooms.net.KeypadOpenPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(com.kskeskin.backrooms.net.KeypadResultPayload.TYPE, com.kskeskin.backrooms.net.KeypadResultPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(com.kskeskin.backrooms.net.KeypadCodePayload.TYPE, com.kskeskin.backrooms.net.KeypadCodePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(com.kskeskin.backrooms.net.ScarePayload.TYPE, com.kskeskin.backrooms.net.ScarePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(com.kskeskin.backrooms.net.ScareDonePayload.TYPE, com.kskeskin.backrooms.net.ScareDonePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(com.kskeskin.backrooms.net.VoiceUpPayload.TYPE, com.kskeskin.backrooms.net.VoiceUpPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(com.kskeskin.backrooms.net.VoiceDownPayload.TYPE, com.kskeskin.backrooms.net.VoiceDownPayload.CODEC);

		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("pool"), com.kskeskin.backrooms.world.PoolChunkGenerator.CODEC);
		com.kskeskin.backrooms.event.Pools.init();
		RealityCollapse.init();
		com.kskeskin.backrooms.event.Keypads.init();
		BackroomsCommands.init();
		LevelTransition.init();
		com.kskeskin.backrooms.event.Scares.init();
		com.kskeskin.backrooms.event.Voice.init();
		com.kskeskin.backrooms.event.Noise.init();

		LOGGER.info("Backrooms: reality is getting thin...");
	}
}
