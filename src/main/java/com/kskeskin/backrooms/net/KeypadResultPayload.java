package com.kskeskin.backrooms.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.kskeskin.backrooms.BackroomsMod;

/** Server -> client: the code just typed was right (green) or wrong (red blink, cleared). */
public record KeypadResultPayload(boolean ok) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<KeypadResultPayload> TYPE = new CustomPacketPayload.Type<>(BackroomsMod.id("keypad_result"));
	public static final StreamCodec<RegistryFriendlyByteBuf, KeypadResultPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, KeypadResultPayload::ok,
			KeypadResultPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
