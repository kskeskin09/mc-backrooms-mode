package com.kskeskin.backrooms.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.kskeskin.backrooms.BackroomsMod;

/** Server -> client: you are slipping out of reality: black screen, all sound gone. */
public record BlackoutPayload() implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<BlackoutPayload> TYPE = new CustomPacketPayload.Type<>(BackroomsMod.id("blackout"));
	public static final StreamCodec<RegistryFriendlyByteBuf, BlackoutPayload> CODEC = StreamCodec.unit(new BlackoutPayload());

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
