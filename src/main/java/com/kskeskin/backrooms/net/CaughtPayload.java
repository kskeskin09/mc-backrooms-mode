package com.kskeskin.backrooms.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.kskeskin.backrooms.BackroomsMod;

/**
 * Server -> client, Level 3: a Weeping caught you ({@code state} START: turn towards entity {@code entityId}, black
 * dust pours over the screen), you got away (RESCUED: the dust clears) or it is over (TAKEN: you wake up elsewhere).
 */
public record CaughtPayload(int state, int entityId) implements CustomPacketPayload {
	public static final int START = 0, RESCUED = 1, TAKEN = 2;
	public static final CustomPacketPayload.Type<CaughtPayload> TYPE = new CustomPacketPayload.Type<>(BackroomsMod.id("caught"));
	public static final StreamCodec<RegistryFriendlyByteBuf, CaughtPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, CaughtPayload::state, ByteBufCodecs.VAR_INT, CaughtPayload::entityId, CaughtPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
