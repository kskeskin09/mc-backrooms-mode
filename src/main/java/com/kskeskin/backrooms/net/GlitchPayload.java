package com.kskeskin.backrooms.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.kskeskin.backrooms.BackroomsMod;

/** Server -> client: reality is collapsing, play the shake/glitch effect for {@code durationTicks}. */
public record GlitchPayload(int durationTicks) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<GlitchPayload> TYPE = new CustomPacketPayload.Type<>(BackroomsMod.id("glitch"));
	public static final StreamCodec<RegistryFriendlyByteBuf, GlitchPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, GlitchPayload::durationTicks, GlitchPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
