package com.kskeskin.backrooms.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.kskeskin.backrooms.BackroomsMod;

/** Client -> server: scare {@code kind} really happened to this player (it costs them sanity). */
public record ScareDonePayload(int kind) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ScareDonePayload> TYPE = new CustomPacketPayload.Type<>(BackroomsMod.id("scare_done"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ScareDonePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ScareDonePayload::kind, ScareDonePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
