package com.kskeskin.backrooms;

import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

@SuppressWarnings("UnstableApiUsage")
public final class ModAttachments {
	/** On the overworld: ticks left until the reality collapse event. */
	public static final AttachmentType<Integer> COLLAPSE_COUNTDOWN =
			AttachmentRegistry.createPersistent(BackroomsMod.id("collapse_countdown"), Codec.INT);

	/** On the overworld: whether the global reality collapse already happened. */
	public static final AttachmentType<Boolean> COLLAPSE_DONE =
			AttachmentRegistry.createPersistent(BackroomsMod.id("collapse_done"), Codec.BOOL);

	/** On the overworld: where the supply barrel of the first wake-up in Level 0 stands. */
	public static final AttachmentType<BlockPos> MEETING_BARREL =
			AttachmentRegistry.createPersistent(BackroomsMod.id("meeting_barrel"), BlockPos.CODEC);

	/** On players: the player has "noclipped out of reality" and now belongs to the Backrooms. */
	public static final AttachmentType<Boolean> BOUND_TO_BACKROOMS = AttachmentRegistry.create(
			BackroomsMod.id("bound_to_backrooms"), builder -> builder.persistent(Codec.BOOL).copyOnDeath());

	private ModAttachments() {
	}

	public static void init() {
	}
}
