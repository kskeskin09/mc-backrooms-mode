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

	private ModEntities() {
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(WEEPER, WeeperEntity.createAttributes());
	}
}
