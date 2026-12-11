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

		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("level0"), Level0ChunkGenerator.CODEC);

		PayloadTypeRegistry.clientboundPlay().register(GlitchPayload.TYPE, GlitchPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(WakeUpPayload.TYPE, WakeUpPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(BlackoutPayload.TYPE, BlackoutPayload.CODEC);

		RealityCollapse.init();
		BackroomsCommands.init();

		LOGGER.info("Backrooms: reality is getting thin...");
	}
}
