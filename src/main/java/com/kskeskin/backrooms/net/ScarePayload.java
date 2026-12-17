package com.kskeskin.backrooms.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.kskeskin.backrooms.BackroomsMod;

/** Server -> client: carry out scare {@code kind} (see Scare); {@code seed} for its randomness, {@code a}/{@code b} kind specific. */
public record ScarePayload(int kind, long seed, int a, int b) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ScarePayload> TYPE = new CustomPacketPayload.Type<>(BackroomsMod.id("scare"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ScarePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ScarePayload::kind, ByteBufCodecs.VAR_LONG, ScarePayload::seed,
			ByteBufCodecs.VAR_INT, ScarePayload::a, ByteBufCodecs.VAR_INT, ScarePayload::b, ScarePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
