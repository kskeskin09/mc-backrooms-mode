package com.kskeskin.backrooms.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.kskeskin.backrooms.BackroomsMod;

/** Server -> client: you just woke up somewhere in the Backrooms, play the eye-opening effect. */
public record WakeUpPayload() implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<WakeUpPayload> TYPE = new CustomPacketPayload.Type<>(BackroomsMod.id("wake_up"));
	public static final StreamCodec<RegistryFriendlyByteBuf, WakeUpPayload> CODEC = StreamCodec.unit(new WakeUpPayload());

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
