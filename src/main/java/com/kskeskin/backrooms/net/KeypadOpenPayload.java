package com.kskeskin.backrooms.net;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.kskeskin.backrooms.BackroomsMod;

/** Server -> client: open the keypad screen for the keypad at {@code pos}. */
public record KeypadOpenPayload(BlockPos pos) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<KeypadOpenPayload> TYPE = new CustomPacketPayload.Type<>(BackroomsMod.id("keypad_open"));
	public static final StreamCodec<RegistryFriendlyByteBuf, KeypadOpenPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, KeypadOpenPayload::pos,
			KeypadOpenPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
