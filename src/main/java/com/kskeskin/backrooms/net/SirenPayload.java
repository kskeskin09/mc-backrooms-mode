package com.kskeskin.backrooms.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.kskeskin.backrooms.BackroomsMod;

/**
 * Server -> client: the Level 2 air-raid siren. {@code on}: whether this player hears it; {@code x, y, z}: where it
 * sounds from in the city (schematic coordinates), repeated every {@code width} x {@code length} blocks.
 */
public record SirenPayload(boolean on, double x, double y, double z, int width, int length) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SirenPayload> TYPE = new CustomPacketPayload.Type<>(BackroomsMod.id("siren"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SirenPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, SirenPayload::on,
			ByteBufCodecs.DOUBLE, SirenPayload::x,
			ByteBufCodecs.DOUBLE, SirenPayload::y,
			ByteBufCodecs.DOUBLE, SirenPayload::z,
			ByteBufCodecs.VAR_INT, SirenPayload::width,
			ByteBufCodecs.VAR_INT, SirenPayload::length,
			SirenPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
