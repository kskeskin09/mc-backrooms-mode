package com.kskeskin.backrooms.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.kskeskin.backrooms.BackroomsMod;

/**
 * Server -> client, Level 3: are the tunnel lights on right now ({@code on}; the hum plays only then), and is this
 * player's own flashlight on ({@code torch}), and is the air-raid siren sounding ({@code siren}). In the dark you see 5 blocks without a flashlight, further with one.
 */
public record Level3LightsPayload(boolean on, boolean torch, boolean siren) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<Level3LightsPayload> TYPE = new CustomPacketPayload.Type<>(BackroomsMod.id("level3_lights"));
	public static final StreamCodec<RegistryFriendlyByteBuf, Level3LightsPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.BOOL, Level3LightsPayload::on, ByteBufCodecs.BOOL, Level3LightsPayload::torch,
					ByteBufCodecs.BOOL, Level3LightsPayload::siren, Level3LightsPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
