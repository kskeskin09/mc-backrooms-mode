package com.kskeskin.backrooms.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.kskeskin.backrooms.BackroomsMod;

/**
 * Server -> client, Level 5: a ghost train comes down the tunnel. It runs along the track centre line towards
 * ({@code x}, {@code z}) in direction ({@code dirX}, {@code dirZ}), starting {@code distance} blocks before that point,
 * and is gone (light and sound cut at once) after {@code ticks}.
 */
public record GhostTrainPayload(int x, int z, int dirX, int dirZ, int distance, int ticks) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<GhostTrainPayload> TYPE = new CustomPacketPayload.Type<>(BackroomsMod.id("ghost_train"));
	public static final StreamCodec<RegistryFriendlyByteBuf, GhostTrainPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, GhostTrainPayload::x, ByteBufCodecs.VAR_INT, GhostTrainPayload::z,
					ByteBufCodecs.VAR_INT, GhostTrainPayload::dirX, ByteBufCodecs.VAR_INT, GhostTrainPayload::dirZ,
					ByteBufCodecs.VAR_INT, GhostTrainPayload::distance, ByteBufCodecs.VAR_INT, GhostTrainPayload::ticks, GhostTrainPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
