package com.kskeskin.backrooms.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.kskeskin.backrooms.BackroomsMod;

/**
 * Server -> client: a short note above the hotbar (where the action bar shows). The client queues them
 * (see NoticeQueue). {@code channel}: notes of the same channel replace each other ("counter" = the x/n counter);
 * {@code clear}: take the channel's note away.
 */
public record NoticePayload(Component text, String channel, boolean clear) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<NoticePayload> TYPE = new CustomPacketPayload.Type<>(BackroomsMod.id("notice"));
	public static final StreamCodec<RegistryFriendlyByteBuf, NoticePayload> CODEC = StreamCodec.composite(
			ComponentSerialization.STREAM_CODEC, NoticePayload::text,
			ByteBufCodecs.STRING_UTF8, NoticePayload::channel,
			ByteBufCodecs.BOOL, NoticePayload::clear,
			NoticePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
