package com.kskeskin.backrooms;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

import com.kskeskin.backrooms.entity.WeeperEntity;

public final class ModEntities {
	private static final ResourceKey<EntityType<?>> WEEPER_KEY = ResourceKey.create(Registries.ENTITY_TYPE, BackroomsMod.id("weeper"));

	/** Level 3's entity (see WeeperEntity). */
	public static final EntityType<WeeperEntity> WEEPER = Registry.register(BuiltInRegistries.ENTITY_TYPE, WEEPER_KEY,
			EntityType.Builder.<WeeperEntity>of(WeeperEntity::new, MobCategory.MISC)
					.sized(0.7F, 2.95F)   // 3 blocks tall (Kerem)
					.eyeHeight(2.6F)
					.clientTrackingRange(10)
					.noLootTable()
					.build(WEEPER_KEY));

	public static final EntityType<com.kskeskin.backrooms.entity.WatchmanEntity> WATCHMAN = register("watchman",
			EntityType.Builder.<com.kskeskin.backrooms.entity.WatchmanEntity>of(com.kskeskin.backrooms.entity.WatchmanEntity::new, MobCategory.MISC)
					.sized(0.6F, 1.95F).eyeHeight(1.7F).clientTrackingRange(8));
	public static final EntityType<com.kskeskin.backrooms.entity.RunnerEntity> RUNNER = register("runner",
			EntityType.Builder.<com.kskeskin.backrooms.entity.RunnerEntity>of(com.kskeskin.backrooms.entity.RunnerEntity::new, MobCategory.MISC)
					.sized(0.7F, 2.1F).eyeHeight(1.9F).clientTrackingRange(10).updateInterval(1));
	public static final EntityType<com.kskeskin.backrooms.entity.TrainEntity> TRAIN = register("train",
			EntityType.Builder.<com.kskeskin.backrooms.entity.TrainEntity>of(com.kskeskin.backrooms.entity.TrainEntity::new, MobCategory.MISC)
					.sized(3.0F, 3.8F).eyeHeight(2.0F).clientTrackingRange(16).updateInterval(1));
	public static final EntityType<com.kskeskin.backrooms.entity.HandEntity> HAND = register("hand",
			EntityType.Builder.<com.kskeskin.backrooms.entity.HandEntity>of(com.kskeskin.backrooms.entity.HandEntity::new, MobCategory.MISC)
					.sized(0.8F, 2.5F).eyeHeight(2.0F).clientTrackingRange(8).updateInterval(1));
	/** Client-only figures (hallucinations, scare figures); never spawned by the server. */
	public static final EntityType<com.kskeskin.backrooms.entity.ApparitionEntity> APPARITION = register("apparition",
			EntityType.Builder.<com.kskeskin.backrooms.entity.ApparitionEntity>of(com.kskeskin.backrooms.entity.ApparitionEntity::new, MobCategory.MISC)
					.sized(0.6F, 1.95F).eyeHeight(1.7F).clientTrackingRange(4));

	/** Client-only: a player's reflection in a washroom mirror. */
	public static final EntityType<com.kskeskin.backrooms.entity.ReflectionEntity> REFLECTION = register("reflection",
			EntityType.Builder.<com.kskeskin.backrooms.entity.ReflectionEntity>of(com.kskeskin.backrooms.entity.ReflectionEntity::new, MobCategory.MISC)
					.sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(4));

	private static <T extends net.minecraft.world.entity.Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, BackroomsMod.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.noLootTable().build(key));
	}

	private ModEntities() {
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(WEEPER, WeeperEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(WATCHMAN, com.kskeskin.backrooms.entity.BackroomsCreature.createAttributes());
		FabricDefaultAttributeRegistry.register(RUNNER, com.kskeskin.backrooms.entity.BackroomsCreature.createAttributes());
		FabricDefaultAttributeRegistry.register(TRAIN, com.kskeskin.backrooms.entity.BackroomsCreature.createAttributes());
		FabricDefaultAttributeRegistry.register(HAND, com.kskeskin.backrooms.entity.BackroomsCreature.createAttributes());
		FabricDefaultAttributeRegistry.register(APPARITION, com.kskeskin.backrooms.entity.BackroomsCreature.createAttributes());
		FabricDefaultAttributeRegistry.register(REFLECTION, com.kskeskin.backrooms.entity.BackroomsCreature.createAttributes());
	}
}
