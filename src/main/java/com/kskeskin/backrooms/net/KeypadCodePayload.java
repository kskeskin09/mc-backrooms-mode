package com.kskeskin.backrooms.net;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.kskeskin.backrooms.BackroomsMod;

/** Client -> server: four digits typed on the keypad at {@code pos}. */
public record KeypadCodePayload(BlockPos pos, String code) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<KeypadCodePayload> TYPE = new CustomPacketPayload.Type<>(BackroomsMod.id("keypad_code"));
	public static final StreamCodec<RegistryFriendlyByteBuf, KeypadCodePayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, KeypadCodePayload::pos,
			ByteBufCodecs.STRING_UTF8, KeypadCodePayload::code,
			KeypadCodePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
