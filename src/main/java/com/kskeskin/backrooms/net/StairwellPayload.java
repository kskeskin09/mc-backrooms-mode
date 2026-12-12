package com.kskeskin.backrooms.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.kskeskin.backrooms.BackroomsMod;

/** Server -> client: you are inside the Level 1 exit stairwell (true) or not: no more drips or light clicks in there. */
public record StairwellPayload(boolean inside) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<StairwellPayload> TYPE = new CustomPacketPayload.Type<>(BackroomsMod.id("stairwell"));
	public static final StreamCodec<RegistryFriendlyByteBuf, StairwellPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.BOOL, StairwellPayload::inside, StairwellPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
