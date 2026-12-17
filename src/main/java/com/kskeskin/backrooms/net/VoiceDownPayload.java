package com.kskeskin.backrooms.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.kskeskin.backrooms.BackroomsMod;

/**
 * Server -> client: a piece of another player's voice. {@code speaker} = their entity id (the client works out the
 * distance and direction), {@code sanity} = theirs (0..20; low = garbled), {@code backrooms} = whether they speak
 * from inside the Backrooms (sanity only counts there).
 */
public record VoiceDownPayload(int speaker, float sanity, boolean backrooms, byte[] audio) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<VoiceDownPayload> TYPE = new CustomPacketPayload.Type<>(BackroomsMod.id("voice_down"));
	public static final StreamCodec<RegistryFriendlyByteBuf, VoiceDownPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, VoiceDownPayload::speaker, ByteBufCodecs.FLOAT, VoiceDownPayload::sanity,
			ByteBufCodecs.BOOL, VoiceDownPayload::backrooms, ByteBufCodecs.byteArray(8192), VoiceDownPayload::audio, VoiceDownPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
