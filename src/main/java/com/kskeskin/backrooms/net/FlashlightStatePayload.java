package com.kskeskin.backrooms.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.kskeskin.backrooms.BackroomsMod;

/**
 * Server -> client: a player's flashlight (by entity id) is {@code state} 0 off, 1 on, 2 on but in a dark moment of a
 * weak battery's waver. The clients draw the beam themselves.
 */
public record FlashlightStatePayload(int entityId, int state) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<FlashlightStatePayload> TYPE = new CustomPacketPayload.Type<>(BackroomsMod.id("flashlight_state"));
	public static final StreamCodec<RegistryFriendlyByteBuf, FlashlightStatePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, FlashlightStatePayload::entityId,
			ByteBufCodecs.VAR_INT, FlashlightStatePayload::state,
			FlashlightStatePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
