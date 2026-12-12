package com.kskeskin.backrooms.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.kskeskin.backrooms.BackroomsMod;

/** Server -> client: the white room transition. phase 0 = the room glows brighter and the hum rises until the screen is white; phase 1 = arrived in the new level, fade in from white. */
public record TransitionPayload(int phase) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<TransitionPayload> TYPE = new CustomPacketPayload.Type<>(BackroomsMod.id("transition"));
	public static final StreamCodec<RegistryFriendlyByteBuf, TransitionPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, TransitionPayload::phase, TransitionPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
