package com.kskeskin.backrooms.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.kskeskin.backrooms.BackroomsMod;

/** Client -> server: a piece of the player's voice (mu-law, 16 kHz mono). */
public record VoiceUpPayload(byte[] audio) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<VoiceUpPayload> TYPE = new CustomPacketPayload.Type<>(BackroomsMod.id("voice_up"));
	public static final StreamCodec<RegistryFriendlyByteBuf, VoiceUpPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.byteArray(8192), VoiceUpPayload::audio, VoiceUpPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
