package com.kskeskin.backrooms;

import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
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

	/**
	 * On a level's world: the exit the group is using (its door, lower half). Everybody has to leave through the
	 * same door: the first exit room somebody steps into becomes it, the other exit doors stay shut until then.
	 */
	public static final AttachmentType<BlockPos> CHOSEN_EXIT =
			AttachmentRegistry.createPersistent(BackroomsMod.id("chosen_exit"), BlockPos.CODEC);

	/** On the Level 1, 2 and 3 worlds: first exit doors (upper stairwell doors) that closed behind a group and are locked for good. */
	public static final AttachmentType<java.util.List<BlockPos>> LOCKED_STAIRWELLS =
			AttachmentRegistry.createPersistent(BackroomsMod.id("locked_stairwells"), BlockPos.CODEC.listOf());

	/** Active ticks toward the next sanity loss in Level 5, saved per player. */
	public static final AttachmentType<Integer> LEVEL5_SANITY_TICKS =
			AttachmentRegistry.createPersistent(BackroomsMod.id("level5_sanity_ticks"), Codec.INT);

	/**
	 * On players: sanity, 0..20 (shown instead of the hunger bar in the Backrooms). Synced to the owner.
	 * Level 0 never drains it; deeper levels will.
	 */
	public static final AttachmentType<Float> SANITY = AttachmentRegistry.create(BackroomsMod.id("sanity"), builder -> builder
			.persistent(Codec.FLOAT)
			.copyOnDeath()
			.initializer(() -> 20.0F)
			.syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.targetOnly()));

	/**
	 * On players: their spawn point in Level 0 = where they first landed (block position + yaw).
	 * Dying in Level 0 brings you back here. Later levels will have their own (the room the entry door leads to).
	 */
	public static final AttachmentType<BlockPos> LEVEL0_SPAWN = AttachmentRegistry.create(
			BackroomsMod.id("level0_spawn"), builder -> builder.persistent(BlockPos.CODEC).copyOnDeath());
	public static final AttachmentType<Float> LEVEL0_SPAWN_YAW = AttachmentRegistry.create(
			BackroomsMod.id("level0_spawn_yaw"), builder -> builder.persistent(Codec.FLOAT).copyOnDeath());

	/** The assigned pool stall survives death. Flow is a transient, synchronized volume. */
	public static final AttachmentType<Integer> POOL_SLOT = AttachmentRegistry.create(
			BackroomsMod.id("pool_slot"), builder -> builder.persistent(Codec.INT).copyOnDeath());
	public static final AttachmentType<Float> POOL_FLOW = AttachmentRegistry.create(BackroomsMod.id("pool_flow"),
			builder -> builder.initializer(() -> 0.0F).syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.targetOnly()));

	public static final AttachmentType<Integer> CURRENT_LEVEL = AttachmentRegistry.create(
			BackroomsMod.id("current_level"), builder -> builder.persistent(Codec.INT).copyOnDeath());

	/** On players: their spawn point in Level 1 = where they arrived through the white room. */
	public static final AttachmentType<BlockPos> LEVEL1_SPAWN = AttachmentRegistry.create(
			BackroomsMod.id("level1_spawn"), builder -> builder.persistent(BlockPos.CODEC).copyOnDeath());
	public static final AttachmentType<Float> LEVEL1_SPAWN_YAW = AttachmentRegistry.create(
			BackroomsMod.id("level1_spawn_yaw"), builder -> builder.persistent(Codec.FLOAT).copyOnDeath());

	/** On players: their spawn point in Level 2 = where they appeared after the Level 1 stairwell. */
	public static final AttachmentType<BlockPos> LEVEL2_SPAWN = AttachmentRegistry.create(
			BackroomsMod.id("level2_spawn"), builder -> builder.persistent(BlockPos.CODEC).copyOnDeath());
	public static final AttachmentType<Float> LEVEL2_SPAWN_YAW = AttachmentRegistry.create(
			BackroomsMod.id("level2_spawn_yaw"), builder -> builder.persistent(Codec.FLOAT).copyOnDeath());

	/** On players: their spawn point in Level 3 = where they appeared after the Level 2 exit. */
	public static final AttachmentType<BlockPos> LEVEL3_SPAWN = AttachmentRegistry.create(
			BackroomsMod.id("level3_spawn"), builder -> builder.persistent(BlockPos.CODEC).copyOnDeath());
	public static final AttachmentType<Float> LEVEL3_SPAWN_YAW = AttachmentRegistry.create(
			BackroomsMod.id("level3_spawn_yaw"), builder -> builder.persistent(Codec.FLOAT).copyOnDeath());

	/** On players: their spawn point in Level 4 = in front of the STAFF door they came out of. */
	public static final AttachmentType<BlockPos> LEVEL4_SPAWN = AttachmentRegistry.create(
			BackroomsMod.id("level4_spawn"), builder -> builder.persistent(BlockPos.CODEC).copyOnDeath());
	public static final AttachmentType<Float> LEVEL4_SPAWN_YAW = AttachmentRegistry.create(
			BackroomsMod.id("level4_spawn_yaw"), builder -> builder.persistent(Codec.FLOAT).copyOnDeath());

	/** On players: their spawn point in Level 5 = on the ledge in front of the red fire door they came through. */
	public static final AttachmentType<BlockPos> LEVEL5_SPAWN = AttachmentRegistry.create(
			BackroomsMod.id("level5_spawn"), builder -> builder.persistent(BlockPos.CODEC).copyOnDeath());
	public static final AttachmentType<Float> LEVEL5_SPAWN_YAW = AttachmentRegistry.create(
			BackroomsMod.id("level5_spawn_yaw"), builder -> builder.persistent(Codec.FLOAT).copyOnDeath());

	/** On the Level 3 world: the STAY TOGETHER barrel has been put at the arrival point. */
	public static final AttachmentType<Boolean> LEVEL3_BARREL =
			AttachmentRegistry.createPersistent(BackroomsMod.id("level3_barrel"), Codec.BOOL);

	/** On the Level 2 world: the STAY TOGETHER barrel has been put at the arrival point. */
	public static final AttachmentType<Boolean> LEVEL2_BARREL =
			AttachmentRegistry.createPersistent(BackroomsMod.id("level2_barrel"), Codec.BOOL);

	/** On players: has stepped into the Level 2 exit flat, so the siren is silent for them from now on. */
	public static final AttachmentType<Boolean> SIREN_SILENCED = AttachmentRegistry.create(
			BackroomsMod.id("siren_silenced"), builder -> builder.persistent(Codec.BOOL).copyOnDeath());

	/** On players: already got a hazmat suit put in the barrel (so nobody gets two). */
	public static final AttachmentType<Boolean> GOT_SUIT = AttachmentRegistry.create(
			BackroomsMod.id("got_suit"), builder -> builder.persistent(Codec.BOOL).copyOnDeath());

	/** On players: the player has "noclipped out of reality" and now belongs to the Backrooms. */
	public static final AttachmentType<Boolean> BOUND_TO_BACKROOMS = AttachmentRegistry.create(
			BackroomsMod.id("bound_to_backrooms"), builder -> builder.persistent(Codec.BOOL).copyOnDeath());

	private ModAttachments() {
	}

	/** Everything a player keeps through death (also copied by hand on respawn, in case the automatic copy missed). */
	public static final java.util.List<AttachmentType<?>> PLAYER_KEPT = java.util.List.of(
			LEVEL0_SPAWN, LEVEL0_SPAWN_YAW, POOL_SLOT, CURRENT_LEVEL, LEVEL1_SPAWN, LEVEL1_SPAWN_YAW,
			LEVEL2_SPAWN, LEVEL2_SPAWN_YAW, LEVEL3_SPAWN, LEVEL3_SPAWN_YAW, LEVEL4_SPAWN, LEVEL4_SPAWN_YAW,
			LEVEL5_SPAWN, LEVEL5_SPAWN_YAW, SIREN_SILENCED, GOT_SUIT, SANITY, BOUND_TO_BACKROOMS);

	/** Copies the kept attachments from {@code from} to {@code to} where {@code to} has none. */
	public static void copyKept(net.fabricmc.fabric.api.attachment.v1.AttachmentTarget from, net.fabricmc.fabric.api.attachment.v1.AttachmentTarget to) {
		for (AttachmentType<?> type : PLAYER_KEPT) copyOne(type, from, to);
	}

	private static <T> void copyOne(AttachmentType<T> type, net.fabricmc.fabric.api.attachment.v1.AttachmentTarget from, net.fabricmc.fabric.api.attachment.v1.AttachmentTarget to) {
		T value = from.getAttached(type);
		if (value != null && !to.hasAttached(type)) to.setAttached(type, value);
	}

	public static void init() {
	}
}
